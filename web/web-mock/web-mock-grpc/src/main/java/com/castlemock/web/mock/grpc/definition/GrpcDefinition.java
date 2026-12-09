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

package com.castlemock.web.mock.grpc.definition;

import com.castlemock.service.mock.grpc.proto.ProtoException;
import com.castlemock.service.mock.grpc.proto.ProtoSchema;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The .proto files of a project, read. When they cannot be read, the reason is kept and
 * nothing of the project can be served or checked until readable files are uploaded.
 *
 * @since 2.1
 */
public final class GrpcDefinition {

    /** A .proto file: its path and its text */
    public record Source(String name, String content) {
    }

    private final ProtoSchema schema;
    private final String reason;
    private final List<String> files;

    private GrpcDefinition(final ProtoSchema schema, final String reason, final List<String> files) {
        this.schema = schema;
        this.reason = reason;
        this.files = files;
    }

    public static GrpcDefinition of(final List<Source> sources) {
        final List<String> names = sources.stream().map(Source::name).sorted().toList();
        if (sources.isEmpty()) {
            return new GrpcDefinition(null, "The project has no .proto file", names);
        }
        final Map<String, String> files = new LinkedHashMap<>();
        sources.forEach(source -> files.put(source.name(), source.content()));
        try {
            return new GrpcDefinition(ProtoSchema.read(files), null, names);
        } catch (ProtoException exception) {
            return new GrpcDefinition(null, exception.getMessage(), names);
        }
    }

    /** True when the files were read */
    public boolean usable() {
        return schema != null;
    }

    /** Why the files cannot be used; null when they can */
    public String reason() {
        return reason;
    }

    /** The paths of the files */
    public List<String> files() {
        return files;
    }

    public Optional<ProtoSchema> schema() {
        return Optional.ofNullable(schema);
    }

    /**
     * Checks the body of a mock response against the type of the answer of its method.
     *
     * @param method The full name of the method: package.Service/Method
     * @param body   The body: one answer in JSON, or a list of them for a method that answers with a stream
     * @return What does not fit; empty when the body can be sent as it is
     */
    public List<String> response(final String method, final String body) {
        if (schema == null) {
            return List.of();
        }
        try {
            GrpcBodies.messages(schema, method, body);
            return List.of();
        } catch (ProtoException exception) {
            return List.of(exception.getMessage());
        }
    }
}
