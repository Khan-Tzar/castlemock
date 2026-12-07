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

package com.castlemock.web.core.scenario;

import com.castlemock.model.core.http.HttpHeader;
import com.castlemock.model.core.rule.ResponseRule;
import com.castlemock.model.core.rule.ResponseRuleSource;
import com.castlemock.web.core.scenario.TemporaryResponses.CallerKind;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MockChoiceRuleTest {

    /** A mock response: its id, its name and whether it is switched on */
    private record Response(String id, String name, boolean enabled) {
    }

    private static final List<Response> RESPONSES = List.of(new Response("ok", "OK", true), new Response("blocked", "Blocked customer", false));
    private static final String BODY = "<Envelope><Body><getCustomer><ksvnumber>4711</ksvnumber></getCustomer></Body></Envelope>";
    private static final ResponseRule RULE = ResponseRule.builder().id("rule1").source(ResponseRuleSource.XPATH)
            .path("/*[local-name()='Envelope']/*[local-name()='Body']/*[local-name()='getCustomer']/*[local-name()='ksvnumber']")
            .label("Envelope/Body/getCustomer/ksvnumber").value("4711").mockResponseId("blocked").createdBy("tina").build();

    private final TemporaryResponses temporaryResponses = new TemporaryResponses();
    private final ResponseChoiceCounter counter = new ResponseChoiceCounter();
    private final MockChoice choice = new MockChoice(new MockScenario(), new MockCaller(), temporaryResponses, counter);

    private static HttpServletRequest request(final String mark) {
        final HttpServletRequest request = Mockito.mock(HttpServletRequest.class);
        final Map<String, Object> attributes = new HashMap<>();
        Mockito.when(request.getParameter(MockCaller.DEFAULT_PARAMETER)).thenReturn(mark);
        Mockito.when(request.getRemoteAddr()).thenReturn("10.0.0.1");
        Mockito.doAnswer(call -> attributes.put(call.getArgument(0), call.getArgument(1))).when(request).setAttribute(Mockito.anyString(), Mockito.any());
        Mockito.when(request.getAttribute(Mockito.anyString())).thenAnswer(call -> attributes.get(call.<String>getArgument(0)));
        return request;
    }

    private Optional<Response> choose(final HttpServletRequest request, final List<HttpHeader> headers, final List<ResponseRule> rules, final String body) {
        return choice.choose("SOAP", headers, request, "op", "the operation getCustomer", RESPONSES,
                Response::id, Response::name, Response::enabled, rules, body, List.of());
    }

    @Test
    @DisplayName("A request that matches a rule gets its response, also a switched off one; the event says which rule")
    void testRule() {
        final HttpServletRequest request = request(null);
        assertEquals("blocked", choose(request, List.of(), List.of(RULE), BODY).orElseThrow().id());
        assertEquals("the rule Envelope/Body/getCustomer/ksvnumber = 4711 of tina", choice.chosenBy(request));
        assertEquals(1L, counter.read(false).get("RULE"));
    }

    @Test
    @DisplayName("Every other request is left to the strategy, and a rule whose response was deleted does nothing")
    void testNoRule() {
        final HttpServletRequest request = request(null);
        assertTrue(choose(request, List.of(), List.of(RULE), BODY.replace("4711", "1")).isEmpty());
        assertTrue(choose(request, List.of(), List.of(), BODY).isEmpty());
        assertTrue(choose(request, List.of(), List.of(RULE.toBuilder().mockResponseId("deleted").build()), BODY).isEmpty());
        assertNull(choice.chosenBy(request));
    }

    @Test
    @DisplayName("The header of the request and a temporary response of the caller come before a rule")
    void testOrder() {
        final HttpServletRequest named = request(null);
        assertEquals("ok", choose(named, List.of(HttpHeader.builder().name(MockScenario.DEFAULT_HEADER).value("OK").build()), List.of(RULE), BODY)
                .orElseThrow().id());

        temporaryResponses.create("SOAP", "p", "op", "ok", "OK", CallerKind.MARK, "aiki", "ivan", 60);
        assertEquals("ok", choose(request("aiki"), List.of(), List.of(RULE), BODY).orElseThrow().id());
        assertEquals("blocked", choose(request("other"), List.of(), List.of(RULE), BODY).orElseThrow().id());
    }
}
