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


package com.castlemock.web.core.usage;

import com.castlemock.web.core.usage.MockUsage.Level;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicLong;

public class MockUsageTest {

    private static final long DAY = 86_400_000L;

    @TempDir
    Path directory;

    private final AtomicLong now = new AtomicLong(1_800_000_000_000L);

    @Test
    public void testEveryLevelIsCounted() {
        final MockUsage usage = usage(new MockUsage());
        final HttpServletRequest request = request("resp1");

        usage.record("REST", "p1", "app1", "res1", "m1", request);
        usage.record("REST", "p1", "app1", "res1", "m1", request("resp2"));
        usage.record("SOAP", "p1", "port1", null, "op1", request(null));

        Assertions.assertEquals(2, usage.numbers("REST", Level.PROJECT, "p1", 30).total());
        Assertions.assertEquals(2, usage.numbers("REST", Level.GROUP, "app1", 30).total());
        Assertions.assertEquals(2, usage.numbers("REST", Level.RESOURCE, "res1", 30).total());
        Assertions.assertEquals(2, usage.numbers("REST", Level.TARGET, "m1", 30).lastDays());
        Assertions.assertEquals(1, usage.numbers("REST", Level.RESPONSE, "resp1", 30).total());
        Assertions.assertEquals(now.get(), usage.numbers("REST", Level.RESPONSE, "resp2", 30).lastCall());
        // The same id in SOAP is another project
        Assertions.assertEquals(1, usage.numbers("SOAP", Level.PROJECT, "p1", 30).total());
        Assertions.assertEquals(0, usage.numbers("SOAP", Level.RESPONSE, "resp1", 30).total());
        // Never called
        Assertions.assertEquals(new MockUsage.Numbers(0, 0, null), usage.numbers("REST", Level.PROJECT, "p2", 30));
        Assertions.assertEquals(2, usage.all("REST", Level.RESPONSE, 30).size());
    }

    @Test
    public void testTheLastDaysAndTheLastCall() {
        final MockUsage usage = usage(new MockUsage());
        usage.record("REST", "p1", "a", "r", "m", request(null));
        now.addAndGet(10 * DAY);
        usage.record("REST", "p1", "a", "r", "m", request(null));
        usage.record("REST", "p1", "a", "r", "m", request(null));

        Assertions.assertEquals(3, usage.numbers("REST", Level.PROJECT, "p1", 30).lastDays());
        Assertions.assertEquals(2, usage.numbers("REST", Level.PROJECT, "p1", 5).lastDays());
        Assertions.assertEquals(2, usage.numbers("REST", Level.PROJECT, "p1", 1).lastDays());

        now.addAndGet(25 * DAY);
        final MockUsage.Numbers later = usage.numbers("REST", Level.PROJECT, "p1", 30);
        Assertions.assertEquals(2, later.lastDays());
        Assertions.assertEquals(3, later.total());
        Assertions.assertEquals(now.get() - 25 * DAY, later.lastCall());
    }

    @Test
    public void testKeptInTheDataFolder() throws Exception {
        final MockUsage first = usage(new MockUsage(directory.toString()));
        final long since = first.getSince();
        first.record("SOAP", "p1", "port1", null, "op1", request("resp1"));
        first.stop();
        Assertions.assertTrue(Files.isRegularFile(directory.resolve("usage/usage.json")));

        now.addAndGet(DAY);
        final MockUsage second = usage(new MockUsage(directory.toString()));
        Assertions.assertEquals(since, second.getSince());
        Assertions.assertEquals(1, second.numbers("SOAP", Level.RESPONSE, "resp1", 30).total());
        second.record("SOAP", "p1", "port1", null, "op1", request("resp1"));
        Assertions.assertEquals(2, second.numbers("SOAP", Level.PROJECT, "p1", 30).lastDays());
        second.stop();
    }

    @Test
    public void testBrokenFileStartsTheCountingAgain() throws Exception {
        Files.createDirectories(directory.resolve("usage"));
        Files.writeString(directory.resolve("usage/usage.json"), "{ not json");

        final MockUsage usage = new MockUsage(directory.toString());
        Assertions.assertEquals(0, usage.numbers("REST", Level.PROJECT, "p1", 30).total());
        Assertions.assertTrue(Files.isRegularFile(directory.resolve("usage/usage.json.broken")));
        usage.stop();
        Assertions.assertTrue(Files.readString(directory.resolve("usage/usage.json")).contains("since"));
    }

    private MockUsage usage(final MockUsage usage) {
        usage.setClock(now::get);
        return usage;
    }

    private static HttpServletRequest request(final String mockResponseId) {
        final HttpServletRequest request = Mockito.mock(HttpServletRequest.class);
        Mockito.when(request.getAttribute(MockUsage.class.getName() + ".mockResponseId")).thenReturn(mockResponseId);
        return request;
    }

}
