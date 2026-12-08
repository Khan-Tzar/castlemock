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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MockCallbackTest {

    private static MockCallback callback(final String method, final String url, final Integer delay) {
        return new MockCallback(method, url, null, null, delay);
    }

    private static String refused(final boolean advanced, final MockCallback... callbacks) {
        return assertThrows(CallbackException.class, () -> MockCallback.checked(List.of(callbacks), advanced)).getMessage();
    }

    @Test
    @DisplayName("A callback is saved with its method in capital letters, its URL trimmed and no delay as 0")
    void saved() {
        final List<MockCallback> checked = MockCallback.checked(List.of(callback("post", " http://partner:8080/result ", null)), false);
        assertEquals(List.of(new MockCallback("POST", "http://partner:8080/result", List.of(), null, 0)), checked);
        assertEquals(List.of(), MockCallback.checked(null, false));
    }

    @Test
    @DisplayName("A callback that cannot be called is refused with its number and the reason")
    void refusedWithTheReason() {
        assertEquals("Callback 1: the method has to be one of GET, POST, PUT, PATCH and DELETE",
                refused(false, callback("TRACE", "http://partner/", 0)));
        assertEquals("Callback 2: the URL is missing",
                refused(false, callback("GET", "http://partner/", 0), callback("GET", " ", 0)));
        assertEquals("Callback 1: the URL has to start with http:// or https://",
                refused(false, callback("GET", "file:///etc/passwd", 0)));
        assertEquals("Callback 1: the URL has to start with http:// or https://",
                refused(false, callback("GET", "partner/result", 0)));
        assertEquals("Callback 1: the delay is between 0 and 3600000 milliseconds",
                refused(false, callback("GET", "http://partner/", 3_600_001)));
        assertEquals("Callback 1: a header has no name", refused(false, new MockCallback("GET", "http://partner/",
                List.of(HttpHeader.builder().name(" ").value("x").build()), null, 0)));
        final List<MockCallback> many = new ArrayList<>();
        for (int index = 0; index <= MockCallback.MAX_CALLBACKS; index++) {
            many.add(callback("GET", "http://partner/", 0));
        }
        assertEquals("A mock response has at most 10 callbacks",
                assertThrows(CallbackException.class, () -> MockCallback.checked(many, false)).getMessage());
    }

    @Test
    @DisplayName("A URL with an expression is checked when it is called, not when it is saved")
    void urlWithExpression() {
        assertEquals(1, MockCallback.checked(List.of(callback("GET", "${QUERY_STRING(name=\"replyTo\")}", 0)), false).size());
        assertEquals(1, MockCallback.checked(List.of(callback("GET", "{{header('X-Reply-To')}}", 0)), true).size());
    }

    @Test
    @DisplayName("The texts of the callbacks of an advanced template are templates and have to be readable")
    void templates() {
        final String message = refused(true, new MockCallback("POST", "http://partner/", List.of(), "{{if}}", 0));
        assertTrue(message.startsWith("Callback 1: the body cannot be read as an advanced template: "), message);
        // Without the switch the same body is plain text
        assertEquals(1, MockCallback.checked(List.of(new MockCallback("POST", "http://partner/", List.of(), "{{if}}", 0)), false).size());
    }
}
