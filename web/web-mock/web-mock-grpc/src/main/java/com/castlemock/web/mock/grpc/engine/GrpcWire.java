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
import io.grpc.MethodDescriptor;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * What the server and the client of the gRPC mocks share: messages pass as the bytes they
 * are, and metadata are kept as headers.
 *
 * @since 2.1
 */
final class GrpcWire {

    /** A message is not read here: the .proto files of the project say what it is */
    static final MethodDescriptor.Marshaller<byte[]> BYTES = new MethodDescriptor.Marshaller<>() {
        @Override
        public InputStream stream(final byte[] value) {
            return new ByteArrayInputStream(value);
        }

        @Override
        public byte[] parse(final InputStream stream) {
            try {
                return stream.readAllBytes();
            } catch (IOException exception) {
                throw new UncheckedIOException(exception);
            }
        }
    };

    /** Entries that belong to one connection and are not passed on or set by a mock response */
    private static final Set<String> OF_THE_CONNECTION = Set.of("content-type", "user-agent", "te", "host",
            "content-length", "connection", "transfer-encoding");

    private GrpcWire() {
    }

    static MethodDescriptor<byte[], byte[]> method(final String fullName, final MethodDescriptor.MethodType type) {
        return MethodDescriptor.<byte[], byte[]>newBuilder()
                .setType(type)
                .setFullMethodName(fullName)
                .setRequestMarshaller(BYTES)
                .setResponseMarshaller(BYTES)
                .build();
    }

    /** The text entries of the metadata; an entry with bytes (a name that ends in -bin) is left out */
    static List<HttpHeader> headers(final Metadata metadata) {
        final List<HttpHeader> headers = new ArrayList<>();
        if (metadata == null) {
            return headers;
        }
        for (String name : metadata.keys()) {
            if (name.endsWith(Metadata.BINARY_HEADER_SUFFIX)) {
                continue;
            }
            final Iterable<String> values = metadata.getAll(Metadata.Key.of(name, Metadata.ASCII_STRING_MARSHALLER));
            if (values == null) {
                continue;
            }
            for (String value : values) {
                headers.add(HttpHeader.builder().name(name).value(value).build());
            }
        }
        return headers;
    }

    /** The headers as metadata; a name that gRPC does not allow or sets itself is left out */
    static Metadata metadata(final Collection<HttpHeader> headers) {
        final Metadata metadata = new Metadata();
        if (headers == null) {
            return metadata;
        }
        for (HttpHeader header : headers) {
            final String name = header.getName() == null ? "" : header.getName().strip().toLowerCase(Locale.ROOT);
            if (name.isEmpty() || name.startsWith("grpc-") || name.startsWith(":") || OF_THE_CONNECTION.contains(name)
                    || name.endsWith(Metadata.BINARY_HEADER_SUFFIX) || !name.matches("[0-9a-z_.-]+")) {
                continue;
            }
            final String value = header.getValue() == null ? "" : header.getValue().replaceAll("[^\\x20-\\x7E]", "?");
            metadata.put(Metadata.Key.of(name, Metadata.ASCII_STRING_MARSHALLER), value);
        }
        return metadata;
    }
}
