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


package com.castlemock.web.core.monitoring;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.ObjectProvider;

import java.util.concurrent.TimeUnit;

public class MockMetricsTest {

    @Test
    public void testCallsAreCountedByKindProjectAndResult() {
        final SimpleMeterRegistry registry = new SimpleMeterRegistry();
        final MockMetrics metrics = new MockMetrics(provider(registry));

        metrics.recordCall("REST", "p1", "MOCKED", TimeUnit.MILLISECONDS.toNanos(20));
        metrics.recordCall("REST", "p1", "MOCKED", TimeUnit.MILLISECONDS.toNanos(40));
        metrics.recordCall("SOAP", "p2", MockMetrics.NO_RESPONSE, 1000);
        metrics.recordCall("REST", MockMetrics.UNKNOWN_PROJECT, MockMetrics.FAULT, 1000);

        Assertions.assertEquals(2, registry.get(MockMetrics.CALLS)
                .tags("kind", "REST", "project", "p1", "result", "mocked").timer().count());
        Assertions.assertEquals(60.0, registry.get(MockMetrics.CALLS)
                .tags("kind", "REST", "project", "p1", "result", "mocked").timer().totalTime(TimeUnit.MILLISECONDS), 0.01);
        Assertions.assertEquals(1, registry.get(MockMetrics.CALLS)
                .tags("kind", "SOAP", "project", "p2", "result", "no_response").timer().count());
        Assertions.assertEquals(3, registry.find(MockMetrics.CALLS).timers().size());
    }

    @Test
    public void testLogins() {
        final SimpleMeterRegistry registry = new SimpleMeterRegistry();
        final MockMetrics metrics = new MockMetrics(provider(registry));

        metrics.recordLogin("ldap", true);
        metrics.recordLogin("ldap", false);
        metrics.recordLogin("ldap", false);
        metrics.recordLogin("local", true);

        Assertions.assertEquals(2.0, registry.get(MockMetrics.LOGINS).tags("kind", "ldap", "result", "refused").counter().count());
        Assertions.assertEquals(1.0, registry.get(MockMetrics.LOGINS).tags("kind", "ldap", "result", "ok").counter().count());
        Assertions.assertEquals(1.0, registry.get(MockMetrics.LOGINS).tags("kind", "local", "result", "ok").counter().count());
    }

    @Test
    public void testWithoutARegistryNothingHappens() {
        final MockMetrics metrics = new MockMetrics(provider(null));
        metrics.recordCall("REST", "p1", "MOCKED", 1000);
        metrics.recordLogin("local", true);
    }

    @SuppressWarnings("unchecked")
    private static ObjectProvider<MeterRegistry> provider(final MeterRegistry registry) {
        final ObjectProvider<MeterRegistry> provider = Mockito.mock(ObjectProvider.class);
        Mockito.when(provider.getIfAvailable()).thenReturn(registry);
        return provider;
    }

}
