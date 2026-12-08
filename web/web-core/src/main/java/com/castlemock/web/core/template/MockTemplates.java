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

package com.castlemock.web.core.template;

import com.castlemock.model.core.http.HttpHeader;
import com.castlemock.model.core.http.HttpParameter;
import com.castlemock.model.core.template.ResponseTemplate;
import com.castlemock.model.core.template.TemplateException;
import com.castlemock.model.core.template.TemplateRequest;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;

/**
 * The advanced template of a mock response at a call of the mock: what the template sees of
 * the request, and the answer or the reason why there is none.
 */
public final class MockTemplates {

    /** A request that the template of its mock response cannot answer, with the reason for the caller */
    public static final class TemplateFailure extends RuntimeException {

        private static final long serialVersionUID = 1L;

        public TemplateFailure(final String message) {
            super(message);
        }
    }

    private MockTemplates() {
    }

    /** What a template sees of a request; of a parameter or header that is sent more than once, the first value */
    public static TemplateRequest request(final String body, final Collection<HttpParameter> queryParameters,
                                          final Map<String, Set<String>> pathParameters,
                                          final Collection<HttpHeader> headers, final String url) {
        final Map<String, String> query = new LinkedHashMap<>();
        if (queryParameters != null) {
            queryParameters.forEach(parameter -> query.putIfAbsent(parameter.getName(), parameter.getValue()));
        }
        final Map<String, String> path = new LinkedHashMap<>();
        if (pathParameters != null) {
            pathParameters.forEach((name, values) -> values.stream().findFirst().ifPresent(value -> path.put(name, value)));
        }
        final Map<String, String> given = new LinkedHashMap<>();
        if (headers != null) {
            headers.forEach(header -> {
                if (header.getName() != null && header.getValue() != null) {
                    given.putIfAbsent(header.getName(), header.getValue());
                }
            });
        }
        query.values().removeIf(java.util.Objects::isNull);
        return new TemplateRequest(body, query, path, given, url);
    }

    /**
     * The answer of an advanced template.
     *
     * @param responseName the name of the mock response, for the reason
     * @param outside      what is done with the text outside the tags: the expressions of the form ${...}, or nothing
     * @throws TemplateFailure when the template cannot be read or cannot answer this request
     */
    public static String answer(final String responseName, final String body, final TemplateRequest request,
                                final UnaryOperator<String> outside) {
        try {
            return ResponseTemplate.read(body).answer(request, outside);
        } catch (TemplateException exception) {
            throw new TemplateFailure("The advanced template of the mock response " + responseName
                    + " cannot answer this request: " + exception.getMessage());
        }
    }
}
