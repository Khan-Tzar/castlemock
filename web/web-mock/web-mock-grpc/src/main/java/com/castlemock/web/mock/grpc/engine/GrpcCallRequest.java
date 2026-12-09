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
import jakarta.servlet.http.HttpServletRequest;

import java.lang.reflect.Proxy;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A gRPC call in the shape the shared parts of the mocks know a call by: a servlet request.
 * The response of one caller, the faults, the callbacks and the usage keep what they note
 * about a call in the attributes of its request, and read the caller from it.
 * <p>
 * The metadata of the call are its headers. A metadata entry is also what a parameter of
 * the address is for the other kinds of mock: the mark of the caller is sent as metadata.
 *
 * @since 2.1
 */
public final class GrpcCallRequest {

    private GrpcCallRequest() {
    }

    /**
     * @param method   The full name of the method: package.Service/Method
     * @param metadata The metadata of the call
     * @param address  The address the call came from; can be null
     */
    public static HttpServletRequest of(final String method, final Collection<HttpHeader> metadata, final String address) {
        final Map<String, Object> attributes = new HashMap<>();
        return (HttpServletRequest) Proxy.newProxyInstance(GrpcCallRequest.class.getClassLoader(),
                new Class<?>[]{HttpServletRequest.class}, (proxy, called, arguments) -> {
                    switch (called.getName()) {
                        case "getAttribute":
                            return attributes.get((String) arguments[0]);
                        case "setAttribute":
                            attributes.put((String) arguments[0], arguments[1]);
                            return null;
                        case "removeAttribute":
                            attributes.remove((String) arguments[0]);
                            return null;
                        case "getAttributeNames":
                            return Collections.enumeration(List.copyOf(attributes.keySet()));
                        case "getHeader":
                        case "getParameter":
                            return value(metadata, (String) arguments[0]);
                        case "getHeaderNames":
                        case "getParameterNames":
                            return Collections.enumeration(metadata.stream().map(HttpHeader::getName).distinct().toList());
                        case "getHeaders":
                            return Collections.enumeration(metadata.stream()
                                    .filter(entry -> entry.getName().equalsIgnoreCase((String) arguments[0]))
                                    .map(HttpHeader::getValue).toList());
                        case "getParameterMap":
                            return Map.of();
                        case "getRemoteAddr":
                        case "getRemoteHost":
                            return address == null ? "" : address;
                        case "getMethod":
                            return "POST";
                        case "getRequestURI":
                        case "getServletPath":
                            return "/" + method;
                        case "getRequestURL":
                            return new StringBuffer("grpc:/" + method);
                        case "getContextPath":
                            return "";
                        case "getScheme":
                            return "grpc";
                        case "getProtocol":
                            return "HTTP/2.0";
                        case "getContentType":
                            return "application/grpc";
                        case "getCharacterEncoding":
                            return "UTF-8";
                        case "toString":
                            return "gRPC call of " + method;
                        case "hashCode":
                            return System.identityHashCode(proxy);
                        case "equals":
                            return proxy == arguments[0];
                        default:
                            return empty(called.getReturnType());
                    }
                });
    }

    private static String value(final Collection<HttpHeader> metadata, final String name) {
        return metadata.stream()
                .filter(entry -> entry.getName().equalsIgnoreCase(name))
                .map(HttpHeader::getValue)
                .findFirst()
                .orElse(null);
    }

    /** What a method of the request that has no meaning for a gRPC call answers */
    private static Object empty(final Class<?> type) {
        if (type == boolean.class) {
            return false;
        }
        if (type == int.class) {
            return 0;
        }
        if (type == long.class) {
            return 0L;
        }
        return null;
    }
}
