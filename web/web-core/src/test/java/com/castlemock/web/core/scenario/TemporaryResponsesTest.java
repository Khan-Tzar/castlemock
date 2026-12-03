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
import com.castlemock.model.core.http.HttpParameter;
import com.castlemock.web.core.scenario.TemporaryResponses.CallerKind;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

public class TemporaryResponsesTest {

    private record Response(String id, String name, boolean enabled) {
    }

    private static final List<Response> RESPONSES = List.of(
            new Response("r1", "Active company", true),
            new Response("r2", "Inactive company", false));

    private final AtomicLong now = new AtomicLong(1_000_000L);

    private TemporaryResponses responses() {
        final TemporaryResponses responses = new TemporaryResponses();
        responses.setClock(now::get);
        return responses;
    }

    @Test
    public void testOnlyTheCallsOfThatCallerUntilTheTimeIsOver() {
        final TemporaryResponses responses = responses();
        responses.create("SOAP", "p", "op", "r2", "Inactive company", CallerKind.MARK, " Aiki ", "ivan", 60);

        Assertions.assertEquals("r2", responses.find("SOAP", "op", Optional.of("aiki"), "10.0.0.1").orElseThrow().mockResponseId());
        // Another mark, no mark, another operation
        Assertions.assertTrue(responses.find("SOAP", "op", Optional.of("other"), "10.0.0.1").isEmpty());
        Assertions.assertTrue(responses.find("SOAP", "op", Optional.empty(), "aiki").isEmpty());
        Assertions.assertTrue(responses.find("SOAP", "op2", Optional.of("aiki"), "10.0.0.1").isEmpty());
        Assertions.assertEquals(1, responses.active("op").size());
        Assertions.assertEquals("ivan", responses.active(null).get(0).username());

        now.addAndGet(60 * 60_000L);
        Assertions.assertTrue(responses.find("SOAP", "op", Optional.of("aiki"), "10.0.0.1").isEmpty());
        Assertions.assertTrue(responses.active("op").isEmpty());
    }

    @Test
    public void testAddressCountsOnlyForCallsWithoutAMark() {
        final TemporaryResponses responses = responses();
        responses.create("REST", "p", "m", "r1", "Active company", CallerKind.HOST, "10.0.0.1", "ivan", null);

        Assertions.assertTrue(responses.find("REST", "m", Optional.empty(), "10.0.0.1").isPresent());
        Assertions.assertTrue(responses.find("REST", "m", Optional.empty(), "10.0.0.2").isEmpty());
        // A system with a mark on the same host is not caught by the address
        Assertions.assertTrue(responses.find("REST", "m", Optional.of("aiki"), "10.0.0.1").isEmpty());
        // The default time is one hour
        Assertions.assertEquals(now.get() + 60 * 60_000L, responses.active("m").get(0).until());
    }

    @Test
    public void testNewOneReplacesTheOldOneAndStop() {
        final TemporaryResponses responses = responses();
        responses.create("SOAP", "p", "op", "r1", "Active company", CallerKind.MARK, "aiki", "ivan", 15);
        final TemporaryResponses.Entry second =
                responses.create("SOAP", "p", "op", "r2", "Inactive company", CallerKind.MARK, "AIKI", "maria", 15);

        Assertions.assertEquals(1, responses.active("op").size());
        Assertions.assertEquals("r2", responses.find("SOAP", "op", Optional.of("aiki"), "x").orElseThrow().mockResponseId());
        Assertions.assertTrue(responses.stop(second.id()).isPresent());
        Assertions.assertTrue(responses.stop(second.id()).isEmpty());
        Assertions.assertTrue(responses.find("SOAP", "op", Optional.of("aiki"), "x").isEmpty());
    }

    @Test
    public void testWhatIsRefused() {
        final TemporaryResponses responses = responses();
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> responses.create("SOAP", "p", "op", "r1", "n", CallerKind.MARK, "aiki", "ivan", 0));
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> responses.create("SOAP", "p", "op", "r1", "n", CallerKind.MARK, "aiki", "ivan", 24 * 60 + 1));
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> responses.create("SOAP", "p", "op", "r1", "n", CallerKind.MARK, "  ", "ivan", 60));
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> responses.create("SOAP", "p", "", "r1", "n", CallerKind.MARK, "aiki", "ivan", 60));
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> responses.create("SOAP", "p", "op", "r1", "n", null, "aiki", "ivan", 60));
        Assertions.assertEquals(24 * 60 * 60_000L, responses.create("SOAP", "p", "op", "r1", "n", CallerKind.MARK, "aiki", "ivan", 24 * 60).until() - now.get());
    }

    @Test
    public void testKindIdsAndTheLimit() {
        final TemporaryResponses responses = responses();
        responses.create("REST", "p", "same", "r1", "n", CallerKind.MARK, "aiki", "ivan", 60);
        // A SOAP operation with the same id as the REST method is not touched
        Assertions.assertTrue(responses.find("SOAP", "same", Optional.of("aiki"), "h").isEmpty());
        Assertions.assertTrue(responses.find("REST", "same", Optional.of("aiki"), "h").isPresent());

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> responses.create("REST", "p", "bad\nid", "r1", "n", CallerKind.MARK, "aiki", "ivan", 60));
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> responses.create("REST", "p", "m", "r1 x", "n", CallerKind.MARK, "aiki", "ivan", 60));
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> responses.create("GRPC", "p", "m", "r1", "n", CallerKind.MARK, "aiki", "ivan", 60));

        for (int index = 1; index < TemporaryResponses.MAX_ACTIVE; index++) {
            responses.create("REST", "p", "m" + index, "r1", "n", CallerKind.MARK, "aiki", "ivan", 60);
        }
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> responses.create("REST", "p", "one-more", "r1", "n", CallerKind.MARK, "aiki", "ivan", 60));
        // Replacing an existing one is still possible at the limit
        responses.create("REST", "p", "m1", "r2", "n", CallerKind.MARK, "aiki", "maria", 60);
        // After the time is over all of them are gone, and the next call does not take the lock
        now.addAndGet(61 * 60_000L);
        Assertions.assertTrue(responses.active(null).isEmpty());
        Assertions.assertTrue(responses.find("REST", "m1", Optional.of("aiki"), "h").isEmpty());
    }

    @Test
    public void testSeenCallersTheLatestFirst() {
        final TemporaryResponses responses = responses();
        responses.seen("op", Optional.of("aiki"), "10.0.0.1");
        now.addAndGet(1000);
        responses.seen("op", Optional.empty(), "10.0.0.2");
        now.addAndGet(1000);
        responses.seen("op", Optional.of("Aiki"), "10.0.0.1");

        final List<TemporaryResponses.SeenCaller> callers = responses.callers("op");
        Assertions.assertEquals(2, callers.size());
        Assertions.assertEquals(CallerKind.MARK, callers.get(0).kind());
        Assertions.assertEquals("Aiki", callers.get(0).value());
        Assertions.assertEquals(CallerKind.HOST, callers.get(1).kind());
        Assertions.assertEquals("10.0.0.2", callers.get(1).value());
        Assertions.assertTrue(responses.callers("other").isEmpty());

        // The list of one operation does not grow without end
        for (int index = 0; index < 100; index++) {
            responses.seen("op", Optional.of("caller-" + index), "h");
        }
        Assertions.assertEquals(30, responses.callers("op").size());
    }

    @Test
    public void testMarkOfTheCaller() {
        final MockCaller caller = new MockCaller();
        final HttpServletRequest request = Mockito.mock(HttpServletRequest.class);
        Assertions.assertEquals(Optional.empty(), caller.mark(request));
        Mockito.when(request.getRemoteAddr()).thenReturn("10.0.0.9");
        Assertions.assertEquals("10.0.0.9", caller.host(request));
        Mockito.when(request.getHeader("X-Forwarded-For")).thenReturn("192.168.1.5, 10.0.0.9");
        Assertions.assertEquals("192.168.1.5", caller.host(request));
        Mockito.when(request.getParameter("mockCaller")).thenReturn("  aiki\n ");
        Assertions.assertEquals(Optional.of("aiki"), caller.mark(request));
        Mockito.when(request.getParameter("mockCaller")).thenReturn("x".repeat(300));
        Assertions.assertEquals(100, caller.mark(request).orElseThrow().length());

        // The mark is taken out, everything else stays
        final Set<HttpParameter> parameters = Set.of(parameter("mockCaller", "aiki"), parameter("id", "7"), parameter("caller", "legacy"));
        Assertions.assertEquals(Set.of(parameter("id", "7"), parameter("caller", "legacy")), caller.withoutMark(parameters));
        Assertions.assertSame(parameters, new MockCaller("other").withoutMark(parameters));
        Assertions.assertEquals("mockCaller", new MockCaller(" ").getParameter());
    }

    @Test
    public void testHeaderFirstThenTemporaryThenTheStrategy() {
        final TemporaryResponses temporary = responses();
        final ResponseChoiceCounter counter = new ResponseChoiceCounter();
        final MockChoice choice = new MockChoice(new MockScenario(), new MockCaller(), temporary, counter);
        final HttpServletRequest request = Mockito.mock(HttpServletRequest.class);
        Mockito.when(request.getParameter("mockCaller")).thenReturn("aiki");
        Mockito.when(request.getRemoteAddr()).thenReturn("10.0.0.9");

        // Nothing asked, nothing temporary: the strategy decides
        Assertions.assertEquals(Optional.empty(), choose(choice, Set.of(), request));

        temporary.create("SOAP", "p", "op", "r2", "Inactive company", CallerKind.MARK, "aiki", "ivan", 60);
        Assertions.assertEquals(Optional.of(RESPONSES.get(1)), choose(choice, Set.of(), request));
        Mockito.verify(request).setAttribute(Mockito.anyString(), Mockito.eq("the temporary response of ivan for aiki"));

        // The header of the request wins over the temporary response
        final Set<HttpHeader> header = Set.of(HttpHeader.builder().name("X-Mock-Scenario").value("Active company").build());
        Assertions.assertEquals(Optional.of(RESPONSES.get(0)), choose(choice, header, request));
        Assertions.assertThrows(MockChoice.NoSuchResponseException.class, () -> choose(choice,
                Set.of(HttpHeader.builder().name("X-Mock-Scenario").value("Nope").build()), request));

        // The response was deleted in the meantime: the strategy decides
        temporary.create("SOAP", "p", "op", "gone", "Deleted", CallerKind.MARK, "aiki", "ivan", 60);
        Assertions.assertEquals(Optional.empty(), choose(choice, Set.of(), request));

        Assertions.assertEquals(1L, counter.read(false).get("HEADER"));
        Assertions.assertEquals(1L, counter.read(false).get("TEMPORARY_ANSWER"));
        Assertions.assertEquals("aiki", choice.seen(request, "op"));
    }

    private static Optional<Response> choose(final MockChoice choice, final Set<HttpHeader> headers, final HttpServletRequest request) {
        return choice.choose("SOAP", headers, request, "op", "the operation Add", RESPONSES, Response::id, Response::name, Response::enabled);
    }

    private static HttpParameter parameter(final String name, final String value) {
        return HttpParameter.builder().name(name).value(value).build();
    }

}
