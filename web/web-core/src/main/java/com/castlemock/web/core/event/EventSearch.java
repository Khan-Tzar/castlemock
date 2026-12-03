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


package com.castlemock.web.core.event;

import com.castlemock.model.core.http.HttpHeader;
import com.jayway.jsonpath.JsonPath;
import org.w3c.dom.Document;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathFactory;
import java.io.StringReader;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * The conditions of a search in the requests that a mock received, and the check of one request
 * against them. A test uses it to ask whether the system under test sent the request that it
 * should have sent, how often and with what content.
 */
public final class EventSearch {

    public static final int DEFAULT_LIMIT = 100;
    public static final int MAX_LIMIT = 1000;

    /**
     * @param from       Requests from this time on, in milliseconds; null for no limit
     * @param to         Requests up to this time
     * @param status     The HTTP status of the answer
     * @param text       A text that the body of the request contains
     * @param jsonPath   A JSON path into the body of the request
     * @param xpath      An XPath into the body of the request
     * @param value      What the JSON path or the XPath has to give. Without it the path only has to give something
     * @param headerName A header of the request
     * @param headerValue What the header has to contain. Without it the header only has to be there
     * @param caller     The mark or the address of the caller
     * @param limit      How many requests are returned at most; the number that matched is always the whole number
     */
    public record Criteria(Long from, Long to, Integer status, String text, String jsonPath, String xpath, String value,
                           String headerName, String headerValue, String caller, int limit) {
    }

    private EventSearch() {
    }

    /**
     * Reads the conditions from the parameters of a request.
     *
     * @throws IllegalArgumentException When a parameter cannot be read, with the reason
     */
    public static Criteria criteria(final Map<String, String> parameters) {
        final String header = blankToNull(parameters.get("header"));
        String headerName = header;
        String headerValue = null;
        if (header != null && header.contains(":")) {
            headerName = header.substring(0, header.indexOf(':')).trim();
            headerValue = blankToNull(header.substring(header.indexOf(':') + 1));
        }
        final String jsonPath = blankToNull(parameters.get("jsonPath"));
        final String xpath = blankToNull(parameters.get("xpath"));
        if (jsonPath != null && xpath != null) {
            throw new IllegalArgumentException("Give a JSON path or an XPath, not both");
        }
        if (jsonPath != null) {
            try {
                JsonPath.compile(jsonPath);
            } catch (RuntimeException exception) {
                throw new IllegalArgumentException("The JSON path cannot be read: " + exception.getMessage());
            }
        }
        if (xpath != null) {
            try {
                XPathFactory.newInstance().newXPath().compile(xpath);
            } catch (Exception exception) {
                // The message of the parser starts with the name of its own exception
                throw new IllegalArgumentException("The XPath cannot be read: "
                        + String.valueOf(exception.getMessage()).replaceFirst("^[\\w.]+Exception: ", ""));
            }
        }
        int limit = DEFAULT_LIMIT;
        final String limitText = blankToNull(parameters.get("limit"));
        if (limitText != null) {
            limit = Math.max(0, Math.min(MAX_LIMIT, number(limitText, "limit").intValue()));
        }
        final Long status = blankToNull(parameters.get("status")) == null ? null : number(parameters.get("status"), "status");
        return new Criteria(time(parameters.get("from"), "from"), time(parameters.get("to"), "to"),
                status == null ? null : status.intValue(), blankToNull(parameters.get("text")), jsonPath, xpath,
                blankToNull(parameters.get("value")), headerName, headerValue, blankToNull(parameters.get("caller")), limit);
    }

    /**
     * @param date    When the request came
     * @param status  The HTTP status of the answer, null when the request got none
     * @param body    The body of the request
     * @param headers The headers of the request
     * @param caller  The mark or the address of the caller, null for an older event
     */
    public static boolean matches(final Criteria criteria, final Date date, final Integer status, final String body,
                                  final Collection<HttpHeader> headers, final String caller) {
        final long time = date.getTime();
        if (criteria.from() != null && time < criteria.from()) {
            return false;
        }
        if (criteria.to() != null && time > criteria.to()) {
            return false;
        }
        if (criteria.status() != null && !criteria.status().equals(status)) {
            return false;
        }
        if (criteria.caller() != null && !criteria.caller().equalsIgnoreCase(caller)) {
            return false;
        }
        if (criteria.headerName() != null && (headers == null || headers.stream().noneMatch(header ->
                criteria.headerName().equalsIgnoreCase(header.getName())
                        && (criteria.headerValue() == null || String.valueOf(header.getValue()).contains(criteria.headerValue()))))) {
            return false;
        }
        final String text = body == null ? "" : body;
        if (criteria.text() != null && !text.contains(criteria.text())) {
            return false;
        }
        if (criteria.jsonPath() != null && !jsonPathMatches(text, criteria.jsonPath(), criteria.value())) {
            return false;
        }
        return criteria.xpath() == null || xpathMatches(text, criteria.xpath(), criteria.value());
    }

    private static boolean jsonPathMatches(final String body, final String path, final String value) {
        try {
            final Object found = JsonPath.read(body, path);
            if (found == null) {
                return false;
            }
            if (found instanceof List<?> list) {
                // A path with a filter or a wildcard gives a list: one of its values has to fit
                return value == null ? !list.isEmpty() : list.stream().anyMatch(item -> value.equals(String.valueOf(item)));
            }
            return value == null || value.equals(String.valueOf(found));
        } catch (RuntimeException exception) {
            // The body is no JSON, or it does not have the path
            return false;
        }
    }

    private static boolean xpathMatches(final String body, final String path, final String value) {
        try {
            final DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            // A request is data from outside: no document type and nothing fetched from elsewhere
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            factory.setNamespaceAware(true);
            final Document document = factory.newDocumentBuilder().parse(new InputSource(new StringReader(body)));
            // The namespaces are taken off, so that a path is written by the plain names of the
            // elements: //ksvnumber finds <k:ksvnumber> whatever the prefix and the namespace are
            withoutNamespaces(document, document.getDocumentElement());
            final String found = XPathFactory.newInstance().newXPath().evaluate(path, document);
            return value == null ? !found.isEmpty() : value.equals(found.trim());
        } catch (Exception exception) {
            // The body is no XML
            return false;
        }
    }

    private static void withoutNamespaces(final Document document, final Node node) {
        Node current = node;
        if (node.getNodeType() == Node.ELEMENT_NODE && node.getLocalName() != null) {
            current = document.renameNode(node, null, node.getLocalName());
        }
        for (Node child = current.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child.getNodeType() == Node.ELEMENT_NODE) {
                // The node that takes the place of the child is the one to go on from
                final Node renamed = document.renameNode(child, null, child.getLocalName());
                withoutNamespaces(document, renamed);
                child = renamed;
            }
        }
    }

    /** A time as milliseconds or as a date and time with an offset (2026-12-03T10:15:00+02:00, ...Z) */
    private static Long time(final String value, final String name) {
        final String text = blankToNull(value);
        if (text == null) {
            return null;
        }
        if (text.chars().allMatch(Character::isDigit)) {
            return number(text, name);
        }
        try {
            return text.endsWith("Z") ? Instant.parse(text).toEpochMilli() : OffsetDateTime.parse(text).toInstant().toEpochMilli();
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException("The time '" + name + "' is milliseconds or a date and time like 2026-12-03T10:15:00Z");
        }
    }

    private static Long number(final String value, final String name) {
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("'" + name + "' is a number");
        }
    }

    private static String blankToNull(final String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

}
