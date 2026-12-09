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

package com.castlemock.web.mock.grpc.engine;

import com.castlemock.model.core.http.HttpHeader;
import io.grpc.Metadata;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;

class GrpcWireTest {

    private static HttpHeader header(final String name, final String value) {
        return HttpHeader.builder().name(name).value(value).build();
    }

    @Test
    void headersBecomeMetadataAndBack() {
        final Metadata metadata = GrpcWire.metadata(List.of(header("X-Served-By", "castle"), header("x-twice", "a"), header("x-twice", "b")));
        final List<HttpHeader> headers = GrpcWire.headers(metadata);
        Assertions.assertEquals(3, headers.size());
        Assertions.assertTrue(headers.contains(header("x-served-by", "castle")));
        Assertions.assertEquals(List.of(), GrpcWire.headers(null));
    }

    @Test
    void namesThatGrpcSetsItselfOrDoesNotAllowAreLeftOut() {
        final Metadata metadata = GrpcWire.metadata(List.of(header("grpc-status", "0"), header("Content-Type", "text/plain"),
                header(":path", "/x"), header("x-bytes-bin", "AAAA"), header("bad name", "x"), header("", "x"),
                header("x-text", "здравей")));
        Assertions.assertEquals(java.util.Set.of("x-text"), metadata.keys());
        // Metadata are ASCII: a letter outside it is not sent as it is
        Assertions.assertEquals("???????", metadata.get(Metadata.Key.of("x-text", Metadata.ASCII_STRING_MARSHALLER)));
        Assertions.assertTrue(GrpcWire.metadata(null).keys().isEmpty());
    }

    @Test
    void aCallIsARequestForTheSharedPartsOfTheMocks() {
        final HttpServletRequest request = GrpcCallRequest.of("shop.v1.Orders/Get",
                List.of(header("x-mock-scenario", "Missing"), header("mockCaller", "aiki")), "10.1.2.3");
        Assertions.assertEquals("Missing", request.getHeader("X-Mock-Scenario"));
        // The mark of the caller is a parameter of the address for the other kinds, metadata here
        Assertions.assertEquals("aiki", request.getParameter("mockCaller"));
        Assertions.assertNull(request.getHeader("nothing"));
        Assertions.assertEquals("10.1.2.3", request.getRemoteAddr());
        Assertions.assertEquals("/shop.v1.Orders/Get", request.getRequestURI());
        Assertions.assertEquals("grpc:/shop.v1.Orders/Get", request.getRequestURL().toString());
        Assertions.assertNull(request.getAttribute("noted"));
        request.setAttribute("noted", 7);
        Assertions.assertEquals(7, request.getAttribute("noted"));
        request.removeAttribute("noted");
        Assertions.assertNull(request.getAttribute("noted"));
        Assertions.assertEquals(0, request.getContentLength());
        Assertions.assertFalse(request.isSecure());
        Assertions.assertNull(request.getQueryString());
        Assertions.assertEquals("", GrpcCallRequest.of("a.B/C", List.of(), null).getRemoteAddr());
    }
}
