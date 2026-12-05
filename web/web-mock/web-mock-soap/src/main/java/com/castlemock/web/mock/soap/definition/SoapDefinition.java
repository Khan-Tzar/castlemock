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


package com.castlemock.web.mock.soap.definition;

import com.castlemock.model.mock.soap.domain.SoapResourceType;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.w3c.dom.ls.LSInput;
import org.w3c.dom.ls.LSResourceResolver;
import org.xml.sax.ErrorHandler;
import org.xml.sax.InputSource;
import org.xml.sax.SAXParseException;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.Schema;
import javax.xml.validation.SchemaFactory;
import javax.xml.validation.Validator;
import java.io.InputStream;
import java.io.Reader;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The WSDL of a project and its schemas, compiled so that a message can be checked against them.
 * The element in the SOAP body is checked: its name, its content, the order and the types of the
 * values. Headers and attachments are not looked at.
 *
 * <p>An object is built once from the resources of a project and is used by many requests at the
 * same time.</p>
 *
 * @since 1.86
 */
public final class SoapDefinition {

    /** A resource of the project: a WSDL, a WSDL that it imports, or a schema file */
    public record Source(String name, SoapResourceType type, String content) {
    }

    private record SchemaDocument(String systemId, String name, String targetNamespace, String text) {
    }

    private static final String XSD = XMLConstants.W3C_XML_SCHEMA_NS_URI;
    private static final String WSDL = "http://schemas.xmlsoap.org/wsdl/";
    private static final Set<String> SOAP_BINDINGS = Set.of("http://schemas.xmlsoap.org/wsdl/soap/",
            "http://schemas.xmlsoap.org/wsdl/soap12/");
    private static final Set<String> ENVELOPES = Set.of("http://schemas.xmlsoap.org/soap/envelope/",
            "http://www.w3.org/2003/05/soap-envelope");
    private static final String XML_NAMESPACE = "http://www.w3.org/XML/1998/namespace";
    // Many schemas import the xml namespace for xml:lang; the file is not part of an upload
    private static final String XML_SCHEMA = "<xs:schema xmlns:xs=\"" + XSD + "\" targetNamespace=\"" + XML_NAMESPACE
            + "\" xml:lang=\"en\"><xs:attribute name=\"lang\" type=\"xs:language\"/>"
            + "<xs:attribute name=\"space\"><xs:simpleType><xs:restriction base=\"xs:NCName\">"
            + "<xs:enumeration value=\"default\"/><xs:enumeration value=\"preserve\"/></xs:restriction></xs:simpleType></xs:attribute>"
            + "<xs:attribute name=\"base\" type=\"xs:anyURI\"/><xs:attribute name=\"id\" type=\"xs:ID\"/>"
            + "<xs:attributeGroup name=\"specialAttrs\"><xs:attribute ref=\"xml:base\"/><xs:attribute ref=\"xml:lang\"/>"
            + "<xs:attribute ref=\"xml:space\"/><xs:attribute ref=\"xml:id\"/></xs:attributeGroup></xs:schema>";
    private static final int MAX_COLLECTED = 30;

    private final Schema schema;
    private final String reason;
    private final int schemas;

    private SoapDefinition(final Schema schema, final String reason, final int schemas) {
        this.schema = schema;
        this.reason = reason;
        this.schemas = schemas;
    }

    /**
     * @return The definition; when it cannot be used for a check, {@link #usable()} is false and
     *         {@link #reason()} says why
     */
    public static SoapDefinition of(final List<Source> sources) {
        final List<SchemaDocument> documents = new ArrayList<>();
        boolean wsdl = false;
        try {
            for (Source source : sources) {
                if (source.content() == null || source.content().isBlank()) {
                    continue;
                }
                if (source.type() == SoapResourceType.SCHEMA) {
                    final Document document = parse(source.content());
                    documents.add(new SchemaDocument("mem:/xsd/" + documents.size() + "/" + baseName(source.name()),
                            baseName(source.name()), document.getDocumentElement().getAttribute("targetNamespace"),
                            source.content()));
                    continue;
                }
                wsdl = true;
                final Document document = parse(source.content());
                if (rpc(document)) {
                    return new SoapDefinition(null, "The WSDL " + source.name()
                            + " has a binding of the style rpc. Only the style document is checked.", 0);
                }
                final NodeList found = document.getElementsByTagNameNS(XSD, "schema");
                for (int index = 0; index < found.getLength(); index++) {
                    final Element element = (Element) found.item(index);
                    if (!(element.getParentNode() instanceof Element parent) || !WSDL.equals(parent.getNamespaceURI())
                            || !"types".equals(parent.getLocalName())) {
                        continue;
                    }
                    inheritNamespaces(element);
                    documents.add(new SchemaDocument("mem:/wsdl/" + documents.size() + "/" + baseName(source.name()), null,
                            element.getAttribute("targetNamespace"), serialize(element)));
                }
            }
        } catch (Exception exception) {
            return new SoapDefinition(null, "A file of the definition cannot be read: " + message(exception), 0);
        }
        if (!wsdl) {
            return new SoapDefinition(null, "The project has no WSDL.", 0);
        }
        if (documents.isEmpty()) {
            return new SoapDefinition(null, "The WSDL has no schema, and no schema file belongs to the project.", 0);
        }
        final List<String> errors = new ArrayList<>();
        try {
            final SchemaFactory factory = SchemaFactory.newInstance(XSD);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            // Nothing is fetched from the network or the disk: every file comes from the project
            factory.setProperty(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setProperty(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            try {
                // Several files often share one target namespace; without this only the first is read
                factory.setFeature("http://apache.org/xml/features/honour-all-schemaLocations", true);
            } catch (Exception ignored) {
                // Another parser than the one of the JDK: it reads them all, or it reports what is missing
            }
            final Resolver resolver = new Resolver(documents);
            factory.setResourceResolver(resolver);
            factory.setErrorHandler(new Collector(errors));
            final StringBuilder root = new StringBuilder("<xs:schema xmlns:xs=\"" + XSD + "\">");
            for (SchemaDocument document : documents) {
                if (document.targetNamespace().isEmpty()) {
                    root.append("<xs:include schemaLocation=\"").append(document.systemId()).append("\"/>");
                } else {
                    root.append("<xs:import namespace=\"").append(escape(document.targetNamespace()))
                            .append("\" schemaLocation=\"").append(document.systemId()).append("\"/>");
                }
            }
            root.append("</xs:schema>");
            final Schema schema = factory.newSchema(new StreamSource(new StringReader(root.toString()), "mem:/root.xsd"));
            if (!resolver.missing.isEmpty()) {
                // The parser only warns about a file that it cannot read, and every element of that
                // file would be reported as unknown afterwards
                return new SoapDefinition(null, "The definition needs a file that does not belong to the project: "
                        + String.join(", ", resolver.missing) + ". Upload the WSDL with its schema files as one zip archive.",
                        documents.size());
            }
            if (!errors.isEmpty()) {
                return new SoapDefinition(null, "The schemas of the definition have an error: " + errors.get(0), documents.size());
            }
            return new SoapDefinition(schema, null, documents.size());
        } catch (Exception exception) {
            return new SoapDefinition(null, "The schemas of the definition have an error: "
                    + (errors.isEmpty() ? message(exception) : errors.get(0)), documents.size());
        }
    }

    public boolean usable() {
        return schema != null;
    }

    /** Why the definition cannot be used for a check; null when it can */
    public String reason() {
        return reason;
    }

    /** How many schemas the definition has: the ones inside the WSDL and the schema files */
    public int schemas() {
        return schemas;
    }

    /**
     * @param envelope The SOAP envelope of a request
     * @return What does not match the definition; empty when all matches or the definition cannot be used
     */
    public List<String> request(final String envelope) {
        return check(envelope, false);
    }

    /**
     * A mock response. A SOAP fault is never a problem, and a value that is an expression
     * (<code>${...}</code>) is not checked: it gets its value when the response is sent.
     *
     * @param body The body of the mock response: a SOAP envelope
     */
    public List<String> response(final String body) {
        return check(body, true);
    }

    private List<String> check(final String envelope, final boolean response) {
        if (schema == null) {
            return List.of();
        }
        final Element payload;
        try {
            if (envelope == null || envelope.isBlank()) {
                return List.of("The message is empty.");
            }
            final Element root = parse(envelope).getDocumentElement();
            if (!"Envelope".equals(root.getLocalName()) || !ENVELOPES.contains(String.valueOf(root.getNamespaceURI()))) {
                return List.of("The message is not a SOAP envelope: the first element is " + name(root) + ".");
            }
            final Element body = child(root, "Body");
            if (body == null) {
                return List.of("The SOAP envelope has no Body.");
            }
            payload = child(body, null);
            if (payload == null) {
                return List.of("The SOAP body is empty.");
            }
            if (response && "Fault".equals(payload.getLocalName()) && ENVELOPES.contains(String.valueOf(payload.getNamespaceURI()))) {
                return List.of();
            }
        } catch (Exception exception) {
            return List.of("The message is not well-formed XML: " + message(exception));
        }
        final List<String> problems = new ArrayList<>();
        try {
            final Validator validator = schema.newValidator();
            validator.setErrorHandler(new Collector(problems));
            validator.validate(new DOMSource(payload));
        } catch (Exception exception) {
            if (problems.isEmpty()) {
                problems.add(message(exception));
            }
        }
        final Set<String> distinct = new LinkedHashSet<>();
        for (String problem : problems) {
            if (!response || !problem.contains("${")) {
                distinct.add(problem);
            }
        }
        return List.copyOf(distinct);
    }

    // --- XML ---------------------------------------------------------------------------------

    private static Document parse(final String text) throws Exception {
        final DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);
        final DocumentBuilder builder = factory.newDocumentBuilder();
        builder.setErrorHandler(new Collector(new ArrayList<>()));
        return builder.parse(new InputSource(new StringReader(text)));
    }

    private static boolean rpc(final Document document) {
        for (String namespace : SOAP_BINDINGS) {
            for (String element : List.of("binding", "operation")) {
                final NodeList found = document.getElementsByTagNameNS(namespace, element);
                for (int index = 0; index < found.getLength(); index++) {
                    if ("rpc".equals(((Element) found.item(index)).getAttribute("style"))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** A schema inside a WSDL uses the prefixes that the WSDL declares above it */
    private static void inheritNamespaces(final Element schema) {
        for (Node node = schema.getParentNode(); node instanceof Element ancestor; node = node.getParentNode()) {
            final NamedNodeMap attributes = ancestor.getAttributes();
            for (int index = 0; index < attributes.getLength(); index++) {
                final Node attribute = attributes.item(index);
                if (XMLConstants.XMLNS_ATTRIBUTE_NS_URI.equals(attribute.getNamespaceURI())
                        && !schema.hasAttributeNS(XMLConstants.XMLNS_ATTRIBUTE_NS_URI, attribute.getLocalName())) {
                    schema.setAttributeNS(XMLConstants.XMLNS_ATTRIBUTE_NS_URI, attribute.getNodeName(), attribute.getNodeValue());
                }
            }
        }
    }

    private static String serialize(final Element element) throws Exception {
        final TransformerFactory factory = TransformerFactory.newInstance();
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        final Transformer transformer = factory.newTransformer();
        transformer.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "yes");
        final StringWriter writer = new StringWriter();
        transformer.transform(new DOMSource(element), new StreamResult(writer));
        return writer.toString();
    }

    /** The first child element with this local name; with null the first child element */
    private static Element child(final Element parent, final String localName) {
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element && (localName == null || localName.equals(element.getLocalName()))) {
                return element;
            }
        }
        return null;
    }

    private static String name(final Element element) {
        return element.getNamespaceURI() == null ? element.getLocalName() : "{" + element.getNamespaceURI() + "}" + element.getLocalName();
    }

    private static String baseName(final String name) {
        final String plain = name == null ? "" : name.replace('\\', '/');
        final int cut = Math.max(plain.lastIndexOf('/'), -1);
        final String last = plain.substring(cut + 1);
        final int query = last.indexOf('?');
        return query < 0 ? last : last.substring(0, query);
    }

    private static String escape(final String text) {
        return text.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;");
    }

    /** The message of the parser without its code in front (cvc-complex-type.2.4.a: ...) */
    private static String message(final Throwable throwable) {
        final String text = throwable.getMessage() == null ? throwable.getClass().getSimpleName() : throwable.getMessage();
        return text.replaceFirst("^[A-Za-z0-9_.-]+: ", "").replace('\n', ' ').trim();
    }

    private static final class Collector implements ErrorHandler {

        private final List<String> problems;

        private Collector(final List<String> problems) {
            this.problems = problems;
        }

        @Override
        public void warning(final SAXParseException exception) {
            // A warning of the parser is not a problem of the message
        }

        @Override
        public void error(final SAXParseException exception) {
            if (problems.size() < MAX_COLLECTED) {
                problems.add(message(exception));
            }
        }

        @Override
        public void fatalError(final SAXParseException exception) throws SAXParseException {
            throw exception;
        }
    }

    /** Imports and includes are answered from the files of the project, by file name or by namespace */
    private static final class Resolver implements LSResourceResolver {

        private final List<SchemaDocument> documents;
        private final Set<String> missing = new LinkedHashSet<>();

        private Resolver(final List<SchemaDocument> documents) {
            this.documents = documents;
        }

        @Override
        public LSInput resolveResource(final String type, final String namespaceURI, final String publicId,
                                       final String systemId, final String baseURI) {
            if (systemId != null) {
                for (SchemaDocument document : documents) {
                    if (document.systemId().equals(systemId)) {
                        return new Input(document.systemId(), document.text());
                    }
                }
                final String wanted = baseName(systemId);
                for (SchemaDocument document : documents) {
                    if (document.name() != null && document.name().equalsIgnoreCase(wanted)) {
                        return new Input(document.systemId(), document.text());
                    }
                }
            }
            if (namespaceURI != null) {
                for (SchemaDocument document : documents) {
                    if (namespaceURI.equals(document.targetNamespace())) {
                        return new Input(document.systemId(), document.text());
                    }
                }
                if (XML_NAMESPACE.equals(namespaceURI)) {
                    return new Input("mem:/xml.xsd", XML_SCHEMA);
                }
            }
            // Not a file of the project: nothing is fetched
            if (systemId != null) {
                missing.add(baseName(systemId));
            }
            return null;
        }
    }

    private static final class Input implements LSInput {

        private final String systemId;
        private final String text;

        private Input(final String systemId, final String text) {
            this.systemId = systemId;
            this.text = text;
        }

        @Override
        public Reader getCharacterStream() {
            return new StringReader(text);
        }

        @Override
        public void setCharacterStream(final Reader characterStream) {
        }

        @Override
        public InputStream getByteStream() {
            return null;
        }

        @Override
        public void setByteStream(final InputStream byteStream) {
        }

        @Override
        public String getStringData() {
            return null;
        }

        @Override
        public void setStringData(final String stringData) {
        }

        @Override
        public String getSystemId() {
            return systemId;
        }

        @Override
        public void setSystemId(final String systemId) {
        }

        @Override
        public String getPublicId() {
            return null;
        }

        @Override
        public void setPublicId(final String publicId) {
        }

        @Override
        public String getBaseURI() {
            return null;
        }

        @Override
        public void setBaseURI(final String baseURI) {
        }

        @Override
        public String getEncoding() {
            return null;
        }

        @Override
        public void setEncoding(final String encoding) {
        }

        @Override
        public boolean getCertifiedText() {
            return false;
        }

        @Override
        public void setCertifiedText(final boolean certifiedText) {
        }
    }

}
