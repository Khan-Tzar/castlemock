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

import java.util.Map;

/**
 * What a template sees of the request it answers.
 *
 * @param body           the body as it was received
 * @param queryParameters the query parameters by name
 * @param pathParameters the path parameters of a REST resource by name
 * @param headers        the headers by name; the name is looked up without regard to case
 * @param url            the address that was called
 */
public record TemplateRequest(String body, Map<String, String> queryParameters, Map<String, String> pathParameters,
                              Map<String, String> headers, String url) {

    public TemplateRequest {
        queryParameters = queryParameters == null ? Map.of() : Map.copyOf(queryParameters);
        pathParameters = pathParameters == null ? Map.of() : Map.copyOf(pathParameters);
        headers = headers == null ? Map.of() : Map.copyOf(headers);
    }

    public String header(final String name) {
        return headers.entrySet().stream().filter(entry -> entry.getKey().equalsIgnoreCase(name))
                .map(Map.Entry::getValue).findFirst().orElse(null);
    }
}
