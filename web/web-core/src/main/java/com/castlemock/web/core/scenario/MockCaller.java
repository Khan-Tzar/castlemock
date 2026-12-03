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

import com.castlemock.model.core.http.HttpParameter;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Who calls a mock. A calling system puts its own name into the address of the mock, once, in
 * its configuration:
 * <pre>http://castlemock/castlemock/mock/soap/project/abc/Port?mockCaller=test-env-3</pre>
 * The mark is optional. It is taken out of the request before a response is chosen, so query
 * matching and forwarding see the request without it, and a call without the mark is answered
 * exactly as before. Several systems on one host cannot be told apart by their address; the
 * address is only the fallback for a call that has no mark.
 */
@Component
public class MockCaller {

    public static final String DEFAULT_PARAMETER = "mockCaller";
    private static final int MAX_LENGTH = 100;

    private final String parameter;

    public MockCaller() {
        this(DEFAULT_PARAMETER);
    }

    @Autowired
    public MockCaller(@Value("${castlemock.mock.caller.parameter:" + DEFAULT_PARAMETER + "}") final String parameter) {
        this.parameter = parameter == null || parameter.isBlank() ? DEFAULT_PARAMETER : parameter.trim();
    }

    /** The name of the query parameter that holds the mark */
    public String getParameter() {
        return parameter;
    }

    /**
     * @return The mark that the caller put into the address, or empty when there is none
     */
    public Optional<String> mark(final HttpServletRequest request) {
        return Optional.ofNullable(request.getParameter(parameter))
                .map(MockCaller::clean)
                .filter(value -> !value.isEmpty());
    }

    /**
     * @return The address of the caller: the one that a proxy in front passes on, or the one of the connection
     */
    public String host(final HttpServletRequest request) {
        final String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return clean(forwarded.split(",")[0]);
        }
        return clean(request.getRemoteAddr());
    }

    /**
     * @return The parameters of the request without the mark, as the mock is meant to see them
     */
    public Set<HttpParameter> withoutMark(final Set<HttpParameter> parameters) {
        if (parameters.stream().noneMatch(candidate -> parameter.equals(candidate.getName()))) {
            return parameters;
        }
        return parameters.stream()
                .filter(candidate -> !parameter.equals(candidate.getName()))
                .collect(Collectors.toSet());
    }

    /** A value that came from outside, made safe for a page and a line of the log */
    static String clean(final String value) {
        if (value == null) {
            return "";
        }
        final String cleaned = value.replaceAll("[\\p{Cntrl}]", "").trim();
        return cleaned.length() > MAX_LENGTH ? cleaned.substring(0, MAX_LENGTH) : cleaned;
    }

}
