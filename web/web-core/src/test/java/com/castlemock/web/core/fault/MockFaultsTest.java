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


package com.castlemock.web.core.fault;

import com.castlemock.model.core.http.HttpHeader;
import com.castlemock.web.core.fault.MockFaults.Fault;
import com.castlemock.web.core.fault.MockFaults.Finish;
import com.castlemock.web.core.fault.MockFaults.Type;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

public class MockFaultsTest {

    @TempDir
    Path directory;

    private final AtomicLong now = new AtomicLong(1_800_000_000_000L);
    private final List<Long> slept = new ArrayList<>();

    private MockFaults faults(final MockFaults faults) {
        faults.setClock(now::get);
        faults.setSleeper(slept::add);
        return faults;
    }

    @Test
    public void testNoFaultNothingHappens() {
        final MockFaults faults = faults(new MockFaults());
        final HttpServletRequest request = Mockito.mock(HttpServletRequest.class);
        Assertions.assertEquals(Finish.NORMAL, faults.before("REST", "m1", Set.of(), request));
        Assertions.assertEquals(Optional.empty(), faults.errorShare("REST", "m1", request));
        Assertions.assertTrue(slept.isEmpty());
        Mockito.verify(request, Mockito.never()).setAttribute(Mockito.anyString(), Mockito.any());
    }

    @Test
    public void testFaultOnAnOperationUntilItsTimeIsOver() {
        final MockFaults faults = faults(new MockFaults());
        final Fault set = faults.set(fault("SOAP", "op1", Type.DELAY, 500, null, null, null, null), "ivan", 15);
        Assertions.assertEquals(now.get() + 15 * 60_000L, set.until());
        Assertions.assertEquals(500, set.millisMax());

        Assertions.assertEquals(Finish.NORMAL, faults.before("SOAP", "op1", Set.of(), request()));
        Assertions.assertEquals(List.of(500L), slept);
        // Another operation, and the method with the same id in REST
        Assertions.assertEquals(Finish.NORMAL, faults.before("SOAP", "op2", Set.of(), request()));
        Assertions.assertEquals(Finish.NORMAL, faults.before("REST", "op1", Set.of(), request()));
        Assertions.assertEquals(1, slept.size());

        now.addAndGet(15 * 60_000L);
        Assertions.assertTrue(faults.active("SOAP", "op1").isEmpty());
        Assertions.assertEquals(Finish.NORMAL, faults.before("SOAP", "op1", Set.of(), request()));
        Assertions.assertEquals(1, slept.size());
        Assertions.assertTrue(faults.all().isEmpty());
    }

    @Test
    public void testEachKindOfFault() {
        final MockFaults faults = faults(new MockFaults());
        faults.set(fault("REST", "m", Type.DELAY, 200, 800, null, null, null), "ivan", null);
        for (int index = 0; index < 20; index++) {
            faults.before("REST", "m", Set.of(), request());
        }
        Assertions.assertTrue(slept.stream().allMatch(millis -> millis >= 200 && millis <= 800));
        slept.clear();

        faults.set(fault("REST", "m", Type.NO_ANSWER, null, null, 30, null, null), "ivan", null);
        final HttpServletRequest request = request();
        Assertions.assertEquals(Finish.DROP, faults.before("REST", "m", Set.of(), request));
        Assertions.assertEquals(List.of(30_000L), slept);
        final ArgumentCaptor<Object> played = ArgumentCaptor.forClass(Object.class);
        Mockito.verify(request).setAttribute(Mockito.anyString(), played.capture());
        Assertions.assertEquals("no answer for 30 s, then the connection was closed (set by ivan)", played.getValue());

        faults.set(fault("REST", "m", Type.DROP, null, null, null, null, null), "ivan", null);
        Assertions.assertEquals(Finish.DROP, faults.before("REST", "m", Set.of(), request()));
        faults.set(fault("REST", "m", Type.EMPTY, null, null, null, null, null), "ivan", null);
        Assertions.assertEquals(Finish.EMPTY, faults.before("REST", "m", Set.of(), request()));
        faults.set(fault("REST", "m", Type.CUT, null, null, null, null, null), "ivan", null);
        Assertions.assertEquals(Finish.CUT, faults.before("REST", "m", Set.of(), request()));
        Assertions.assertTrue(faults.stop("REST", "m").isPresent());
        Assertions.assertTrue(faults.stop("REST", "m").isEmpty());
        Assertions.assertEquals(Finish.NORMAL, faults.before("REST", "m", Set.of(), request()));
    }

    @Test
    public void testShareOfErrors() {
        final MockFaults faults = faults(new MockFaults());
        faults.set(fault("REST", "m", Type.ERROR_SHARE, null, null, null, 30, "r500"), "ivan", null);
        int errors = 0;
        for (int index = 0; index < 2000; index++) {
            // The share does not touch the call before its response is chosen
            Assertions.assertEquals(Finish.NORMAL, faults.before("REST", "m", Set.of(), request()));
            if (faults.errorShare("REST", "m", request()).equals(Optional.of("r500"))) {
                errors++;
            }
        }
        Assertions.assertTrue(errors > 480 && errors < 720, "30 % of 2000 calls, got " + errors);

        faults.set(fault("REST", "m", Type.ERROR_SHARE, null, null, null, 100, "r500"), "ivan", null);
        Assertions.assertEquals(Optional.of("r500"), faults.errorShare("REST", "m", request()));
    }

    @Test
    public void testHeaderOfOneRequest() {
        final MockFaults faults = faults(new MockFaults());
        Assertions.assertEquals("X-Mock-Fault", faults.getHeader());
        Assertions.assertEquals(Finish.NORMAL, faults.before("REST", "m", header("delay=700"), request()));
        Assertions.assertEquals(List.of(700L), slept);
        Assertions.assertEquals(Finish.DROP, faults.before("REST", "m", header(" No-Answer = 5 "), request()));
        Assertions.assertEquals(List.of(700L, 5000L), slept);
        Assertions.assertEquals(Finish.DROP, faults.before("REST", "m", header("drop"), request()));
        Assertions.assertEquals(Finish.EMPTY, faults.before("REST", "m", header("EMPTY"), request()));
        Assertions.assertEquals(Finish.CUT, faults.before("REST", "m", header("cut"), request()));
        slept.clear();
        faults.before("REST", "m", header("delay=100-300"), request());
        Assertions.assertTrue(slept.get(0) >= 100 && slept.get(0) <= 300);
        // The header of the request wins over the fault of the method
        faults.set(fault("REST", "m", Type.DROP, null, null, null, null, null), "ivan", null);
        Assertions.assertEquals(Finish.EMPTY, faults.before("REST", "m", header("empty"), request()));
        // Nothing is kept from a header
        Assertions.assertEquals(Type.DROP, faults.active("REST", "m").orElseThrow().type());

        for (final String wrong : new String[]{"slow", "delay", "delay=abc", "delay=-5", "delay=900-100", "delay=999999", "no-answer=0", "no-answer=301", "500"}) {
            final MockFaults.UnknownFaultException exception = Assertions.assertThrows(MockFaults.UnknownFaultException.class,
                    () -> faults.before("REST", "m", header(wrong), request()), wrong);
            Assertions.assertTrue(exception.getMessage().contains("X-Mock-Fault"));
        }
    }

    @Test
    public void testNotMoreThanTwentyCallsWait() throws Exception {
        final MockFaults faults = new MockFaults();
        final java.util.concurrent.CountDownLatch release = new java.util.concurrent.CountDownLatch(1);
        final java.util.concurrent.atomic.AtomicInteger held = new java.util.concurrent.atomic.AtomicInteger();
        faults.setSleeper(millis -> {
            held.incrementAndGet();
            release.await();
        });
        final List<Thread> threads = new ArrayList<>();
        for (int index = 0; index < MockFaults.MAX_WAITING + 10; index++) {
            final Thread thread = new Thread(() -> faults.before("REST", "m", header("delay=1000"), request()));
            thread.start();
            threads.add(thread);
        }
        // The calls over the limit come back at once, the others wait
        long finished = 0;
        for (int tries = 0; tries < 200 && (finished < 10 || held.get() < MockFaults.MAX_WAITING); tries++) {
            Thread.sleep(25);
            finished = threads.stream().filter(thread -> !thread.isAlive()).count();
        }
        Assertions.assertEquals(MockFaults.MAX_WAITING, held.get());
        Assertions.assertEquals(10, finished);
        release.countDown();
        for (final Thread thread : threads) {
            thread.join(5000);
        }
    }

    @Test
    public void testWhatIsRefused() {
        final MockFaults faults = faults(new MockFaults());
        Assertions.assertThrows(IllegalArgumentException.class, () -> faults.set(fault("GRPC", "m", Type.DROP, null, null, null, null, null), "ivan", null));
        Assertions.assertThrows(IllegalArgumentException.class, () -> faults.set(fault("REST", "bad id", Type.DROP, null, null, null, null, null), "ivan", null));
        Assertions.assertThrows(IllegalArgumentException.class, () -> faults.set(fault("REST", "m", null, null, null, null, null, null), "ivan", null));
        Assertions.assertThrows(IllegalArgumentException.class, () -> faults.set(fault("REST", "m", Type.DELAY, null, null, null, null, null), "ivan", null));
        Assertions.assertThrows(IllegalArgumentException.class, () -> faults.set(fault("REST", "m", Type.DELAY, 500, 100, null, null, null), "ivan", null));
        Assertions.assertThrows(IllegalArgumentException.class, () -> faults.set(fault("REST", "m", Type.DELAY, 0, 300_001, null, null, null), "ivan", null));
        Assertions.assertThrows(IllegalArgumentException.class, () -> faults.set(fault("REST", "m", Type.NO_ANSWER, null, null, 301, null, null), "ivan", null));
        Assertions.assertThrows(IllegalArgumentException.class, () -> faults.set(fault("REST", "m", Type.ERROR_SHARE, null, null, null, 0, "r"), "ivan", null));
        Assertions.assertThrows(IllegalArgumentException.class, () -> faults.set(fault("REST", "m", Type.ERROR_SHARE, null, null, null, 50, null), "ivan", null));
        Assertions.assertThrows(IllegalArgumentException.class, () -> faults.set(fault("REST", "m", Type.DROP, null, null, null, null, null), "ivan", 0));
        Assertions.assertThrows(IllegalArgumentException.class, () -> faults.set(fault("REST", "m", Type.DROP, null, null, null, null, null), "ivan", 7 * 24 * 60 + 1));
        Assertions.assertTrue(faults.all().isEmpty());
    }

    @Test
    public void testFaultWithNoEndIsStillOnAfterARestart() {
        final MockFaults first = faults(new MockFaults(directory.toString(), ""));
        first.set(fault("SOAP", "op1", Type.NO_ANSWER, null, null, null, null, null), "ivan", null);
        first.set(fault("REST", "m1", Type.DELAY, 100, null, null, null, null), "maria", 60);

        final MockFaults second = faults(new MockFaults(directory.toString(), " X-Test-Fault "));
        Assertions.assertEquals("X-Test-Fault", second.getHeader());
        Assertions.assertEquals(2, second.all().size());
        final Fault fault = second.active("SOAP", "op1").orElseThrow();
        Assertions.assertEquals("ivan", fault.username());
        Assertions.assertEquals(MockFaults.MAX_SECONDS, fault.seconds());
        Assertions.assertNull(fault.until());
        // The ones with an end come first
        Assertions.assertEquals("m1", second.all().get(0).targetId());
        second.stop("SOAP", "op1");
        Assertions.assertEquals(1, faults(new MockFaults(directory.toString(), "")).all().size());
    }

    private static Fault fault(final String kind, final String targetId, final Type type, final Integer min, final Integer max,
                               final Integer seconds, final Integer percent, final String mockResponseId) {
        return new Fault(kind, "p", targetId, type, min, max, seconds, percent, mockResponseId, "Server error", null, 0, null);
    }

    private static Set<HttpHeader> header(final String value) {
        return Set.of(HttpHeader.builder().name("x-mock-fault").value(value).build());
    }

    private static HttpServletRequest request() {
        return Mockito.mock(HttpServletRequest.class);
    }

}
