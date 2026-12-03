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
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;

public class MockScenarioTest {

    private record Response(String name, boolean enabled) {
    }

    private static final List<Response> RESPONSES = List.of(
            new Response("Active company", true),
            new Response("Inactive company", false),
            new Response("Twice", false),
            new Response("Twice", true),
            new Response("Неактивна фирма", true),
            new Response("A+B 100%", true));

    @Test
    public void testHeaderOfTheRequest() {
        final MockScenario scenario = new MockScenario();
        Assertions.assertEquals("X-Mock-Scenario", scenario.getHeader());
        Assertions.assertEquals(Optional.of("Inactive company"), scenario.requested(Set.of(
                header("Accept", "text/xml"), header("x-mock-scenario", "  Inactive company "))));
        Assertions.assertEquals(Optional.empty(), scenario.requested(Set.of(header("Accept", "text/xml"))));
        Assertions.assertEquals(Optional.empty(), scenario.requested(Set.of(header("X-Mock-Scenario", "  "))));
        Assertions.assertEquals(Optional.empty(), scenario.requested(null));
    }

    @Test
    public void testNameOfTheHeaderIsASetting() {
        final MockScenario scenario = new MockScenario(" X-Test-Case ");
        Assertions.assertEquals("X-Test-Case", scenario.getHeader());
        Assertions.assertEquals(Optional.of("a"), scenario.requested(Set.of(header("X-Test-Case", "a"))));
        Assertions.assertEquals(Optional.empty(), scenario.requested(Set.of(header("X-Mock-Scenario", "a"))));
        Assertions.assertEquals("X-Mock-Scenario", new MockScenario(" ").getHeader());
    }

    @Test
    public void testNamedResponseIsFoundEnabledOrNot() {
        Assertions.assertEquals(Optional.of(RESPONSES.get(1)), find("Inactive company"));
        Assertions.assertEquals(Optional.of(RESPONSES.get(1)), find("inactive COMPANY"));
        Assertions.assertEquals(Optional.empty(), find("Unknown"));
        Assertions.assertEquals(Optional.empty(), find("Inactive"));
        // Of two with the same name the enabled one
        Assertions.assertEquals(Optional.of(RESPONSES.get(3)), find("Twice"));
    }

    @Test
    public void testNameWithOtherLettersIsSentEncoded() {
        Assertions.assertEquals(Optional.of(RESPONSES.get(4)),
                find("%D0%9D%D0%B5%D0%B0%D0%BA%D1%82%D0%B8%D0%B2%D0%BD%D0%B0%20%D1%84%D0%B8%D1%80%D0%BC%D0%B0"));
        Assertions.assertEquals(Optional.of(RESPONSES.get(4)), find("Неактивна фирма"));
        // A name with a plus and a percent sign, as it is and encoded
        Assertions.assertEquals(Optional.of(RESPONSES.get(5)), find("A+B 100%"));
        Assertions.assertEquals(Optional.of(RESPONSES.get(5)), find("A%2BB%20100%25"));
    }

    private static Optional<Response> find(final String asked) {
        return MockScenario.find(RESPONSES, Response::name, Response::enabled, asked);
    }

    private static HttpHeader header(final String name, final String value) {
        return HttpHeader.builder().name(name).value(value).build();
    }

}
