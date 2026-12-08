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



package com.castlemock.web.mock.grpc.definition;

import com.castlemock.model.mock.grpc.domain.GrpcProtoFileType;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.XMLConstants;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What two versions of a WSDL say about the same method. An method is described by its GRPC
 * version, the elements of its request and its response, and every type, element and group that
 * these are built from. Two descriptions are compared as text, so a change of documentation, of
 * prefixes or of the order of the attributes is not a change.
 *
 * @since 1.86
 */
public final class GrpcDefinitionDifference {

    /**
     * An method of a protoService as a definition describes it.
     *
     * @param request              The parts of the request message
     * @param response             The parts of the response message
     * @param requestDeclarations  The declarations that the request is built from, each as normalized text
     * @param responseDeclarations The same for the response
     */
    public record Described(String protoService, String method, String grpcVersion, String request, String response,
                            Map<String, String> requestDeclarations, Map<String, String> responseDeclarations) {
    }

    private record Declared(Element element, String form) {
    }

    /** More changes of one method than this are counted, not listed */
    static final int MAX_CHANGES = 8;
    // A definition that is larger than this is compared as far as it was read
    private static final int MAX_DECLARATIONS = 5000;

    private static final String XSD = XMLConstants.W3C_XML_SCHEMA_NS_URI;
    private static final String WSDL = "http://schemas.xmlgrpc.org/wsdl/";
    private static final String GRPC11 = "http://schemas.xmlgrpc.org/wsdl/grpc/";
    private static final String GRPC12 = "http://schemas.xmlgrpc.org/wsdl/grpc12/";
    private static final String MISSING = "(not in the definition)";
    private static final Map<String, String> KINDS = Map.of("element", "element", "complexType", "type",
            "simpleType", "type", "group", "group", "attributeGroup", "attribute group", "attribute", "attribute");
    private static final Pattern NAME = Pattern.compile(" name=\"([^\"]*)\"");

    private GrpcDefinitionDifference() {
    }

    /** The name of an method in the lists: the protoService and the method */
    public static String key(final String protoService, final String method) {
        return protoService + " / " + method;
    }

    /**
     * @param sources The WSDL files and the schema files of a definition
     * @return The methods of the protoServices, by {@link #key(String, String)}, in the order of the definition
     * @throws IllegalArgumentException When a file cannot be read; the message says which
     */
    public static Map<String, Described> methods(final List<GrpcDefinition.Source> sources) {
        final List<Element> definitions = new ArrayList<>();
        final Map<String, Declared> declarations = new HashMap<>();
        for (GrpcDefinition.Source source : sources) {
            if (source.content() == null || source.content().isBlank()) {
                continue;
            }
            final Document document;
            try {
                document = GrpcDefinition.parse(source.content());
            } catch (Exception exception) {
                throw new IllegalArgumentException("The file " + source.name() + " cannot be read: it is not well-formed XML.");
            }
            final Element root = document.getDocumentElement();
            if (source.type() == GrpcProtoFileType.SCHEMA) {
                declare(root, declarations);
                continue;
            }
            if (!WSDL.equals(root.getNamespaceURI()) || !"definitions".equals(root.getLocalName())) {
                throw new IllegalArgumentException("The file " + source.name() + " is not a WSDL: its first element is "
                        + root.getLocalName() + ".");
            }
            definitions.add(root);
            final NodeList schemas = root.getElementsByTagNameNS(XSD, "schema");
            for (int index = 0; index < schemas.getLength(); index++) {
                declare((Element) schemas.item(index), declarations);
            }
        }

        final Map<String, Element> messages = new HashMap<>();
        final Map<String, Element> protoServiceTypes = new HashMap<>();
        final Map<String, Element> bindings = new HashMap<>();
        for (Element definition : definitions) {
            for (Element child : children(definition, WSDL, null)) {
                final Map<String, Element> target = switch (child.getLocalName()) {
                    case "message" -> messages;
                    case "protoServiceType" -> protoServiceTypes;
                    case "binding" -> bindings;
                    default -> null;
                };
                if (target != null) {
                    target.putIfAbsent(child.getAttribute("name"), child);
                }
            }
        }

        final Map<String, Described> methods = new LinkedHashMap<>();
        for (Element definition : definitions) {
            for (Element service : children(definition, WSDL, "service")) {
                for (Element protoService : children(service, WSDL, "protoService")) {
                    final Element binding = bindings.get(local(protoService.getAttribute("binding")));
                    if (binding == null) {
                        continue;
                    }
                    final String grpcVersion = !children(binding, GRPC11, "binding").isEmpty() ? "1.1"
                            : !children(binding, GRPC12, "binding").isEmpty() ? "1.2" : null;
                    final Element protoServiceType = protoServiceTypes.get(local(binding.getAttribute("type")));
                    for (Element bound : children(binding, WSDL, "method")) {
                        final String name = bound.getAttribute("name");
                        Element message = null;
                        Element answer = null;
                        if (protoServiceType != null) {
                            for (Element method : children(protoServiceType, WSDL, "method")) {
                                if (name.equals(method.getAttribute("name"))) {
                                    message = message(method, "input", messages);
                                    answer = message(method, "output", messages);
                                }
                            }
                        }
                        final Map<String, String> requestDeclarations = new TreeMap<>();
                        final Map<String, String> responseDeclarations = new TreeMap<>();
                        final String request = parts(message, declarations, requestDeclarations);
                        final String response = parts(answer, declarations, responseDeclarations);
                        methods.putIfAbsent(key(protoService.getAttribute("name"), name), new Described(protoService.getAttribute("name"),
                                name, grpcVersion, request, response, requestDeclarations, responseDeclarations));
                    }
                }
            }
        }
        return methods;
    }

    /**
     * @return What is different in the newer description, in words for a user; empty when nothing is
     */
    public static List<String> changes(final Described before, final Described after) {
        final List<String> changes = new ArrayList<>();
        if (!Objects.equals(before.grpcVersion(), after.grpcVersion())) {
            changes.add("The GRPC version was " + shown(before.grpcVersion()) + " and is " + shown(after.grpcVersion()) + ".");
        }
        if (!Objects.equals(before.request(), after.request())) {
            changes.add("The request was " + shown(before.request()) + " and is " + shown(after.request()) + ".");
        }
        if (!Objects.equals(before.response(), after.response())) {
            changes.add("The response was " + shown(before.response()) + " and is " + shown(after.response()) + ".");
        }
        declarations("Request", before.requestDeclarations(), after.requestDeclarations(), changes);
        declarations("Response", before.responseDeclarations(), after.responseDeclarations(), changes);
        if (changes.size() > MAX_CHANGES) {
            final int more = changes.size() - MAX_CHANGES;
            final List<String> limited = new ArrayList<>(changes.subList(0, MAX_CHANGES));
            limited.add("... and " + more + " more");
            return limited;
        }
        return changes;
    }

    private static void declarations(final String where, final Map<String, String> before, final Map<String, String> after,
                                     final List<String> changes) {
        final Set<String> keys = new TreeSet<>(before.keySet());
        keys.addAll(after.keySet());
        for (String key : keys) {
            final String old = before.get(key);
            final String now = after.get(key);
            if (Objects.equals(old, now)) {
                continue;
            }
            final String name = key.replaceFirst("\\{[^}]*}", "");
            if (old == null) {
                changes.add(where + ": the " + name + " is new.");
            } else if (now == null) {
                changes.add(where + ": the " + name + " is not used any more.");
            } else if (MISSING.equals(now)) {
                changes.add(where + ": the " + name + " is not in the definition any more.");
            } else {
                final Set<String> added = names(now);
                final Set<String> removed = names(old);
                final Set<String> same = new LinkedHashSet<>(added);
                same.retainAll(removed);
                added.removeAll(same);
                removed.removeAll(same);
                final StringBuilder text = new StringBuilder(where + ": the " + name + " changed");
                if (!added.isEmpty()) {
                    text.append("; added: ").append(String.join(", ", added));
                }
                if (!removed.isEmpty()) {
                    text.append("; removed: ").append(String.join(", ", removed));
                }
                changes.add(text.append('.').toString());
            }
        }
    }

    /** The names that a declaration gives to what is inside it: its elements and attributes */
    private static Set<String> names(final String declaration) {
        final Set<String> names = new LinkedHashSet<>();
        final Matcher matcher = NAME.matcher(declaration);
        // The first name is the one of the declaration itself
        boolean first = true;
        while (matcher.find()) {
            if (!first) {
                names.add(matcher.group(1));
            }
            first = false;
        }
        return names;
    }

    private static String shown(final String value) {
        return value == null || value.isEmpty() ? "not given" : value.replaceAll("\\{[^}]*}", "");
    }

    // --- The WSDL --------------------------------------------------------------------------------

    private static Element message(final Element method, final String direction, final Map<String, Element> messages) {
        final List<Element> found = children(method, WSDL, direction);
        return found.isEmpty() ? null : messages.get(local(found.get(0).getAttribute("message")));
    }

    /** The parts of a message as text, and what they are built from into the collection */
    private static String parts(final Element message, final Map<String, Declared> declarations,
                                final Map<String, String> collected) {
        if (message == null) {
            return "";
        }
        final List<String> parts = new ArrayList<>();
        for (Element part : children(message, WSDL, "part")) {
            final boolean element = part.hasAttribute("element");
            final String name = qualified(part, part.getAttribute(element ? "element" : "type"));
            parts.add((element ? "element " : "type ") + name);
            if (!name.startsWith("xs:")) {
                collect((element ? "element " : "type ") + name, declarations, collected);
            }
        }
        return String.join(", ", parts);
    }

    // --- The schemas -----------------------------------------------------------------------------

    private static void declare(final Element schema, final Map<String, Declared> declarations) {
        if (!XSD.equals(schema.getNamespaceURI()) || !"schema".equals(schema.getLocalName())) {
            return;
        }
        final String namespace = schema.getAttribute("targetNamespace");
        final String form = "elements " + schema.getAttribute("elementFormDefault") + ", attributes "
                + schema.getAttribute("attributeFormDefault");
        for (Element child : children(schema, XSD, null)) {
            final String kind = KINDS.get(child.getLocalName());
            if (kind != null && child.hasAttribute("name")) {
                declarations.putIfAbsent(kind + " " + name(namespace, child.getAttribute("name")), new Declared(child, form));
            }
        }
    }

    /** A declaration and all that it refers to, each as normalized text */
    private static void collect(final String start, final Map<String, Declared> declarations, final Map<String, String> collected) {
        final Deque<String> open = new ArrayDeque<>();
        open.push(start);
        while (!open.isEmpty() && collected.size() < MAX_DECLARATIONS) {
            final String key = open.pop();
            if (collected.containsKey(key)) {
                continue;
            }
            Declared declared = declarations.get(key);
            if (declared == null) {
                // A schema without a namespace that is included takes the namespace of the one that includes it
                declared = declarations.get(key.replaceFirst("\\{[^}]*}", ""));
            }
            if (declared == null) {
                collected.put(key, MISSING);
                continue;
            }
            final StringBuilder text = new StringBuilder("[" + declared.form() + "]");
            final Set<String> references = new LinkedHashSet<>();
            normalized(declared.element(), text, references);
            collected.put(key, text.toString());
            references.forEach(open::push);
        }
    }

    private static void normalized(final Element element, final StringBuilder text, final Set<String> references) {
        final boolean schema = XSD.equals(element.getNamespaceURI());
        if (schema && "annotation".equals(element.getLocalName())) {
            return;
        }
        text.append('<').append(element.getLocalName());
        final Map<String, String> attributes = new TreeMap<>();
        final NamedNodeMap all = element.getAttributes();
        for (int index = 0; index < all.getLength(); index++) {
            final Node attribute = all.item(index);
            final String name = attribute.getLocalName() == null ? attribute.getNodeName() : attribute.getLocalName();
            if (XMLConstants.XMLNS_ATTRIBUTE_NS_URI.equals(attribute.getNamespaceURI()) || "xmlns".equals(name) || "id".equals(name)) {
                continue;
            }
            String value = attribute.getNodeValue();
            if (schema && attribute.getNamespaceURI() == null) {
                final String kind = switch (name) {
                    case "type", "base", "itemType", "memberTypes" -> "type";
                    case "substitutionGroup" -> "element";
                    case "ref" -> KINDS.get(element.getLocalName());
                    default -> null;
                };
                if (kind != null) {
                    final List<String> names = new ArrayList<>();
                    for (String one : value.trim().split("\\s+")) {
                        if (one.isEmpty()) {
                            continue;
                        }
                        final String qualified = qualified(element, one);
                        names.add(qualified);
                        if (!qualified.startsWith("xs:")) {
                            references.add(kind + " " + qualified);
                        }
                    }
                    value = String.join(" ", names);
                }
            }
            attributes.put(name, value);
        }
        attributes.forEach((name, value) -> text.append(' ').append(name).append("=\"").append(value).append('"'));
        text.append('>');
        for (Node node = element.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element child) {
                normalized(child, text, references);
            } else if (node.getNodeType() == Node.TEXT_NODE || node.getNodeType() == Node.CDATA_SECTION_NODE) {
                text.append(node.getNodeValue().trim());
            }
        }
        text.append("</>");
    }

    /** prefix:name as {namespace}name; a name of XML Schema itself as xs:name */
    private static String qualified(final Element context, final String value) {
        final int colon = value.indexOf(':');
        final String namespace = context.lookupNamespaceURI(colon < 0 ? null : value.substring(0, colon));
        final String local = value.substring(colon + 1);
        return XSD.equals(namespace) ? "xs:" + local : name(namespace, local);
    }

    private static String name(final String namespace, final String local) {
        return namespace == null || namespace.isEmpty() ? local : "{" + namespace + "}" + local;
    }

    private static String local(final String name) {
        return name.substring(name.indexOf(':') + 1);
    }

    /** The child elements of a namespace; with a null name all of them */
    private static List<Element> children(final Element parent, final String namespace, final String localName) {
        final List<Element> children = new ArrayList<>();
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element && namespace.equals(element.getNamespaceURI())
                    && (localName == null || localName.equals(element.getLocalName()))) {
                children.add(element);
            }
        }
        return children;
    }

}
