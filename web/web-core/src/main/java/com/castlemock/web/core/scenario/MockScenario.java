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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * A request can name the mock response that it wants, with a header:
 * <pre>X-Mock-Scenario: Inactive company</pre>
 * The named response is given to this request only. Nothing is switched on or off, so everybody
 * else who calls the same operation or method is answered as before. A response that is disabled
 * can be named as well: enabled and disabled is the choice for the requests without the header.
 */
@Component
public class MockScenario {

    public static final String DEFAULT_HEADER = "X-Mock-Scenario";

    private final String header;

    public MockScenario() {
        this(DEFAULT_HEADER);
    }

    @Autowired
    public MockScenario(@Value("${castlemock.mock.scenario.header:" + DEFAULT_HEADER + "}") final String header) {
        this.header = header == null || header.isBlank() ? DEFAULT_HEADER : header.trim();
    }

    /** The name of the header that names the response */
    public String getHeader() {
        return header;
    }

    /**
     * @return The name that the request asks for, or empty when the request has no such header
     */
    public Optional<String> requested(final Collection<HttpHeader> headers) {
        if (headers == null) {
            return Optional.empty();
        }
        return headers.stream()
                .filter(candidate -> header.equalsIgnoreCase(candidate.getName()))
                .map(HttpHeader::getValue)
                .filter(value -> value != null && !value.isBlank())
                .map(String::trim)
                .findFirst();
    }

    /**
     * Finds the response with the asked name. The name is compared as it is and without regard to
     * upper and lower case. A header holds only plain characters, so a name with other letters can
     * be sent percent-encoded (%D0%A4...) and is found as well. Of several responses with the
     * same name an enabled one is taken.
     */
    public static <T> Optional<T> find(final List<T> responses, final Function<T, String> name,
                                       final Predicate<T> enabled, final String asked) {
        final String decoded = decode(asked);
        final List<T> matching = responses.stream()
                .filter(response -> {
                    final String candidate = String.valueOf(name.apply(response)).trim();
                    return candidate.equalsIgnoreCase(asked) || candidate.equalsIgnoreCase(decoded);
                })
                .toList();
        return matching.stream().filter(enabled).findFirst().or(() -> matching.stream().findFirst());
    }

    private static String decode(final String value) {
        try {
            // A plus sign in a name stays a plus sign
            return URLDecoder.decode(value.replace("+", "%2B"), StandardCharsets.UTF_8).trim();
        } catch (IllegalArgumentException exception) {
            return value;
        }
    }

}
