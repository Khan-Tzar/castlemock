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
import com.castlemock.model.core.template.TemplateRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MockTemplatesTest {

    private static final TemplateRequest REQUEST = MockTemplates.request("<a><b>7</b></a>",
            List.of(HttpParameter.builder().name("country").value("AT").build()),
            Map.of("id", Set.of("17")),
            List.of(HttpHeader.builder().name("X-Tenant").value("blue").build()), "http://mock/a");

    @Test
    @DisplayName("The template sees the body, the query and path parameters, the headers and the address of the request")
    void testAnswer() {
        assertEquals("7 AT 17 blue http://mock/a [x]", MockTemplates.answer("R",
                "{{xpath('/a/b')}} {{query('country')}} {{pathParameter('id')}} {{header('x-tenant')}} {{url()}} x",
                REQUEST, text -> text.replace("x", "[x]")));
        assertEquals("plain", MockTemplates.answer("R", "plain", MockTemplates.request(null, null, null, null, null), null));
    }

    @Test
    @DisplayName("A request that the template cannot answer names the mock response, the line and the reason")
    void testFailure() {
        assertEquals("The advanced template of the mock response R cannot answer this request: line 2: 'x' is not a number",
                assertThrows(MockTemplates.TemplateFailure.class, () -> MockTemplates.answer("R", "a\n{{'x' * 2}}", REQUEST, null)).getMessage());
        assertEquals("The advanced template of the mock response R cannot answer this request: line 1: the if of this line has no {{end}}",
                assertThrows(MockTemplates.TemplateFailure.class, () -> MockTemplates.answer("R", "{{if true}}", REQUEST, null)).getMessage());
    }
}
