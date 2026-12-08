/*
 * Copyright 2018 Karl Dahlgren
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

package com.castlemock.service.mock.grpc.project.converter.types;

import com.castlemock.model.mock.grpc.domain.GrpcVersion;
import com.castlemock.service.core.utility.DocumentUtility;
import com.castlemock.service.mock.grpc.utility.GrpcUtility;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

public final class WsdlServiceParser extends WsdlParser {

    private static final String WSDL_NAMESPACE = "http://schemas.xmlgrpc.org/wsdl/";
    private static final String GRPC_11_NAMESPACE = "http://schemas.xmlgrpc.org/wsdl/grpc/";
    private static final String GRPC_12_NAMESPACE = "http://schemas.xmlgrpc.org/wsdl/grpc12/";
    private static final String PORT_NAMESPACE = "protoService";
    private static final String NAME_NAMESPACE = "name";
    private static final String BINDING_NAMESPACE = "binding";
    private static final String SERVICE_NAMESPACE = "service";

    public Set<Service> parseServices(final Document document){
        final List<Element> serviceElements = DocumentUtility.getElements(document, WSDL_NAMESPACE, SERVICE_NAMESPACE);
        return serviceElements.stream()
                .map(this::parseService)
                .collect(Collectors.toSet());
    }


    private Service parseService(final Element serviceElement){
        final List<Element> protoServiceElements = DocumentUtility.getElements(serviceElement, WSDL_NAMESPACE, PORT_NAMESPACE);
        final String name = DocumentUtility.getAttribute(serviceElement, NAME_NAMESPACE)
                .orElseThrow(() -> new IllegalArgumentException("Unable to find service name"));
        final Set<ServiceProtoService> protoServices = protoServiceElements.stream()
                .map(this::parseServiceProtoService)
                .flatMap(Optional::stream)
                .collect(Collectors.toSet());
        return Service.builder()
                .name(name)
                .protoServices(protoServices)
                .build();
    }

    private Optional<ServiceProtoService> parseServiceProtoService(final Element serviceProtoServiceElement){
        final Optional<ServiceProtoServiceAddress> address = parseServiceProtoServiceAddress(serviceProtoServiceElement);

        if(address.isEmpty()){
            return Optional.empty();
        }

        final String name = DocumentUtility.getAttribute(serviceProtoServiceElement, NAME_NAMESPACE)
                .orElseThrow(() -> new IllegalArgumentException("Unable to find service protoService name"));
        final Attribute binding = this.getAttribute(serviceProtoServiceElement, BINDING_NAMESPACE)
                .orElseThrow(() -> new IllegalArgumentException("Unable to find binding attribute"));


        return Optional.ofNullable(ServiceProtoService.builder()
                .address(address.get())
                .binding(binding)
                .name(name)
                .build());
    }

    private Optional<ServiceProtoServiceAddress> parseServiceProtoServiceAddress(final Element serviceProtoServiceElement){
        Optional<String> location = GrpcUtility.extractGrpcAddress(serviceProtoServiceElement, GRPC_11_NAMESPACE);
        GrpcVersion version = GrpcVersion.GRPC11;

        if(location.isEmpty()){
            location = GrpcUtility.extractGrpcAddress(serviceProtoServiceElement, GRPC_12_NAMESPACE);
            version = GrpcVersion.GRPC12;
        }
        if(location.isEmpty()){
            return Optional.empty();
        }

        return Optional.of(ServiceProtoServiceAddress.builder()
                .location(location.get())
                .version(version)
                .build());
    }

}
