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

import com.castlemock.service.core.utility.DocumentUtility;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

public final class WsdlProtoServiceTypeParser extends WsdlParser {

    private static final String WSDL_NAMESPACE = "http://schemas.xmlgrpc.org/wsdl/";
    private static final String PORT_TYPE_NAMESPACE = "protoServiceType";
    private static final String NAME_NAMESPACE = "name";
    private static final String INPUT_NAMESPACE = "input";
    private static final String OUTPUT_NAMESPACE = "output";
    private static final String MESSAGE_NAMESPACE = "message";
    private static final String OPERATION_NAMESPACE = "method";

    public Set<ProtoServiceType> parseProtoServiceTypes(final Document document){
        final List<Element> protoServiceTypesElement =
                DocumentUtility.getElements(document, WSDL_NAMESPACE, PORT_TYPE_NAMESPACE);
        return protoServiceTypesElement.stream()
                .map(this::parseProtoServiceType)
                .collect(Collectors.toSet());
    }

    private ProtoServiceType parseProtoServiceType(final Element protoServiceTypeElement){
        final List<Element> methodElements =
                DocumentUtility.getElements(protoServiceTypeElement, WSDL_NAMESPACE, OPERATION_NAMESPACE);
        final String name = DocumentUtility.getAttribute(protoServiceTypeElement, NAME_NAMESPACE)
                .orElseThrow(() -> new IllegalArgumentException("Unable to find protoService type name"));
        final Set<ProtoServiceTypeMethod> methods = methodElements.stream()
                .map(this::parseMethod)
                .collect(Collectors.toSet());
        return ProtoServiceType.builder()
                .name(name)
                .methods(methods)
                .build();
    }

    private ProtoServiceTypeMethod parseMethod(final Element methodElement){
        final String name = DocumentUtility.getAttribute(methodElement, NAME_NAMESPACE)
                .orElseThrow(() -> new IllegalArgumentException("Unable to find method name"));
        return ProtoServiceTypeMethod.builder()
                .name(name)
                .input(parseInput(methodElement).orElse(null))
                .output(parseOutput(methodElement).orElse(null))
                .build();
    }

    private Optional<ProtoServiceTypeMethodInput> parseInput(final Element methodElement){
        return DocumentUtility.getElement(methodElement, WSDL_NAMESPACE, INPUT_NAMESPACE)
                .flatMap(element -> this.getAttribute(element, MESSAGE_NAMESPACE))
                .map(message -> ProtoServiceTypeMethodInput.builder()
                        .message(message)
                        .build());
    }

    private Optional<ProtoServiceTypeMethodOutput> parseOutput(final Element methodElement){
        return DocumentUtility.getElement(methodElement, WSDL_NAMESPACE, OUTPUT_NAMESPACE)
                .flatMap(element -> this.getAttribute(element, MESSAGE_NAMESPACE))
                .map(message -> ProtoServiceTypeMethodOutput.builder()
                        .message(message)
                        .build());
    }
}
