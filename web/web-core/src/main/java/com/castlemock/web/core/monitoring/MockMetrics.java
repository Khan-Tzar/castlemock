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

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * The numbers of Castle Mock for the monitoring: the calls of the mocks and the sign-ins.
 * <p>
 * The labels are kept few and free of data: the kind (REST or SOAP), the id of the project and
 * the result. No name, no path and no value of a request becomes a label, and the id of a project
 * is used only after the project was found, so that a caller cannot create series with made-up ids.
 */
@Component
public class MockMetrics {

    public static final String CALLS = "castlemock.mock.calls";
    public static final String LOGINS = "castlemock.logins";
    /** The project of a call that did not reach a known project */
    public static final String UNKNOWN_PROJECT = "unknown";
    /** The mock has no response for the request */
    public static final String NO_RESPONSE = "no_response";
    /** The call ended with an error or a fault that the mock did not plan */
    public static final String FAULT = "fault";

    private final MeterRegistry registry;

    public MockMetrics(final ObjectProvider<MeterRegistry> registry) {
        this.registry = registry.getIfAvailable();
    }

    /**
     * @param kind      REST or SOAP
     * @param projectId The id of the project, or {@link #UNKNOWN_PROJECT}
     * @param result    How the call was answered: the status of the method or operation
     *                  (mocked, forwarded, ...), {@link #NO_RESPONSE} or {@link #FAULT}
     * @param nanos     The time it took
     */
    public void recordCall(final String kind, final String projectId, final String result, final long nanos) {
        if (registry == null) {
            return;
        }
        Timer.builder(CALLS)
                .description("Calls of the mocks and the time it took to answer them")
                .tag("kind", kind)
                .tag("project", projectId)
                .tag("result", result.toLowerCase(Locale.ROOT))
                .register(registry)
                .record(nanos, TimeUnit.NANOSECONDS);
    }

    /**
     * @param kind    local or ldap
     * @param success Whether the user was let in
     */
    public void recordLogin(final String kind, final boolean success) {
        if (registry == null) {
            return;
        }
        Counter.builder(LOGINS)
                .description("Sign-ins on the login page and the REST API login")
                .tag("kind", kind)
                .tag("result", success ? "ok" : "refused")
                .register(registry)
                .increment();
    }

}
