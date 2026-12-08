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

package com.castlemock.web.core.controller.rest;

import com.castlemock.model.core.http.HttpParameter;
import com.castlemock.model.core.template.ResponseTemplate;
import com.castlemock.model.core.template.TemplateException;
import com.castlemock.model.core.template.TemplateRequest;
import com.castlemock.model.core.utility.parser.ExternalInputBuilder;
import com.castlemock.model.core.utility.parser.TextParser;
import com.castlemock.model.core.utility.parser.expression.argument.ExpressionArgument;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;

@Controller
@RequestMapping("/api/rest/core/template")
@Tag(name = "Core - Advanced templates", description = "Tries the advanced template of a mock response with a request, without a call of the mock")
public class TemplateRestController {

    private static final int MAX_TEXT = 2 * 1024 * 1024;

    /**
     * A template and the request to try it with.
     *
     * @param template         the body of the mock response
     * @param usingExpressions whether the text outside the tags goes through the expressions of the form ${...}
     * @param body             the body of the request
     */
    public record TryRequest(String template, Boolean usingExpressions, String body, Map<String, String> queryParameters,
                             Map<String, String> pathParameters, Map<String, String> headers, String url) {
    }

    public record TryResponse(String answer) {
    }

    @Operation(summary = "Try an advanced template", description = "Gives the answer of an advanced template for a request that is written out: its body, query parameters, path parameters, headers and address. Nothing is saved and no mock is called. A template that cannot be read, or that cannot answer the request, is answered 400 with the line and the reason. Required authorization: Reader, Modifier or Admin.")
    @RequestMapping(method = RequestMethod.POST, value = "/try")
    @PreAuthorize("hasAuthority('READER') or hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<TryResponse> tryTemplate(@RequestBody final TryRequest request) {
        final String template = request.template() == null ? "" : request.template();
        if (template.length() > MAX_TEXT || (request.body() != null && request.body().length() > MAX_TEXT)) {
            throw new TemplateException("The template and the request are tried up to " + MAX_TEXT + " characters each");
        }
        final TemplateRequest templateRequest = new TemplateRequest(request.body(), request.queryParameters(),
                request.pathParameters(), request.headers(), request.url());
        UnaryOperator<String> outside = null;
        if (Boolean.TRUE.equals(request.usingExpressions())) {
            final Set<HttpParameter> query = new HashSet<>();
            templateRequest.queryParameters().forEach((name, value) -> query.add(HttpParameter.builder().name(name).value(value).build()));
            final Map<String, Set<String>> path = new HashMap<>();
            templateRequest.pathParameters().forEach((name, value) -> path.put(name, Set.of(value)));
            final ExternalInputBuilder builder = new ExternalInputBuilder().pathParameters(path).queryStringParameters(query);
            if (request.url() != null) {
                builder.requestUrl(request.url());
            }
            if (request.body() != null) {
                builder.requestBody(request.body());
            }
            final Map<String, ExpressionArgument<?>> input = builder.build();
            outside = text -> new TextParser().parse(text, input).orElse("");
        }
        return ResponseEntity.ok(new TryResponse(ResponseTemplate.read(template).answer(templateRequest, outside)));
    }

    @ExceptionHandler(TemplateException.class)
    public ResponseEntity<Map<String, String>> refused(final TemplateException exception) {
        return ResponseEntity.badRequest().body(Map.of("message", exception.getMessage()));
    }
}
