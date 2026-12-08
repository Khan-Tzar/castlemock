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

package com.castlemock.model.core.callback;

import com.castlemock.model.core.http.HttpHeader;
import com.castlemock.model.core.template.ResponseTemplate;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * A call that a mock makes by itself after its answer: the second step of a service that
 * answers "accepted" at once and sends the result later with a request of its own.
 *
 * @param method  GET, POST, PUT, PATCH or DELETE
 * @param url     where the call goes; like the headers and the body it may hold the expressions of the mock response
 * @param headers the headers of the call
 * @param body    the body of the call; not sent with GET
 * @param delay   how long after the answer the call is made, in milliseconds
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record MockCallback(String method, String url, List<HttpHeader> headers, String body, Integer delay) {

    /** How many callbacks one mock response has at most */
    public static final int MAX_CALLBACKS = 10;
    /** The longest delay: one hour */
    public static final int MAX_DELAY = 3_600_000;
    /** The methods of a callback */
    public static final Set<String> METHODS = Set.of("GET", "POST", "PUT", "PATCH", "DELETE");

    public MockCallback {
        headers = headers == null ? List.of() : List.copyOf(headers);
    }

    /**
     * The callbacks of a mock response as they are saved: the method in capital letters, the URL
     * without spaces around it, no delay as 0.
     *
     * @param advanced whether the mock response is an advanced template; the texts of its callbacks are templates then
     * @throws CallbackException when a callback cannot be saved; the message says which and why
     */
    public static List<MockCallback> checked(final List<MockCallback> callbacks, final boolean advanced) {
        if (callbacks == null || callbacks.isEmpty()) {
            return List.of();
        }
        if (callbacks.size() > MAX_CALLBACKS) {
            throw new CallbackException("A mock response has at most " + MAX_CALLBACKS + " callbacks");
        }
        final List<MockCallback> checked = new ArrayList<>();
        for (int index = 0; index < callbacks.size(); index++) {
            final MockCallback callback = callbacks.get(index);
            final String name = "Callback " + (index + 1) + ": ";
            if (callback == null) {
                throw new CallbackException(name + "it is empty");
            }
            final String method = callback.method() == null ? "" : callback.method().trim().toUpperCase(Locale.ROOT);
            if (!METHODS.contains(method)) {
                throw new CallbackException(name + "the method has to be one of GET, POST, PUT, PATCH and DELETE");
            }
            final String url = callback.url() == null ? "" : callback.url().trim();
            if (url.isEmpty()) {
                throw new CallbackException(name + "the URL is missing");
            }
            if (!url.contains("${") && !url.contains("{{")) {
                // A URL that is written out is checked here; one with expressions is checked when it is called
                final String problem = problem(url);
                if (problem != null) {
                    throw new CallbackException(name + problem);
                }
            }
            final int delay = callback.delay() == null ? 0 : callback.delay();
            if (delay < 0 || delay > MAX_DELAY) {
                throw new CallbackException(name + "the delay is between 0 and " + MAX_DELAY + " milliseconds");
            }
            for (HttpHeader header : callback.headers()) {
                if (header == null || header.getName() == null || header.getName().isBlank()) {
                    throw new CallbackException(name + "a header has no name");
                }
                if (header.getValue() == null) {
                    throw new CallbackException(name + "the header " + header.getName() + " has no value");
                }
            }
            if (advanced) {
                template(name + "the URL", url);
                for (HttpHeader header : callback.headers()) {
                    template(name + "the header " + header.getName(), header.getValue());
                }
                template(name + "the body", callback.body());
            }
            checked.add(new MockCallback(method, url, callback.headers(), callback.body(), delay));
        }
        return List.copyOf(checked);
    }

    /** Why a URL cannot be called, or null when it can: http or https and a host are needed */
    public static String problem(final String url) {
        final URI uri;
        try {
            uri = new URI(url);
        } catch (Exception exception) {
            return "the URL " + url + " cannot be read";
        }
        final String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!scheme.equals("http") && !scheme.equals("https")) {
            return "the URL has to start with http:// or https://";
        }
        if (uri.getHost() == null || uri.getHost().isEmpty()) {
            return "the URL " + url + " has no host";
        }
        return null;
    }

    private static void template(final String what, final String text) {
        if (text != null) {
            ResponseTemplate.problem(text).ifPresent(problem -> {
                throw new CallbackException(what + " cannot be read as an advanced template: " + problem);
            });
        }
    }
}
