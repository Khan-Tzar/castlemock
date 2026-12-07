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

package com.castlemock.model.core.rule;

import com.castlemock.model.core.http.HttpParameter;
import com.jayway.jsonpath.Configuration;
import com.jayway.jsonpath.JsonPath;
import com.jayway.jsonpath.Option;
import org.w3c.dom.Document;
import org.xml.sax.InputSource;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathExpressionException;
import javax.xml.xpath.XPathFactory;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Finds the rule that a request matches, and checks a new rule.
 */
public final class ResponseRules {

    /** The most rules of one operation or method */
    public static final int MAX_RULES = 200;
    public static final int MAX_PATH = 1000;
    public static final int MAX_VALUE = 500;

    private static final Configuration JSON = Configuration.defaultConfiguration()
            .addOptions(Option.SUPPRESS_EXCEPTIONS, Option.ALWAYS_RETURN_LIST);

    private ResponseRules() {
    }

    /** A rule that cannot be made or removed, with the reason for the user */
    public static final class RuleException extends IllegalArgumentException {

        private static final long serialVersionUID = 1L;

        public RuleException(final String message) {
            super(message);
        }
    }

    /** A new rule as a page or the REST API asks for it */
    public record Request(ResponseRuleSource source, String path, String label, String value, String mockResponseId) {
    }

    /**
     * The rules with the new one at the end; a rule for the same field and the same value is
     * replaced by it.
     *
     * @param mockResponseIds The mock responses of the operation or method
     * @throws RuleException When the rule cannot be made
     */
    public static List<ResponseRule> add(final List<ResponseRule> current, final Request request,
                                         final Collection<String> mockResponseIds, final String user) {
        if (request == null) {
            throw new RuleException("The rule is missing");
        }
        final Optional<String> problem = problem(request.source(), request.path(), request.value());
        if (problem.isPresent()) {
            throw new RuleException(problem.get());
        }
        if (request.mockResponseId() == null || !mockResponseIds.contains(request.mockResponseId())) {
            throw new RuleException("Choose one of the mock responses of this operation or method");
        }
        final String label = request.label() == null ? null : request.label().trim();
        final ResponseRule rule = ResponseRule.builder()
                .id(UUID.randomUUID().toString().replace("-", "").substring(0, 12))
                .source(request.source())
                .path(request.path().trim())
                .label(label == null || label.isEmpty() ? null : label.substring(0, Math.min(label.length(), MAX_PATH)))
                .value(request.value().trim())
                .mockResponseId(request.mockResponseId())
                .createdBy(user)
                .created(new Date())
                .build();
        final List<ResponseRule> rules = new ArrayList<>(current == null ? List.of() : current);
        final boolean replaced = rules.removeIf(existing -> existing.sameCase(rule));
        if (!replaced && rules.size() >= MAX_RULES) {
            throw new RuleException("An operation or method has at most " + MAX_RULES + " rules: remove one first");
        }
        rules.add(rule);
        return rules;
    }

    /**
     * @throws RuleException When there is no such rule
     */
    public static List<ResponseRule> remove(final List<ResponseRule> current, final String ruleId) {
        final List<ResponseRule> rules = new ArrayList<>(current == null ? List.of() : current);
        if (!rules.removeIf(rule -> rule.getId().equals(ruleId))) {
            throw new RuleException("There is no such rule: it was removed already");
        }
        return rules;
    }

    /**
     * The first rule, in the order of the list, whose value is the value of the request at its
     * path; a body that is not XML or not JSON matches no rule that reads it.
     *
     * @param rules      The rules of the operation or method
     * @param body       The body of the request, or the SOAP envelope
     * @param parameters The query parameters of the request
     */
    public static Optional<ResponseRule> first(final List<ResponseRule> rules, final String body,
                                               final Collection<HttpParameter> parameters) {
        if (rules == null || rules.isEmpty()) {
            return Optional.empty();
        }
        // The body is read once for all rules, and only when a rule needs it
        Document document = null;
        boolean documentRead = false;
        Object json = null;
        boolean jsonRead = false;
        for (final ResponseRule rule : rules) {
            final Optional<String> value;
            switch (rule.getSource()) {
                case XPATH -> {
                    if (!documentRead) {
                        document = xml(body);
                        documentRead = true;
                    }
                    value = document == null ? Optional.empty() : xpath(document, rule.getPath());
                }
                case JSON_PATH -> {
                    if (!jsonRead) {
                        json = json(body);
                        jsonRead = true;
                    }
                    value = json == null ? Optional.empty() : jsonPath(json, rule.getPath());
                }
                case QUERY_PARAMETER -> value = parameters == null ? Optional.empty() : parameters.stream()
                        .filter(parameter -> rule.getPath().equals(parameter.getName()))
                        .map(HttpParameter::getValue)
                        .filter(rule.getValue()::equals)
                        .findFirst();
                default -> value = Optional.empty();
            }
            if (value.isPresent() && value.get().trim().equals(rule.getValue())) {
                return Optional.of(rule);
            }
        }
        return Optional.empty();
    }

    /**
     * @return Why the path and the value cannot be a rule, or empty when they can
     */
    public static Optional<String> problem(final ResponseRuleSource source, final String path, final String value) {
        if (source == null) {
            return Optional.of("Choose where the value is read: XPATH, JSON_PATH or QUERY_PARAMETER");
        }
        if (path == null || path.isBlank()) {
            return Optional.of("The field of the request is missing");
        }
        if (path.length() > MAX_PATH) {
            return Optional.of("The path of the field is longer than " + MAX_PATH + " characters");
        }
        if (value == null || value.isBlank()) {
            return Optional.of("The value is missing: a rule needs the value that the request has in the field");
        }
        if (value.length() > MAX_VALUE) {
            return Optional.of("The value is longer than " + MAX_VALUE + " characters");
        }
        try {
            switch (source) {
                case XPATH -> XPathFactory.newInstance().newXPath().compile(path);
                case JSON_PATH -> JsonPath.compile(path);
                default -> {
                }
            }
        } catch (XPathExpressionException | RuntimeException exception) {
            return Optional.of("The path of the field cannot be read: " + exception.getMessage());
        }
        return Optional.empty();
    }

    private static Document xml(final String body) {
        if (body == null || body.isBlank() || !body.trim().startsWith("<")) {
            return null;
        }
        try {
            final DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            return factory.newDocumentBuilder().parse(new InputSource(new StringReader(body)));
        } catch (Exception exception) {
            return null;
        }
    }

    private static Optional<String> xpath(final Document document, final String path) {
        try {
            return Optional.ofNullable((String) XPathFactory.newInstance().newXPath().compile(path)
                    .evaluate(document, XPathConstants.STRING));
        } catch (XPathExpressionException | RuntimeException exception) {
            return Optional.empty();
        }
    }

    private static Object json(final String body) {
        if (body == null || body.isBlank()) {
            return null;
        }
        final String trimmed = body.trim();
        if (!trimmed.startsWith("{") && !trimmed.startsWith("[")) {
            return null;
        }
        try {
            return JSON.jsonProvider().parse(trimmed);
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private static Optional<String> jsonPath(final Object json, final String path) {
        try {
            final Object result = JsonPath.using(JSON).parse(json).read(path);
            if (result instanceof List<?> list) {
                return list.size() == 1 && list.get(0) != null && !(list.get(0) instanceof java.util.Map)
                        && !(list.get(0) instanceof List) ? Optional.of(String.valueOf(list.get(0))) : Optional.empty();
            }
            return Optional.ofNullable(result).map(String::valueOf);
        } catch (RuntimeException exception) {
            return Optional.empty();
        }
    }
}
