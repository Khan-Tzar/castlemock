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
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

public class RestDefinitionTest {

    private static final String OPENAPI = """
            openapi: 3.0.3
            info: {title: Shop, version: "1"}
            servers:
              - url: https://api.example.org/v1
            paths:
              /orders:
                get:
                  parameters:
                    - {name: limit, in: query, required: true, schema: {type: integer, minimum: 1, maximum: 100}}
                    - {name: state, in: query, schema: {type: string, enum: [OPEN, CLOSED]}}
                    - {name: X-Tenant, in: header, required: true, schema: {type: string, minLength: 3}}
                  responses:
                    "200":
                      description: ok
                      content:
                        application/json:
                          schema:
                            type: array
                            items: {$ref: '#/components/schemas/Order'}
                post:
                  requestBody:
                    required: true
                    content:
                      application/json:
                        schema: {$ref: '#/components/schemas/Order'}
                  responses:
                    "201":
                      description: created
                      content:
                        application/json:
                          schema: {$ref: '#/components/schemas/Order'}
                    "400": {description: bad}
              /orders/{orderId}:
                parameters:
                  - {name: orderId, in: path, required: true, schema: {type: integer}}
                get:
                  responses:
                    "200":
                      description: ok
                      content:
                        application/json:
                          schema: {$ref: '#/components/schemas/Order'}
                    default: {description: error}
              /orders/latest:
                get:
                  responses:
                    "200": {description: ok}
            components:
              schemas:
                Order:
                  type: object
                  additionalProperties: false
                  required: [id, state]
                  properties:
                    id: {type: integer}
                    state: {type: string, enum: [OPEN, CLOSED]}
                    created: {type: string, format: date}
                    note: {type: string, nullable: true, maxLength: 5}
                    lines:
                      type: array
                      minItems: 1
                      items:
                        type: object
                        required: [sku]
                        properties:
                          sku: {type: string, pattern: '^[A-Z]{3}$'}
                          quantity: {type: integer, minimum: 1}
            """;

    private static final String SWAGGER = """
            {"swagger": "2.0", "info": {"title": "Old", "version": "1"}, "basePath": "/api",
             "paths": {"/users": {"post": {"consumes": ["application/json"],
               "parameters": [{"name": "body", "in": "body", "required": true,
                 "schema": {"type": "object", "required": ["name"], "properties": {"name": {"type": "string"}, "age": {"type": "integer"}}}}],
               "responses": {"200": {"description": "ok", "schema": {"type": "object", "properties": {"id": {"type": "integer"}}}}}}}}}
            """;

    private static RestDefinition shop() {
        return RestDefinition.of(List.of(new RestDefinition.Source("shop.yaml", RestDefinitionType.OPENAPI, OPENAPI)));
    }

    private static List<String> get(final RestDefinition definition, final String uri, final Map<String, List<String>> query) {
        return definition.request("GET", uri, query, Map.of("x-tenant", "acme"), null, null);
    }

    private static List<String> post(final RestDefinition definition, final String body) {
        return definition.request("POST", "/orders", Map.of(), Map.of(), "application/json; charset=UTF-8", body);
    }

    @Test
    public void aRequestThatMatchesHasNoProblem() {
        final RestDefinition definition = shop();
        Assertions.assertTrue(definition.usable(), definition.reason());
        Assertions.assertEquals(List.of(), get(definition, "/orders", Map.of("limit", List.of("10"), "state", List.of("OPEN"))));
        // With the path of the server in front, and with a slash at the end
        Assertions.assertEquals(List.of(), get(definition, "/v1/orders/", Map.of("limit", List.of("10"))));
        Assertions.assertEquals(List.of(), get(definition, "/orders/42", Map.of()));
        Assertions.assertEquals(List.of(), post(definition,
                "{\"id\": 1, \"state\": \"OPEN\", \"created\": \"2026-01-31\", \"note\": null, \"lines\": [{\"sku\": \"ABC\", \"quantity\": 2}]}"));
    }

    @Test
    public void unknownPathAndMethodAreNamed() {
        final RestDefinition definition = shop();
        Assertions.assertEquals(List.of("The path /customers is not in the definition."), get(definition, "/customers", Map.of()));
        final List<String> method = definition.request("DELETE", "/orders", Map.of(), Map.of(), null, null);
        Assertions.assertEquals(1, method.size());
        Assertions.assertTrue(method.get(0).startsWith("The method DELETE is not defined for the path /orders (defined: "), method.toString());
        // The fixed path wins over the one with a parameter: "latest" is not checked as an order id
        Assertions.assertEquals(List.of(), get(definition, "/orders/latest", Map.of()));
    }

    @Test
    public void parametersAreCheckedForPresenceAndType() {
        final RestDefinition definition = shop();
        final List<String> problems = definition.request("GET", "/orders",
                Map.of("limit", List.of("many"), "state", List.of("LOST")), Map.of("X-Tenant", "a"), null, null);
        Assertions.assertTrue(problems.contains("The query parameter 'limit' has the value 'many', expected an integer."), problems.toString());
        Assertions.assertTrue(problems.stream().anyMatch(problem -> problem.contains("'state'") && problem.contains("LOST")), problems.toString());
        Assertions.assertTrue(problems.stream().anyMatch(problem -> problem.contains("'X-Tenant'")), problems.toString());

        final List<String> missing = definition.request("GET", "/orders", Map.of(), Map.of(), null, null);
        Assertions.assertTrue(missing.contains("The required query parameter 'limit' is missing."), missing.toString());
        Assertions.assertTrue(missing.contains("The required header 'X-Tenant' is missing."), missing.toString());

        Assertions.assertTrue(get(definition, "/orders", Map.of("limit", List.of("500"))).get(0).contains("above 100"));
        Assertions.assertTrue(get(definition, "/orders/abc", Map.of()).get(0).contains("path parameter 'orderId'"));
    }

    @Test
    public void theBodyIsCheckedAgainstItsSchema() {
        final RestDefinition definition = shop();
        final List<String> problems = post(definition,
                "{\"id\": \"one\", \"created\": \"31.01.2026\", \"note\": \"much too long\", \"extra\": 1, \"lines\": [{\"sku\": \"abc\", \"quantity\": 0}, {}]}");
        final String all = problems.toString();
        Assertions.assertTrue(all.contains("$.id: expected an integer, found the string \"one\""), all);
        Assertions.assertTrue(all.contains("$: the required field 'state' is missing"), all);
        Assertions.assertTrue(all.contains("$: the field 'extra' is not in the definition"), all);
        Assertions.assertTrue(all.contains("$.created: the value \"31.01.2026\" is not a date"), all);
        Assertions.assertTrue(all.contains("$.note: the string has 13 characters, at most 5 are allowed"), all);
        Assertions.assertTrue(all.contains("$.lines[0].sku: the value \"abc\" does not match the pattern"), all);
        Assertions.assertTrue(all.contains("$.lines[0].quantity: the value 0 is below 1"), all);
        Assertions.assertTrue(all.contains("$.lines[1]: the required field 'sku' is missing"), all);

        Assertions.assertEquals(List.of("The request has no body, and the definition requires one."), post(definition, " "));
        Assertions.assertTrue(post(definition, "{not json").get(0).startsWith("The body of the request is not valid JSON"));
        Assertions.assertTrue(post(definition, "[]").get(0).contains("expected an object, found an array"));
        final List<String> type = definition.request("POST", "/orders", Map.of(), Map.of(), "text/xml", "<order/>");
        Assertions.assertTrue(type.get(0).startsWith("The content type text/xml is not defined for this request"), type.toString());
    }

    @Test
    public void aMockResponseIsCheckedForItsStatusAndBody() {
        final RestDefinition definition = shop();
        Assertions.assertEquals(List.of(), definition.response("GET", "/orders/{id}", 200, "application/json",
                "{\"id\": 7, \"state\": \"CLOSED\"}"));
        // The status that only "default" covers, and a response without a body
        Assertions.assertEquals(List.of(), definition.response("GET", "/orders/{id}", 503, null, "down"));
        Assertions.assertEquals(List.of(), definition.response("POST", "/orders", 400, null, null));
        // An expression gets its value when the response is sent
        Assertions.assertEquals(List.of(), definition.response("GET", "/orders/{id}", 200, "application/json",
                "{\"id\": ${RANDOM_INTEGER()}, \"state\": \"OPEN\"}"));
        Assertions.assertEquals(List.of(), definition.response("GET", "/orders/{id}", 200, "application/json",
                "{\"id\": 1, \"state\": \"${PATH_PARAMETER(state)}\"}"));

        final List<String> status = definition.response("POST", "/orders", 500, "application/json", "{}");
        Assertions.assertTrue(status.get(0).startsWith("The status 500 is not defined for POST /orders (defined: 201, 400)"), status.toString());
        final List<String> body = definition.response("GET", "/orders", 200, null, "[{\"id\": 1}]");
        Assertions.assertEquals(List.of("$[0]: the required field 'state' is missing"), body);
        Assertions.assertTrue(definition.response("GET", "/nowhere", 200, null, "{}").get(0).contains("is not in the definition"));
    }

    @Test
    public void aSwaggerFileIsCheckedTheSameWay() {
        final RestDefinition definition = RestDefinition.of(List.of(new RestDefinition.Source("old.json", RestDefinitionType.SWAGGER, SWAGGER)));
        Assertions.assertTrue(definition.usable(), definition.reason());
        Assertions.assertEquals(List.of(), definition.request("POST", "/users", Map.of(), Map.of(), "application/json", "{\"name\": \"Ann\"}"));
        Assertions.assertEquals(List.of(), definition.request("POST", "/api/users", Map.of(), Map.of(), "application/json", "{\"name\": \"Ann\"}"));
        final List<String> problems = definition.request("POST", "/users", Map.of(), Map.of(), "application/json", "{\"age\": \"old\"}");
        Assertions.assertTrue(problems.toString().contains("the required field 'name' is missing"), problems.toString());
        Assertions.assertTrue(problems.toString().contains("$.age: expected an integer"), problems.toString());
        Assertions.assertTrue(definition.response("POST", "/users", 200, null, "{\"id\": \"x\"}").get(0).contains("$.id: expected an integer"));
    }

    @Test
    public void aDefinitionThatCannotBeUsedSaysWhyAndChecksNothing() {
        final RestDefinition none = RestDefinition.of(List.of());
        Assertions.assertFalse(none.usable());
        Assertions.assertTrue(none.reason().startsWith("No definition file is kept with the project"), none.reason());
        Assertions.assertEquals(List.of(), none.request("GET", "/x", Map.of(), Map.of(), null, null));

        final RestDefinition wadl = RestDefinition.of(List.of(new RestDefinition.Source("a.wadl", RestDefinitionType.WADL, "<application/>")));
        Assertions.assertFalse(wadl.usable());
        Assertions.assertTrue(wadl.reason().contains("WADL or RAML"), wadl.reason());
        Assertions.assertEquals(1, wadl.files());

        final RestDefinition broken = RestDefinition.of(List.of(new RestDefinition.Source("b.yaml", RestDefinitionType.OPENAPI, "not: [a definition")));
        Assertions.assertFalse(broken.usable());
        Assertions.assertTrue(broken.reason().contains("b.yaml"), broken.reason());

        // One readable file is enough: the other one is kept and not checked
        final RestDefinition mixed = RestDefinition.of(List.of(
                new RestDefinition.Source("a.wadl", RestDefinitionType.WADL, "<application/>"),
                new RestDefinition.Source("shop.yaml", RestDefinitionType.OPENAPI, OPENAPI)));
        Assertions.assertTrue(mixed.usable());
        Assertions.assertEquals(2, mixed.files());
    }

    // --- what a newer file changes ---------------------------------------------------------------

    private static RestDefinition shop(final String openApi) {
        return RestDefinition.of(List.of(new RestDefinition.Source("shop.yaml", RestDefinitionType.OPENAPI, openApi)));
    }

    @Test
    public void theMethodsOfThePathsAreDescribed() {
        final List<String> names = shop().operations().stream().map(RestDefinition.Described::name).toList();
        Assertions.assertTrue(names.containsAll(List.of("GET /orders", "POST /orders", "GET /orders/{orderId}")), names.toString());
        final RestDefinition.Described byResource = shop().operation("get", "/orders/{id}").orElseThrow();
        Assertions.assertEquals("GET /orders/{orderId}", byResource.name());
        Assertions.assertEquals("shop.yaml", byResource.file());
        Assertions.assertTrue(byResource.parts().containsKey("parameter orderId (path)"), byResource.parts().keySet().toString());
        Assertions.assertTrue(shop().operation("DELETE", "/orders").isEmpty());
        Assertions.assertTrue(shop().operation("GET", "/nothing").isEmpty());
    }

    @Test
    public void documentationAndTheOrderOfThePropertiesAreNotAChange() {
        final String other = OPENAPI.replace("description: ok", "description: The orders that were found")
                .replace("id: {type: integer}\n        state: {type: string, enum: [OPEN, CLOSED]}\n",
                        "state: {type: string, enum: [OPEN, CLOSED], description: Where the order is}\n        id: {type: integer}\n");
        Assertions.assertNotEquals(OPENAPI, other);
        for (RestDefinition.Described before : shop().operations()) {
            final RestDefinition.Described after = shop(other).operation(before.method(), before.path()).orElseThrow();
            Assertions.assertEquals(List.of(), RestDefinition.changes(before, after), before.name());
        }
    }

    @Test
    public void aChangedSchemaIsAChangeOfThePartsThatUseIt() {
        final String other = OPENAPI.replace("created: {type: string, format: date}\n",
                "paid: {type: boolean}\n");
        Assertions.assertNotEquals(OPENAPI, other);
        final List<String> post = RestDefinition.changes(shop().operation("POST", "/orders").orElseThrow(),
                shop(other).operation("POST", "/orders").orElseThrow());
        Assertions.assertEquals(List.of("The request body changed; added: paid; removed: created.",
                "The response 201 changed; added: paid; removed: created."), post);
    }

    @Test
    public void parametersAndResponsesThatComeAndGoAreChanges() {
        final String other = OPENAPI
                .replace("- {name: state, in: query, schema: {type: string, enum: [OPEN, CLOSED]}}\n",
                        "- {name: page, in: query, schema: {type: integer}}\n")
                .replace("- {name: limit, in: query, required: true, schema: {type: integer, minimum: 1, maximum: 100}}",
                        "- {name: limit, in: query, required: true, schema: {type: integer, minimum: 1, maximum: 50}}");
        Assertions.assertNotEquals(OPENAPI, other);
        final List<String> changes = RestDefinition.changes(shop().operation("GET", "/orders").orElseThrow(),
                shop(other).operation("GET", "/orders").orElseThrow());
        Assertions.assertEquals(List.of("The parameter limit (query) changed.", "The parameter page (query) is new.",
                "The parameter state (query) was removed."), changes);
    }

}
