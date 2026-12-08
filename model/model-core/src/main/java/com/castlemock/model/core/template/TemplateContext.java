/*
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.castlemock.model.core.template;

import com.jayway.jsonpath.Configuration;
import com.jayway.jsonpath.JsonPath;
import com.jayway.jsonpath.Option;
import org.w3c.dom.Attr;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.XMLConstants;
import javax.xml.namespace.QName;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPath;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathExpressionException;
import javax.xml.xpath.XPathFactory;
import java.io.StringReader;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What one answer of a template works with: the request, its body read as XML or JSON when
 * the template asks for it, and the names of the loops that are open.
 */
final class TemplateContext {

    /** A problem without the line; the template adds the line of the tag */
    static final class Problem extends RuntimeException {

        private static final long serialVersionUID = 1L;

        Problem(final String message) {
            super(message, null, false, false);
        }
    }

    static final Configuration JSON = Configuration.defaultConfiguration().addOptions(Option.SUPPRESS_EXCEPTIONS);

    final TemplateRequest request;
    final Clock clock;
    final Map<String, Object> variables = new HashMap<>();

    private Document xml;
    private Object json;
    private XPath xpath;

    TemplateContext(final TemplateRequest request, final Clock clock) {
        this.request = request;
        this.clock = clock;
    }

    /** The body as XML without namespaces and prefixes, so a path names the elements only */
    private Document xml() {
        if (xml == null) {
            final String body = request.body();
            if (body == null || !body.trim().startsWith("<")) {
                throw new Problem("the body of the request is not XML");
            }
            try {
                final DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
                factory.setNamespaceAware(true);
                factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
                factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
                factory.setXIncludeAware(false);
                factory.setExpandEntityReferences(false);
                final DocumentBuilder builder = factory.newDocumentBuilder();
                // A body that is not XML is a problem of the template, not a line on the error output
                builder.setErrorHandler(null);
                final Document read = builder.parse(new InputSource(new StringReader(body)));
                final Document plain = factory.newDocumentBuilder().newDocument();
                plain.appendChild(withoutNamespaces(plain, read.getDocumentElement()));
                xml = plain;
            } catch (Exception exception) {
                throw new Problem("the body of the request is not XML");
            }
        }
        return xml;
    }

    private static Element withoutNamespaces(final Document target, final Element source) {
        final Element copy = target.createElement(localName(source));
        final NamedNodeMap attributes = source.getAttributes();
        for (int index = 0; index < attributes.getLength(); index++) {
            final Attr attribute = (Attr) attributes.item(index);
            if (XMLConstants.XMLNS_ATTRIBUTE_NS_URI.equals(attribute.getNamespaceURI())) {
                continue;
            }
            copy.setAttribute(localName(attribute), attribute.getValue());
        }
        for (Node child = source.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child instanceof Element element) {
                copy.appendChild(withoutNamespaces(target, element));
            } else if (child.getNodeType() == Node.TEXT_NODE || child.getNodeType() == Node.CDATA_SECTION_NODE) {
                copy.appendChild(target.createTextNode(child.getNodeValue()));
            }
        }
        return copy;
    }

    private static String localName(final Node node) {
        return node.getLocalName() != null ? node.getLocalName() : node.getNodeName();
    }

    private Object json() {
        if (json == null) {
            final String body = request.body();
            final String trimmed = body == null ? "" : body.trim();
            if (!trimmed.startsWith("{") && !trimmed.startsWith("[")) {
                throw new Problem("the body of the request is not JSON");
            }
            try {
                json = JSON.jsonProvider().parse(trimmed);
            } catch (RuntimeException exception) {
                throw new Problem("the body of the request is not JSON");
            }
        }
        return json;
    }

    private Object evaluate(final Object item, final String path, final QName kind) {
        if (item != null && !(item instanceof Node)) {
            throw new Problem("an XPath is read from an XML element, and '" + TemplateValues.text(item) + "' is not one");
        }
        try {
            if (xpath == null) {
                xpath = XPathFactory.newInstance().newXPath();
            }
            return xpath.compile(path).evaluate(item != null ? item : xml(), kind);
        } catch (XPathExpressionException exception) {
            throw new Problem("the XPath " + path + " cannot be read");
        }
    }

    /** The text that an XPath gives, from the body or from an element of a loop; empty when there is none */
    String xpath(final Object item, final String path) {
        return (String) evaluate(item, path, XPathConstants.STRING);
    }

    List<Object> xpathList(final Object item, final String path) {
        final NodeList nodes = (NodeList) evaluate(item, path, XPathConstants.NODESET);
        final List<Object> list = new ArrayList<>(nodes.getLength());
        for (int index = 0; index < nodes.getLength(); index++) {
            list.add(nodes.item(index));
        }
        return list;
    }

    /** The value that a JSON path gives, from the body or from an element of a loop; null when there is none */
    Object jsonPath(final Object item, final String path) {
        if (item != null && !(item instanceof Map) && !(item instanceof List)) {
            throw new Problem("a JSON path is read from an object or a list, and '" + TemplateValues.text(item) + "' is not one");
        }
        try {
            return JsonPath.using(JSON).parse(item != null ? item : json()).read(path);
        } catch (Problem problem) {
            throw problem;
        } catch (RuntimeException exception) {
            throw new Problem("the JSON path " + path + " cannot be read");
        }
    }

    List<Object> jsonPathList(final Object item, final String path) {
        final Object value = jsonPath(item, path);
        if (value == null) {
            return List.of();
        }
        if (value instanceof List<?> list) {
            return new ArrayList<>(list);
        }
        return List.of(value);
    }

    static void checkXPath(final String path) {
        try {
            XPathFactory.newInstance().newXPath().compile(path);
        } catch (XPathExpressionException exception) {
            throw new Problem("the XPath " + path + " cannot be read");
        }
    }

    static void checkJsonPath(final String path) {
        try {
            JsonPath.compile(path);
        } catch (RuntimeException exception) {
            throw new Problem("the JSON path " + path + " cannot be read");
        }
    }
}
