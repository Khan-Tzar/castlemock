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


package com.castlemock.web.mock.rest.definition;

import com.castlemock.model.mock.rest.RestDefinitionType;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.BooleanNode;
import com.fasterxml.jackson.databind.node.DecimalNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.node.TextNode;
import io.swagger.parser.OpenAPIParser;
import io.swagger.v3.core.util.Json;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.servers.Server;
import io.swagger.v3.parser.core.models.ParseOptions;
import io.swagger.v3.parser.core.models.SwaggerParseResult;

import java.math.BigDecimal;
import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * The OpenAPI and Swagger files of a REST project, read so that a request and a mock response can
 * be checked against them: the path and the method, the required parameters and their types, the
 * content type and a JSON body.
 *
 * <p>An object is built once from the files of a project and is used by many requests at the same
 * time. WADL and RAML files are kept with the project, but nothing is checked against them.</p>
 *
 * @since 1.86
 */
public final class RestDefinition {

    /** A definition file of the project */
    public record Source(String name, RestDefinitionType type, String content) {
    }

    /**
     * A method of a path as a definition describes it.
     *
     * @param file  The definition file that it is in
     * @param parts Its parameters, its request body and its responses, without their documentation
     */
    public record Described(String method, String path, String file, Map<String, JsonNode> parts) {

        public String name() {
            return method + " " + path;
        }
    }

    private record Api(String name, OpenAPI openApi, Set<String> basePaths) {
    }

    private record Found(Api api, String template, PathItem item, List<String> values) {
    }

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Set<String> DOCUMENTATION = Set.of("description", "summary", "example", "examples", "externalDocs",
            "title", "deprecated");
    private static final int MAX_DEPTH = 60;

    private final List<Api> apis;
    private final String reason;
    private final int files;

    private RestDefinition(final List<Api> apis, final String reason, final int files) {
        this.apis = apis;
        this.reason = reason;
        this.files = files;
    }

    /**
     * @return The definition; when it cannot be used for a check, {@link #usable()} is false and
     *         {@link #reason()} says why
     */
    public static RestDefinition of(final List<Source> sources) {
        final List<Api> apis = new ArrayList<>();
        final List<String> unread = new ArrayList<>();
        int other = 0;
        for (Source source : sources) {
            if (source.type() != RestDefinitionType.OPENAPI && source.type() != RestDefinitionType.SWAGGER) {
                other++;
                continue;
            }
            try {
                final ParseOptions options = new ParseOptions();
                options.setResolve(true);
                options.setResolveFully(true);
                final SwaggerParseResult result = new OpenAPIParser().readContents(source.content(), null, options);
                final OpenAPI openApi = result == null ? null : result.getOpenAPI();
                if (openApi == null || openApi.getPaths() == null || openApi.getPaths().isEmpty()) {
                    unread.add(source.name());
                    continue;
                }
                apis.add(new Api(source.name(), openApi, basePaths(openApi)));
            } catch (RuntimeException exception) {
                unread.add(source.name());
            }
        }
        if (!apis.isEmpty()) {
            return new RestDefinition(List.copyOf(apis), null, sources.size());
        }
        if (!unread.isEmpty()) {
            return new RestDefinition(List.of(), "The definition file cannot be read as OpenAPI or Swagger: "
                    + String.join(", ", unread) + ".", sources.size());
        }
        if (other > 0) {
            return new RestDefinition(List.of(), "The project has only WADL or RAML files. Only OpenAPI and Swagger are checked.",
                    sources.size());
        }
        return new RestDefinition(List.of(), "No definition file is kept with the project. Upload the OpenAPI or Swagger file again"
                + " (Upload on the page of the project).", 0);
    }

    public boolean usable() {
        return !apis.isEmpty();
    }

    /** Why the definition cannot be used for a check; null when it can */
    public String reason() {
        return reason;
    }

    /** How many definition files the project keeps */
    public int files() {
        return files;
    }

    /**
     * @param uri     The path of the request inside the application, as the mock sees it
     * @param query   The query parameters, each with its values
     * @param headers The headers by name; the names are compared without regard to case
     * @return What does not match the definition; empty when all matches or the definition cannot be used
     */
    public List<String> request(final String method, final String uri, final Map<String, List<String>> query,
                                final Map<String, String> headers, final String contentType, final String body) {
        if (apis.isEmpty()) {
            return List.of();
        }
        final List<String> problems = new ArrayList<>();
        final Found found = find(uri);
        if (found == null) {
            return List.of("The path " + uri + " is not in the definition.");
        }
        final Operation operation = operation(found.item(), method);
        if (operation == null) {
            return List.of("The method " + method + " is not defined for the path " + found.template() + " (defined: "
                    + String.join(", ", methods(found.item())) + ").");
        }
        final Map<String, String> lower = new TreeMap<>();
        if (headers != null) {
            headers.forEach((name, value) -> lower.put(name.toLowerCase(Locale.ROOT), value));
        }
        final List<Parameter> parameters = new ArrayList<>();
        if (found.item().getParameters() != null) {
            parameters.addAll(found.item().getParameters());
        }
        if (operation.getParameters() != null) {
            parameters.addAll(operation.getParameters());
        }
        final List<String> names = names(found.template());
        for (Parameter parameter : parameters) {
            if (parameter.getName() == null || parameter.getIn() == null) {
                continue;
            }
            switch (parameter.getIn()) {
                case "query" -> {
                    final List<String> values = query == null ? null : query.get(parameter.getName());
                    if (values == null || values.isEmpty()) {
                        if (Boolean.TRUE.equals(parameter.getRequired())) {
                            problems.add("The required query parameter '" + parameter.getName() + "' is missing.");
                        }
                    } else {
                        for (String value : values) {
                            parameter(parameter, value, "query parameter", problems);
                        }
                    }
                }
                case "header" -> {
                    final String value = lower.get(parameter.getName().toLowerCase(Locale.ROOT));
                    if (value == null) {
                        if (Boolean.TRUE.equals(parameter.getRequired())) {
                            problems.add("The required header '" + parameter.getName() + "' is missing.");
                        }
                    } else {
                        parameter(parameter, value, "header", problems);
                    }
                }
                case "path" -> {
                    final int index = names.indexOf(parameter.getName());
                    if (index >= 0 && index < found.values().size() && !found.values().get(index).startsWith("{")) {
                        parameter(parameter, found.values().get(index), "path parameter", problems);
                    }
                }
                default -> { }
            }
        }
        if (operation.getRequestBody() != null) {
            final boolean empty = body == null || body.isBlank();
            if (empty) {
                if (Boolean.TRUE.equals(operation.getRequestBody().getRequired())) {
                    problems.add("The request has no body, and the definition requires one.");
                }
            } else {
                body(operation.getRequestBody().getContent(), contentType, body, false, "request", problems);
            }
        }
        return limited(problems);
    }

    /**
     * A mock response. A value that is an expression (<code>${...}</code>) is not checked: it gets
     * its value when the response is sent.
     *
     * @param uri The path of the resource of the mock response; it may hold parameters ({id})
     */
    public List<String> response(final String method, final String uri, final int status, final String contentType,
                                 final String body) {
        if (apis.isEmpty()) {
            return List.of();
        }
        final Found found = find(uri);
        if (found == null) {
            return List.of("The path " + uri + " is not in the definition.");
        }
        final Operation operation = operation(found.item(), method);
        if (operation == null) {
            return List.of("The method " + method + " is not defined for the path " + found.template() + " (defined: "
                    + String.join(", ", methods(found.item())) + ").");
        }
        if (operation.getResponses() == null || operation.getResponses().isEmpty()) {
            return List.of();
        }
        ApiResponse response = operation.getResponses().get(String.valueOf(status));
        if (response == null) {
            response = operation.getResponses().get(status / 100 + "XX");
        }
        if (response == null) {
            response = operation.getResponses().get("default");
        }
        if (response == null) {
            return List.of("The status " + status + " is not defined for " + method + " " + found.template() + " (defined: "
                    + String.join(", ", operation.getResponses().keySet()) + ").");
        }
        final List<String> problems = new ArrayList<>();
        if (response.getContent() != null && !response.getContent().isEmpty() && body != null && !body.isBlank()) {
            body(response.getContent(), contentType, body, true, "response", problems);
        }
        return limited(problems);
    }

    // --- what is described ---------------------------------------------------------------------

    /** All methods of all paths of the definition */
    public List<Described> operations() {
        final List<Described> operations = new ArrayList<>();
        for (Api api : apis) {
            for (Map.Entry<String, PathItem> path : api.openApi().getPaths().entrySet()) {
                for (Map.Entry<PathItem.HttpMethod, Operation> operation : path.getValue().readOperationsMap().entrySet()) {
                    operations.add(described(api, path.getKey(), path.getValue(), operation.getKey().name(), operation.getValue()));
                }
            }
        }
        return operations;
    }

    /**
     * @param uri The path of a resource; it may hold parameters ({id})
     * @return The method of the definition that answers for it; empty when the definition has none
     */
    public Optional<Described> operation(final String method, final String uri) {
        final Found found = apis.isEmpty() ? null : find(uri);
        final Operation operation = found == null ? null : operation(found.item(), method);
        if (operation == null) {
            return Optional.empty();
        }
        return Optional.of(described(found.api(), found.template(), found.item(), method.toUpperCase(Locale.ROOT), operation));
    }

    /**
     * @return What is different in the newer description, in words for a user; empty when nothing is.
     *         Documentation (descriptions, examples) is not compared.
     */
    public static List<String> changes(final Described before, final Described after) {
        final List<String> changes = new ArrayList<>();
        final Set<String> parts = new TreeSet<>(before.parts().keySet());
        parts.addAll(after.parts().keySet());
        for (String part : parts) {
            final JsonNode old = before.parts().get(part);
            final JsonNode now = after.parts().get(part);
            if (Objects.equals(old, now)) {
                continue;
            }
            if (old == null) {
                changes.add("The " + part + " is new.");
            } else if (now == null) {
                changes.add("The " + part + " was removed.");
            } else {
                final Set<String> removed = new TreeSet<>();
                final Set<String> added = new TreeSet<>();
                properties(old, "", removed, 0);
                properties(now, "", added, 0);
                final Set<String> same = new TreeSet<>(added);
                same.retainAll(removed);
                added.removeAll(same);
                removed.removeAll(same);
                final StringBuilder text = new StringBuilder("The " + part + " changed");
                if (!added.isEmpty()) {
                    text.append("; added: ").append(String.join(", ", added));
                }
                if (!removed.isEmpty()) {
                    text.append("; removed: ").append(String.join(", ", removed));
                }
                changes.add(text.append('.').toString());
            }
        }
        return changes;
    }

    private static Described described(final Api api, final String template, final PathItem item, final String method,
                                       final Operation operation) {
        final Map<String, JsonNode> parts = new TreeMap<>();
        final List<Parameter> parameters = new ArrayList<>();
        if (item.getParameters() != null) {
            parameters.addAll(item.getParameters());
        }
        if (operation.getParameters() != null) {
            // A parameter of the method replaces the one of the path with the same name
            parameters.addAll(operation.getParameters());
        }
        for (Parameter parameter : parameters) {
            parts.put("parameter " + parameter.getName() + " (" + parameter.getIn() + ")", plain(parameter));
        }
        if (operation.getRequestBody() != null) {
            parts.put("request body", plain(operation.getRequestBody()));
        }
        if (operation.getResponses() != null) {
            operation.getResponses().forEach((status, response) -> parts.put("response " + status, plain(response)));
        }
        return new Described(method, template, api.name(), parts);
    }

    /** A part of the definition as JSON, without what only documents it */
    private static JsonNode plain(final Object part) {
        final JsonNode node = Json.mapper().valueToTree(part);
        strip(node, false, 0);
        return node;
    }

    private static void strip(final JsonNode node, final boolean names, final int depth) {
        if (depth > MAX_DEPTH) {
            return;
        }
        if (node instanceof ObjectNode object) {
            if (!names) {
                // Inside "properties" the fields are the names of the properties, and one may be called description
                final List<String> remove = new ArrayList<>();
                object.fieldNames().forEachRemaining(name -> {
                    if (DOCUMENTATION.contains(name) || name.startsWith("x-")) {
                        remove.add(name);
                    }
                });
                object.remove(remove);
            }
            object.properties().forEach(field -> strip(field.getValue(), !names && "properties".equals(field.getKey()), depth + 1));
        } else if (node.isArray()) {
            node.forEach(item -> strip(item, false, depth + 1));
        }
    }

    /** The properties of the schemas inside a part, as paths: customer.address.city */
    private static void properties(final JsonNode node, final String prefix, final Set<String> found, final int depth) {
        if (depth > MAX_DEPTH || found.size() > 500) {
            return;
        }
        if (node.isObject()) {
            node.properties().forEach(field -> {
                if ("properties".equals(field.getKey()) && field.getValue().isObject()) {
                    field.getValue().properties().forEach(property -> {
                        found.add(prefix + property.getKey());
                        properties(property.getValue(), prefix + property.getKey() + ".", found, depth + 1);
                    });
                } else {
                    properties(field.getValue(), prefix, found, depth + 1);
                }
            });
        } else if (node.isArray()) {
            node.forEach(item -> properties(item, prefix, found, depth + 1));
        }
    }

    // --- parts ---------------------------------------------------------------------------------

    private static void body(final Content content, final String contentType, final String body, final boolean response,
                             final String what, final List<String> problems) {
        if (content == null || content.isEmpty()) {
            return;
        }
        final String type = contentType == null ? "" : contentType.split(";")[0].trim().toLowerCase(Locale.ROOT);
        MediaType media = null;
        String mediaName = null;
        for (Map.Entry<String, MediaType> entry : content.entrySet()) {
            final String defined = entry.getKey().split(";")[0].trim().toLowerCase(Locale.ROOT);
            // Without a content type of its own the body is taken for JSON
            final boolean matches = type.isEmpty()
                    ? defined.contains("json") || "*/*".equals(defined)
                    : defined.equals(type) || "*/*".equals(defined)
                    || (defined.endsWith("/*") && type.startsWith(defined.substring(0, defined.length() - 1)));
            if (matches) {
                media = entry.getValue();
                mediaName = defined;
                break;
            }
        }
        if (media == null) {
            if (!type.isEmpty()) {
                problems.add("The content type " + type + " is not defined for this " + what + " (defined: "
                        + String.join(", ", content.keySet()) + ").");
            }
            return;
        }
        final boolean anyType = "*/*".equals(mediaName) && !type.contains("json");
        if (media.getSchema() == null || !(mediaName.contains("json") || type.contains("json") || anyType)) {
            return;
        }
        final JsonNode json;
        try {
            json = MAPPER.readTree(body);
        } catch (Exception exception) {
            // An expression outside a string makes the text of a mock response something else than JSON until it is
            // sent, and a definition that allows any content type does not say that the body is JSON
            if (!anyType && (!response || !body.contains("${"))) {
                problems.add("The body of the " + what + " is not valid JSON: " + first(exception.getMessage()));
            }
            return;
        }
        final List<String> found = new ArrayList<>();
        JsonSchemaCheck.check(media.getSchema(), json, "$", found);
        for (String problem : found) {
            if (!response || !problem.contains("${")) {
                problems.add(problem);
            }
        }
    }

    private static void parameter(final Parameter parameter, final String value, final String what, final List<String> problems) {
        final Schema<?> schema = parameter.getSchema();
        if (schema == null || value == null) {
            return;
        }
        final String type = JsonSchemaCheck.type(schema);
        if ("array".equals(type)) {
            for (String item : value.split(",")) {
                value(schema.getItems(), item, what, parameter.getName(), problems);
            }
        } else {
            value(schema, value, what, parameter.getName(), problems);
        }
    }

    private static void value(final Schema<?> schema, final String value, final String what, final String name,
                              final List<String> problems) {
        if (schema == null) {
            return;
        }
        final String type = JsonSchemaCheck.type(schema);
        final JsonNode node;
        try {
            if ("integer".equals(type) || "number".equals(type)) {
                node = DecimalNode.valueOf(new BigDecimal(value.trim()));
            } else if ("boolean".equals(type)) {
                if (!"true".equals(value) && !"false".equals(value)) {
                    throw new NumberFormatException();
                }
                node = BooleanNode.valueOf("true".equals(value));
            } else {
                node = TextNode.valueOf(value);
            }
        } catch (NumberFormatException exception) {
            problems.add("The " + what + " '" + name + "' has the value '" + shorten(value) + "', expected "
                    + ("integer".equals(type) ? "an integer" : "a " + type) + ".");
            return;
        }
        final List<String> found = new ArrayList<>();
        JsonSchemaCheck.check(schema, node, "The " + what + " '" + name + "'", found);
        problems.addAll(found);
    }

    /** The path of the definition that the path of a request matches; the one with the most fixed parts wins */
    private Found find(final String uri) {
        final String path = clean(uri);
        Found best = null;
        int bestFixed = -1;
        for (Api api : apis) {
            final Set<String> candidates = new LinkedHashSet<>();
            candidates.add(path);
            for (String base : api.basePaths()) {
                if (path.startsWith(base + "/")) {
                    candidates.add(path.substring(base.length()));
                }
            }
            for (String candidate : candidates) {
                final String[] parts = split(candidate);
                for (Map.Entry<String, PathItem> entry : api.openApi().getPaths().entrySet()) {
                    final String[] template = split(clean(entry.getKey()));
                    if (template.length != parts.length) {
                        continue;
                    }
                    int fixed = 0;
                    boolean matches = true;
                    final List<String> values = new ArrayList<>();
                    for (int index = 0; index < parts.length && matches; index++) {
                        if (template[index].startsWith("{") && template[index].endsWith("}")) {
                            values.add(parts[index]);
                            matches = !parts[index].isEmpty();
                        } else {
                            matches = template[index].equals(parts[index]);
                            fixed++;
                        }
                    }
                    if (matches && fixed > bestFixed) {
                        best = new Found(api, entry.getKey(), entry.getValue(), values);
                        bestFixed = fixed;
                    }
                }
            }
        }
        return best;
    }

    private static Operation operation(final PathItem item, final String method) {
        for (Map.Entry<PathItem.HttpMethod, Operation> entry : item.readOperationsMap().entrySet()) {
            if (entry.getKey().name().equalsIgnoreCase(method)) {
                return entry.getValue();
            }
        }
        return null;
    }

    private static List<String> methods(final PathItem item) {
        final List<String> methods = new ArrayList<>();
        item.readOperationsMap().keySet().forEach(method -> methods.add(method.name()));
        return methods;
    }

    /** The names of the parameters of a path, in their order: /pets/{petId}/toys/{toyId} gives petId, toyId */
    private static List<String> names(final String template) {
        final List<String> names = new ArrayList<>();
        for (String part : split(clean(template))) {
            if (part.startsWith("{") && part.endsWith("}")) {
                names.add(part.substring(1, part.length() - 1));
            }
        }
        return names;
    }

    /** The paths of the servers of the definition (/v1 of https://api.example.org/v1): a mock may be called with or without */
    private static Set<String> basePaths(final OpenAPI openApi) {
        final Set<String> paths = new LinkedHashSet<>();
        if (openApi.getServers() != null) {
            for (Server server : openApi.getServers()) {
                try {
                    final String url = server.getUrl() == null ? "" : server.getUrl().replaceAll("\\{[^}]*}", "x");
                    final String path = url.startsWith("/") ? url : URI.create(url).getPath();
                    final String base = path == null ? "" : clean(path);
                    if (!base.isEmpty() && !"/".equals(base)) {
                        paths.add(base);
                    }
                } catch (RuntimeException exception) {
                    // An address that is not a URL has no base path
                }
            }
        }
        return paths;
    }

    private static String clean(final String path) {
        String clean = path == null ? "" : path.trim();
        final int query = clean.indexOf('?');
        if (query >= 0) {
            clean = clean.substring(0, query);
        }
        while (clean.length() > 1 && clean.endsWith("/")) {
            clean = clean.substring(0, clean.length() - 1);
        }
        return clean.startsWith("/") ? clean : "/" + clean;
    }

    private static String[] split(final String path) {
        return path.length() <= 1 ? new String[0] : path.substring(1).split("/", -1);
    }

    private static List<String> limited(final List<String> problems) {
        final List<String> distinct = new ArrayList<>(new LinkedHashSet<>(problems));
        return distinct.size() > JsonSchemaCheck.MAX_PROBLEMS ? List.copyOf(distinct.subList(0, JsonSchemaCheck.MAX_PROBLEMS))
                : List.copyOf(distinct);
    }

    private static String first(final String message) {
        final String text = message == null ? "" : message.split("\n")[0].trim();
        return shorten(text.length() > 200 ? text.substring(0, 200) : text);
    }

    private static String shorten(final String value) {
        return value.length() > 80 && !value.contains(" ") ? value.substring(0, 80) + "..." : value;
    }

}
