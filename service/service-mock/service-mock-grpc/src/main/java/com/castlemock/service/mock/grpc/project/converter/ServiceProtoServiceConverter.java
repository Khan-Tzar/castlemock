/*
 * Copyright 2020 Karl Dahlgren
 *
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

import com.castlemock.model.core.http.HttpMethod;
import com.castlemock.model.core.utility.IdUtility;
import com.castlemock.model.mock.grpc.domain.GrpcMockResponse;
import com.castlemock.model.mock.grpc.domain.GrpcMockResponseStatus;
import com.castlemock.model.mock.grpc.domain.GrpcMethod;
import com.castlemock.model.mock.grpc.domain.GrpcMethodIdentifier;
import com.castlemock.model.mock.grpc.domain.GrpcMethodIdentifyStrategy;
import com.castlemock.model.mock.grpc.domain.GrpcMethodStatus;
import com.castlemock.model.mock.grpc.domain.GrpcProtoService;
import com.castlemock.model.mock.grpc.domain.GrpcResponseStrategy;
import com.castlemock.service.mock.grpc.project.converter.types.Attribute;
import com.castlemock.service.mock.grpc.project.converter.types.Binding;
import com.castlemock.service.mock.grpc.project.converter.types.BindingMethod;
import com.castlemock.service.mock.grpc.project.converter.types.Message;
import com.castlemock.service.mock.grpc.project.converter.types.Namespace;
import com.castlemock.service.mock.grpc.project.converter.types.ProtoServiceType;
import com.castlemock.service.mock.grpc.project.converter.types.ProtoServiceTypeMethod;
import com.castlemock.service.mock.grpc.project.converter.types.ProtoServiceTypeMethodInput;
import com.castlemock.service.mock.grpc.project.converter.types.ProtoServiceTypeMethodOutput;
import com.castlemock.service.mock.grpc.project.converter.types.ServiceProtoService;
import com.castlemock.service.mock.grpc.project.converter.types.ServiceProtoServiceAddress;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

public final class ServiceProtoServiceConverter {

    private static final Integer DEFAULT_RESPONSE_SEQUENCE_INDEX = 0;
    private static final String AUTO_GENERATED_MOCK_RESPONSE_DEFAULT_NAME = "Auto-generated mocked response";
    private static final Integer DEFAULT_HTTP_STATUS_CODE = 200;

    private ServiceProtoServiceConverter(){

    }

    public static GrpcProtoService toGrpcProtoService(final ServiceProtoService serviceProtoService,
                                      final String projectId,
                                      final Set<Binding> bindings,
                                      final Set<ProtoServiceType> protoServiceTypes,
                                      final Set<Message> messages,
                                      final Set<Namespace> namespaces,
                                      final boolean generateResponse){
        final Binding binding = bindings.stream()
                .filter(tmp -> serviceProtoService.getBinding().getLocalName().equals(tmp.getName()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unable to find the binding"));

        final ProtoServiceType protoServiceType = protoServiceTypes.stream()
                .filter(tmp -> binding.getType().getLocalName().equals(tmp.getName()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unable to find the protoService type"));

        final String protoServiceId = IdUtility.generateId();
        final List<GrpcMethod> methods = binding.getMethods()
                .stream()
                .map(bindingMethod -> toGrpcMethod(bindingMethod,protoServiceId, protoServiceType,
                        messages, namespaces, serviceProtoService.getAddress(), generateResponse))
                .collect(Collectors.toList());

        return GrpcProtoService.builder()
                .id(protoServiceId)
                .projectId(projectId)
                .name(serviceProtoService.getName())
                .methods(methods)
                .uri(serviceProtoService.getName())
                .invokeAddress(serviceProtoService.getName())
                .build();
    }

    private static GrpcMethod toGrpcMethod(final BindingMethod bindingMethod,
                                                 final String protoServiceId,
                                                 final ProtoServiceType protoServiceType,
                                                 final Set<Message> messages,
                                                 final Set<Namespace> namespaces,
                                                 final ServiceProtoServiceAddress address,
                                                 final boolean generateResponse){
        final ProtoServiceTypeMethod protoServiceTypeMethod = protoServiceType.getMethods().stream()
                .filter(p -> bindingMethod.getName().equals(p.getName()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unable to find protoService type with the following name: " + bindingMethod.getName()));

        final Optional<Message> inputMessage = messages.stream()
                .filter(message -> protoServiceTypeMethod.getInput()
                        .map(ProtoServiceTypeMethodInput::getMessage)
                        .map(Attribute::getLocalName)
                        .map(localName -> localName.equals(message.getName()))
                        .orElse(Boolean.FALSE))
                .findFirst();

        final Optional<Message> outputMessage = messages.stream()
                .filter(message -> protoServiceTypeMethod.getOutput()
                        .map(ProtoServiceTypeMethodOutput::getMessage)
                        .map(Attribute::getLocalName)
                        .map(localName -> localName.equals(message.getName()))
                        .orElse(Boolean.FALSE))
                .findFirst();

        final GrpcMethodIdentifier methodRequestIdentifier =
                BindingMethodConverter.toGrpcMethodIdentifierInput(bindingMethod,
                        inputMessage.orElse(null), namespaces);

        final GrpcMethodIdentifier methodResponseIdentifier =
                BindingMethodConverter.toGrpcMethodIdentifierOutput(bindingMethod,
                        outputMessage.orElse(null), namespaces);

        final String defaultBody = GrpcMethodIdentifierConverter.toDefaultBody(methodResponseIdentifier);

        final String methodId = IdUtility.generateId();
        final List<GrpcMockResponse> mockResponses = generateResponse ?
                List.of(createGrpcMockResponse(defaultBody, methodId)) : List.of();

        return GrpcMethod.builder()
                .id(methodId)
                .protoServiceId(protoServiceId)
                .methodIdentifier(methodRequestIdentifier)
                .name(bindingMethod.getName())
                .httpMethod(HttpMethod.POST)
                .status(GrpcMethodStatus.MOCKED)
                .responseStrategy(GrpcResponseStrategy.RANDOM)
                .forwardedEndpoint(address.getLocation())
                .originalEndpoint(address.getLocation())
                .grpcVersion(address.getVersion())
                .mockResponses(mockResponses)
                .defaultBody(defaultBody)
                .currentResponseSequenceIndex(DEFAULT_RESPONSE_SEQUENCE_INDEX)
                .identifyStrategy(GrpcMethodIdentifyStrategy.ELEMENT_NAMESPACE)
                .simulateNetworkDelay(false)
                .mockOnFailure(false)
                .automaticForward(false)
                .build();
    }

    private static GrpcMockResponse createGrpcMockResponse(final String defaultBody,
                                                           final String methodId){
        return GrpcMockResponse.builder()
                .id(IdUtility.generateId())
                .methodId(methodId)
                .body(defaultBody)
                .status(GrpcMockResponseStatus.ENABLED)
                .name(AUTO_GENERATED_MOCK_RESPONSE_DEFAULT_NAME)
                .httpStatusCode(DEFAULT_HTTP_STATUS_CODE)
                .usingExpressions(false)
                .build();
    }

}
