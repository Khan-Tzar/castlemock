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

import com.castlemock.service.mock.grpc.proto.ProtoSchema;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What differs between the methods of two sets of .proto files.
 *
 * @since 2.1
 */
public final class GrpcDefinitionDifference {

    /** A method as the files describe it */
    public record Described(String inputType, String outputType, boolean clientStreaming, boolean serverStreaming) {
    }

    private GrpcDefinitionDifference() {
    }

    /** The name a method is listed by: package.Service/Method */
    public static String key(final String service, final String method) {
        return service + "/" + method;
    }

    /**
     * @throws com.castlemock.service.mock.grpc.proto.ProtoException When the files cannot be read
     */
    public static Map<String, Described> methods(final List<GrpcDefinition.Source> sources) {
        final Map<String, String> files = new LinkedHashMap<>();
        sources.forEach(source -> files.put(source.name(), source.content()));
        final Map<String, Described> methods = new LinkedHashMap<>();
        for (ProtoSchema.Method method : ProtoSchema.read(files).getMethods()) {
            methods.put(method.fullName(), new Described(method.inputType(), method.outputType(),
                    method.clientStreaming(), method.serverStreaming()));
        }
        return methods;
    }

    /** What changed in a method, in sentences for the page; empty when nothing did */
    public static List<String> changes(final Described before, final Described after) {
        final List<String> changes = new ArrayList<>();
        if (!before.inputType().equals(after.inputType())) {
            changes.add("The request was " + before.inputType() + " and is " + after.inputType());
        }
        if (!before.outputType().equals(after.outputType())) {
            changes.add("The answer was " + before.outputType() + " and is " + after.outputType());
        }
        if (before.clientStreaming() != after.clientStreaming()) {
            changes.add(after.clientStreaming() ? "The client now sends a stream of requests" : "The client now sends one request, not a stream");
        }
        if (before.serverStreaming() != after.serverStreaming()) {
            changes.add(after.serverStreaming() ? "The answer is now a stream" : "The answer is now one message, not a stream");
        }
        return changes;
    }
}
