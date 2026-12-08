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

public final class WsdlBindingParser extends WsdlParser {

    private static final String GRPC_11_NAMESPACE = "http://schemas.xmlgrpc.org/wsdl/grpc/";
    private static final String GRPC_12_NAMESPACE = "http://schemas.xmlgrpc.org/wsdl/grpc12/";

    private static final String WSDL_NAMESPACE = "http://schemas.xmlgrpc.org/wsdl/";
    private static final String BINDING_NAMESPACE = "binding";
    private static final String NAME_NAMESPACE = "name";
    private static final String OPERATION_NAMESPACE = "method";
    private static final String PARTS_NAMESPACE = "parts";
    private static final String INPUT_NAMESPACE = "input";
    private static final String OUTPUT_NAMESPACE = "output";
    private static final String BODY_NAMESPACE = "body";
    private static final String TYPE_NAMESPACE = "type";

    public Set<Binding> parseBindings(final Document document){
        final List<Element> bindingElements =
                DocumentUtility.getElements(document, WSDL_NAMESPACE, BINDING_NAMESPACE);
        return bindingElements.stream()
                .map(this::parseBinding)
                .collect(Collectors.toSet());
    }

    private Binding parseBinding(final Element bindingElement){
        final String name = DocumentUtility.getAttribute(bindingElement, NAME_NAMESPACE)
                .orElseThrow(() -> new IllegalArgumentException("Unable to find binding name"));
        final Attribute type = this.getAttribute(bindingElement, TYPE_NAMESPACE)
                .orElseThrow(() -> new IllegalArgumentException("Unable to find type attribute"));

        final List<Element> methodElements =
                DocumentUtility.getElements(bindingElement, WSDL_NAMESPACE, OPERATION_NAMESPACE);
        final Set<BindingMethod> methods = methodElements.stream()
                .map(this::parseMethod)
                .collect(Collectors.toSet());
        return Binding.builder()
                .name(name)
                .type(type)
                .methods(methods)
                .build();
    }

    private BindingMethod parseMethod(final Element methodElement){
        final String name = DocumentUtility.getAttribute(methodElement, NAME_NAMESPACE)
                .orElseThrow(() -> new IllegalArgumentException("Unable to find method name"));
        return BindingMethod.builder()
                .name(name)
                .input(parseInput(methodElement).orElse(null))
                .output(parseOutput(methodElement).orElse(null))
                .build();
    }

    private Optional<BindingMethodInput> parseInput(final Element methodElement){
        return DocumentUtility.getElement(methodElement, WSDL_NAMESPACE, INPUT_NAMESPACE)
                .map(element -> BindingMethodInput.builder()
                        .body(parseInputBody(element).orElse(null))
                        .build());
    }

    private Optional<BindingMethodOutput> parseOutput(final Element methodElement){
        return DocumentUtility.getElement(methodElement, WSDL_NAMESPACE, OUTPUT_NAMESPACE)
                        .map(element -> BindingMethodOutput.builder()
                        .body(parseOutputBody(element)
                                .orElse(null))
                        .build());
    }

    private Optional<BindingMethodInputBody> parseInputBody(final Element inputElement){
        return DocumentUtility.getElement(inputElement, GRPC_11_NAMESPACE, BODY_NAMESPACE)
                .map(this::parseGrpc11InputBody)
                .orElseGet(() -> this.parseGrpc12InputBody(inputElement));
    }

    private Optional<BindingMethodOutputBody> parseOutputBody(final Element outputElement){
        return DocumentUtility.getElement(outputElement, GRPC_11_NAMESPACE, BODY_NAMESPACE)
                .map(this::parseGrpc11OutputBody)
                .orElseGet(() -> this.parseGrpc12OutputBody(outputElement));
    }

    private Optional<BindingMethodInputBody> parseGrpc11InputBody(final Element element){
        final String parts = DocumentUtility.getAttribute(element, PARTS_NAMESPACE)
                .orElse(null);
        return Optional.of(BindingMethodInputBody.builder()
                .parts(parts)
                .build());
    }

    private Optional<BindingMethodInputBody> parseGrpc12InputBody(final Element inputElement){
        return DocumentUtility.getElement(inputElement, GRPC_12_NAMESPACE, BODY_NAMESPACE)
                .map(element -> {
                    final String parts = DocumentUtility.getAttribute(element, PARTS_NAMESPACE)
                            .orElse(null);
                    return Optional.of(BindingMethodInputBody.builder()
                            .parts(parts)
                            .build());
                })
                .orElse(Optional.empty());
    }

    private Optional<BindingMethodOutputBody> parseGrpc11OutputBody(final Element element){
        final String parts = DocumentUtility.getAttribute(element, PARTS_NAMESPACE)
                .orElse(null);
        return Optional.of(BindingMethodOutputBody.builder()
                .parts(parts)
                .build());
    }

    private Optional<BindingMethodOutputBody> parseGrpc12OutputBody(final Element outputElement){
        return DocumentUtility.getElement(outputElement, GRPC_12_NAMESPACE, BODY_NAMESPACE)
                .map(element -> {
                    final String parts = DocumentUtility.getAttribute(element, PARTS_NAMESPACE)
                            .orElse(null);
                    return Optional.of(BindingMethodOutputBody.builder()
                            .parts(parts)
                            .build());
                })
                .orElse(Optional.empty());
    }
}
