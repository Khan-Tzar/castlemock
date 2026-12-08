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

package com.castlemock.web.core.callback;

import com.castlemock.model.core.callback.MockCallback;
import com.castlemock.model.core.http.HttpHeader;
import com.sun.net.httpserver.HttpServer;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MockCallbacksTest {

    private HttpServer partner;
    private String partnerUrl;
    private final List<String> received = new CopyOnWriteArrayList<>();
    private MockCallbacks callbacks;

    @BeforeEach
    void start() throws Exception {
        partner = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        partner.createContext("/", exchange -> {
            final String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            received.add(exchange.getRequestMethod() + " " + exchange.getRequestURI() + " "
                    + exchange.getRequestHeaders().getFirst("X-Token") + " " + body);
            exchange.sendResponseHeaders(exchange.getRequestURI().getPath().endsWith("/moved") ? 302 : 202, -1);
            exchange.close();
        });
        partner.start();
        partnerUrl = "http://127.0.0.1:" + partner.getAddress().getPort();
    }

    @AfterEach
    void stop() {
        partner.stop(0);
        if (callbacks != null) {
            callbacks.stop();
        }
    }

    /** A request that keeps its attributes, as the real one does */
    private static HttpServletRequest request() {
        final HttpServletRequest request = Mockito.mock(HttpServletRequest.class);
        final Map<String, Object> attributes = new HashMap<>();
        Mockito.doAnswer(call -> attributes.put(call.getArgument(0), call.getArgument(1)))
                .when(request).setAttribute(Mockito.anyString(), Mockito.any());
        Mockito.when(request.getAttribute(Mockito.anyString())).thenAnswer(call -> attributes.get(call.<String>getArgument(0)));
        Mockito.doAnswer(call -> attributes.remove(call.<String>getArgument(0)))
                .when(request).removeAttribute(Mockito.anyString());
        return request;
    }

    @Test
    @DisplayName("A callback is sent to an allowed host with its texts filled in, and its result comes into the event")
    void sent() throws Exception {
        callbacks = new MockCallbacks("127.0.0.1");
        final HttpServletRequest request = request();
        MockCallbacks.plan(request, "Accepted", List.of(new MockCallback("POST", partnerUrl + "/result/ID?key=secret",
                        List.of(HttpHeader.builder().name("X-Token").value("t-ID").build()), "{\"id\":\"ID\"}", 0)),
                text -> text.replace("ID", "4711"));
        final String waiting = callbacks.begin(request);
        assertEquals("POST " + partnerUrl + "/result/4711?...: waiting, it is sent 0 ms after the answer", waiting);

        final LinkedBlockingQueue<String> results = new LinkedBlockingQueue<>();
        callbacks.send(request, "REST", "project", results::add);
        final String result = results.poll(10, TimeUnit.SECONDS);
        assertNotNull(result);
        assertTrue(result.matches("POST " + java.util.regex.Pattern.quote(partnerUrl + "/result/4711?...") + ": status 202 in \\d+ ms"), result);
        assertEquals(List.of("POST /result/4711?key=secret t-4711 {\"id\":\"4711\"}"), received);
    }

    @Test
    @DisplayName("Without the setting no host is allowed and nothing is sent")
    void noHostAllowed() throws Exception {
        callbacks = new MockCallbacks();
        final HttpServletRequest request = request();
        MockCallbacks.plan(request, "Accepted", List.of(new MockCallback("GET", partnerUrl + "/result", null, null, 0)), null);
        assertEquals("GET " + partnerUrl + "/result: not sent: no host is allowed for callbacks (the setting CASTLEMOCK_CALLBACK_HOSTS is empty)",
                callbacks.begin(request));
        callbacks.send(request, "REST", "project", results -> true);
        Thread.sleep(300);
        assertTrue(received.isEmpty());
    }

    @Test
    @DisplayName("A host is allowed by its name, by its name and port, by its domain or by the star")
    void allowedHosts() {
        callbacks = new MockCallbacks("partner.example, other:8443, *.test.example");
        assertNull(callbacks.refused("http://partner.example/x"));
        assertNull(callbacks.refused("https://PARTNER.example:9443/x"));
        assertNull(callbacks.refused("https://other:8443/x"));
        assertNull(callbacks.refused("http://a.b.test.example/x"));
        assertEquals("the host other is not in the list of the hosts that callbacks may call (CASTLEMOCK_CALLBACK_HOSTS)",
                callbacks.refused("https://other/x"));
        assertNotNull(callbacks.refused("http://test.example/x"));
        assertNotNull(callbacks.refused("http://partner.example.evil/x"));
        // The host is what comes after the user and password, not what stands before them
        assertNotNull(callbacks.refused("http://partner.example@evil/x"));
        assertEquals("the URL has to start with http:// or https://", callbacks.refused("file:///etc/passwd"));
        assertNull(new MockCallbacks("*").refused("http://anything/x"));
    }

    @Test
    @DisplayName("A redirect is not followed and a callback that cannot be filled in is not sent")
    void redirectAndFailure() throws Exception {
        callbacks = new MockCallbacks("127.0.0.1");
        final HttpServletRequest request = request();
        MockCallbacks.plan(request, "Accepted", List.of(
                        new MockCallback("GET", partnerUrl + "/moved", null, null, 0),
                        new MockCallback("GET", partnerUrl + "/broken", null, null, 0)),
                text -> {
                    if (text.endsWith("/broken")) {
                        throw new IllegalStateException("the request has no id");
                    }
                    return text;
                });
        final String waiting = callbacks.begin(request);
        assertTrue(waiting.endsWith("\nGET " + partnerUrl + "/broken: not sent: the request has no id"), waiting);
        final LinkedBlockingQueue<String> results = new LinkedBlockingQueue<>();
        callbacks.send(request, "SOAP", "project", results::add);
        final String result = results.poll(10, TimeUnit.SECONDS);
        assertNotNull(result);
        assertTrue(result.contains("/moved: status 302 in "), result);
        assertEquals(1, received.size());
    }

    @Test
    @DisplayName("The log and the event do not show the password and the query of a URL")
    void shown() {
        assertEquals("https://partner/result?...", MockCallbacks.shown("https://user:password@partner/result?token=secret"));
        assertEquals("http://partner/result", MockCallbacks.shown("http://partner/result"));
        assertFalse(MockCallbacks.shown("http://partner/a@b").isEmpty());
    }
}
