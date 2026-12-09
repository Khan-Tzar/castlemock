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

package com.castlemock.service.mock.grpc.project.converter;

import com.castlemock.model.core.utility.IdUtility;
import com.castlemock.model.mock.grpc.domain.GrpcMethod;
import com.castlemock.model.mock.grpc.domain.GrpcMethodStatus;
import com.castlemock.model.mock.grpc.domain.GrpcMockResponse;
import com.castlemock.model.mock.grpc.domain.GrpcMockResponseStatus;
import com.castlemock.model.mock.grpc.domain.GrpcProtoService;
import com.castlemock.model.mock.grpc.domain.GrpcResponseStrategy;
import com.castlemock.service.mock.grpc.proto.ProtoSchema;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Turns the .proto files of an upload into the services and methods of a gRPC project.
 *
 * @since 2.1
 */
@Component
public class GrpcProtoServiceConverter {

    private static final String GENERATED_RESPONSE_NAME = "Auto-generated mocked response";
    /** The gRPC status OK */
    private static final int OK = 0;

    /**
     * @param files            The text of every .proto file by its path
     * @param projectId        The project the services are for
     * @param generateResponse True to give every method a first mock response: an answer
     *                         with all fields of the type, each with its empty value
     * @throws com.castlemock.service.mock.grpc.proto.ProtoException When the files cannot be read
     */
    public GrpcProtoServiceConverterResult getGrpcProtoServices(final Map<String, String> files,
                                                                final String projectId,
                                                                final boolean generateResponse) {
        final Map<String, String> byPath = new TreeMap<>();
        if (files != null) {
            files.forEach((path, text) -> byPath.put(ProtoSchema.path(path), text));
        }
        final ProtoSchema schema = ProtoSchema.read(byPath);
        final Map<String, List<ProtoSchema.Method>> byService = new LinkedHashMap<>();
        for (ProtoSchema.Method method : schema.getMethods()) {
            byService.computeIfAbsent(method.service(), service -> new ArrayList<>()).add(method);
        }
        final List<GrpcProtoService> protoServices = new ArrayList<>();
        byService.forEach((service, declared) -> {
            final String protoServiceId = IdUtility.generateId();
            final List<GrpcMethod> methods = new ArrayList<>();
            for (ProtoSchema.Method method : declared) {
                final String methodId = IdUtility.generateId();
                final List<GrpcMockResponse> mockResponses = new ArrayList<>();
                if (generateResponse && !method.clientStreaming()) {
                    final String answer = schema.emptyResponse(method.fullName());
                    mockResponses.add(GrpcMockResponse.builder()
                            .id(IdUtility.generateId())
                            .name(GENERATED_RESPONSE_NAME)
                            .body(method.serverStreaming() ? "[\n" + answer + "\n]" : answer)
                            .methodId(methodId)
                            .status(GrpcMockResponseStatus.ENABLED)
                            .statusCode(OK)
                            .usingExpressions(false)
                            .build());
                }
                methods.add(GrpcMethod.builder()
                        .id(methodId)
                        .name(method.name())
                        .protoServiceId(protoServiceId)
                        .status(GrpcMethodStatus.MOCKED)
                        .responseStrategy(GrpcResponseStrategy.RANDOM)
                        .currentResponseSequenceIndex(0)
                        .simulateNetworkDelay(false)
                        .networkDelay(0L)
                        .mockOnFailure(false)
                        .automaticForward(false)
                        .inputType(method.inputType())
                        .outputType(method.outputType())
                        .clientStreaming(method.clientStreaming())
                        .serverStreaming(method.serverStreaming())
                        .mockResponses(mockResponses)
                        .build());
            }
            protoServices.add(GrpcProtoService.builder()
                    .id(protoServiceId)
                    .name(service)
                    .uri(service)
                    .projectId(projectId)
                    .methods(methods)
                    .build());
        });
        return new GrpcProtoServiceConverterResult(protoServices, byPath);
    }
}
