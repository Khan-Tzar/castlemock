/*
 * Copyright 2015 Karl Dahlgren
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

package com.castlemock.model.mock.grpc.domain;

import com.castlemock.model.core.http.HttpMethod;
import com.castlemock.model.core.rule.ResponseRule;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonPOJOBuilder;

import javax.xml.bind.annotation.XmlAccessType;
import javax.xml.bind.annotation.XmlAccessorType;
import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlElementWrapper;
import javax.xml.bind.annotation.XmlRootElement;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
@XmlRootElement
@XmlAccessorType(XmlAccessType.NONE)
@JsonDeserialize(builder = GrpcMethod.Builder.class)
public class GrpcMethod {

    @XmlElement
    private final String id;

    @XmlElement
    private final String name;

    @XmlElement
    private final GrpcMethodIdentifier methodIdentifier;

    @XmlElement
    private final GrpcResponseStrategy responseStrategy;

    @XmlElement
    private final GrpcMethodStatus status;

    @XmlElement
    private final HttpMethod httpMethod;

    @XmlElement
    private final GrpcVersion grpcVersion;

    @XmlElement
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private final String defaultBody;

    @XmlElement
    private final Integer currentResponseSequenceIndex;

    @XmlElement
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private final String forwardedEndpoint;

    @XmlElement
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private final String originalEndpoint;

    @XmlElement
    private final Boolean simulateNetworkDelay;

    @XmlElement
    private final Long networkDelay;

    @XmlElement
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private final String defaultMockResponseId;

    @XmlElement
    private final String protoServiceId;

    @XmlElement
    private final Boolean mockOnFailure;

    @XmlElement
    private final GrpcMethodIdentifyStrategy identifyStrategy;

    @XmlElementWrapper(name = "mockResponses")
    @XmlElement(name = "mockResponse")
    private final List<GrpcMockResponse> mockResponses;

    @XmlElement
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private final String invokeAddress;

    @XmlElement
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private final String defaultResponseName;

    /** The responses by test data, see {@link ResponseRule} */
    @XmlElementWrapper(name = "responseRules")
    @XmlElement(name = "responseRule")
    private final List<ResponseRule> responseRules;

    @XmlElement
    private final Boolean automaticForward;

    /**
     * Set when the method is read for the pages: the method is mocked, but a request for
     * it cannot be answered, because none of its mock responses is enabled. It is not stored.
     */
    @XmlElement
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private final Boolean noEnabledMockResponse;


    private GrpcMethod(final Builder builder){
        this.id = Objects.requireNonNull(builder.id, "id");
        this.name = Objects.requireNonNull(builder.name, "name");
        this.methodIdentifier = Objects.requireNonNull(builder.methodIdentifier, "methodIdentifier");
        this.responseStrategy = Objects.requireNonNull(builder.responseStrategy, "responseStrategy");
        this.status = Objects.requireNonNull(builder.status, "status");
        this.httpMethod = Objects.requireNonNull(builder.httpMethod, "httpMethod");
        this.grpcVersion = Objects.requireNonNull(builder.grpcVersion, "grpcVersion");
        this.currentResponseSequenceIndex = Objects.requireNonNull(builder.currentResponseSequenceIndex, "currentResponseSequenceIndex");
        this.protoServiceId = Objects.requireNonNull(builder.protoServiceId, "protoServiceId");
        this.identifyStrategy = Objects.requireNonNull(builder.identifyStrategy, "identifyStrategy");

        this.simulateNetworkDelay = builder.simulateNetworkDelay;
        this.defaultBody = builder.defaultBody;
        this.originalEndpoint = builder.originalEndpoint;
        this.forwardedEndpoint = builder.forwardedEndpoint;
        this.networkDelay = builder.networkDelay;
        this.defaultMockResponseId = builder.defaultMockResponseId;
        this.invokeAddress = builder.invokeAddress;
        this.defaultResponseName = builder.defaultResponseName;
        this.responseRules = builder.responseRules == null ? List.of() : List.copyOf(builder.responseRules);
        this.mockOnFailure = builder.mockOnFailure;
        this.automaticForward = builder.automaticForward;
        this.noEnabledMockResponse = builder.noEnabledMockResponse;
        this.mockResponses = Optional.ofNullable(builder.mockResponses).orElseGet(List::of);
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public GrpcMethodIdentifier getMethodIdentifier() {
        return methodIdentifier;
    }

    public String getProtoServiceId() {
        return protoServiceId;
    }

    public GrpcResponseStrategy getResponseStrategy() {
        return responseStrategy;
    }

    public GrpcMethodStatus getStatus() {
        return status;
    }


    public List<GrpcMockResponse> getMockResponses() {
        return Optional.ofNullable(mockResponses)
                .map(List::copyOf)
                .orElseGet(List::of);
    }

    public Optional<String> getInvokeAddress() {
        return Optional.ofNullable(invokeAddress);
    }

    public Optional<String> getDefaultBody() {
        return Optional.ofNullable(defaultBody);
    }

    public HttpMethod getHttpMethod() {
        return httpMethod;
    }

    public GrpcVersion getGrpcVersion() {
        return grpcVersion;
    }

    public Integer getCurrentResponseSequenceIndex() {
        return currentResponseSequenceIndex;
    }

    public Optional<String> getForwardedEndpoint() {
        return Optional.ofNullable(forwardedEndpoint);
    }

    public Optional<String> getOriginalEndpoint() {
        return Optional.ofNullable(originalEndpoint);
    }

    public Optional<Boolean> getSimulateNetworkDelay() {
        return Optional.ofNullable(simulateNetworkDelay);
    }

    public Optional<Long> getNetworkDelay() {
        return Optional.ofNullable(networkDelay);
    }

    public Optional<Boolean> getNoEnabledMockResponse() {
        return Optional.ofNullable(noEnabledMockResponse);
    }

    public List<ResponseRule> getResponseRules() {
        return responseRules == null ? List.of() : responseRules;
    }

    public Optional<String> getDefaultResponseName() {
        return Optional.ofNullable(defaultResponseName);
    }

    public Optional<Boolean> getMockOnFailure() {
        return Optional.ofNullable(mockOnFailure);
    }

    public GrpcMethodIdentifyStrategy getIdentifyStrategy() {
        return identifyStrategy;
    }

    public Optional<String> getDefaultMockResponseId() {
        return Optional.ofNullable(defaultMockResponseId);
    }

    public Optional<Boolean> getAutomaticForward() {
        return Optional.ofNullable(automaticForward);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        GrpcMethod that = (GrpcMethod) o;
        return automaticForward == that.automaticForward && Objects.equals(id, that.id)
                && Objects.equals(name, that.name)
                && Objects.equals(methodIdentifier, that.methodIdentifier) && responseStrategy == that.responseStrategy
                && status == that.status && httpMethod == that.httpMethod && grpcVersion == that.grpcVersion
                && Objects.equals(defaultBody, that.defaultBody) && Objects.equals(currentResponseSequenceIndex, that.currentResponseSequenceIndex)
                && Objects.equals(forwardedEndpoint, that.forwardedEndpoint) && Objects.equals(originalEndpoint, that.originalEndpoint)
                && Objects.equals(simulateNetworkDelay, that.simulateNetworkDelay) && Objects.equals(networkDelay, that.networkDelay)
                && Objects.equals(defaultMockResponseId, that.defaultMockResponseId) && Objects.equals(protoServiceId, that.protoServiceId)
                && Objects.equals(mockOnFailure, that.mockOnFailure) && identifyStrategy == that.identifyStrategy
                && Objects.equals(mockResponses, that.mockResponses) && Objects.equals(invokeAddress, that.invokeAddress)
                && Objects.equals(defaultResponseName, that.defaultResponseName) && Objects.equals(responseRules, that.responseRules);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name, methodIdentifier, responseStrategy, status, httpMethod,
                grpcVersion, defaultBody, currentResponseSequenceIndex, forwardedEndpoint, originalEndpoint,
                simulateNetworkDelay, networkDelay, defaultMockResponseId, protoServiceId, mockOnFailure, identifyStrategy,
                mockResponses, invokeAddress, defaultResponseName, responseRules, automaticForward);
    }

    @Override
    public String toString() {
        return "GrpcMethod{" +
                "id='" + id + '\'' +
                ", name='" + name + '\'' +
                ", methodIdentifier=" + methodIdentifier +
                ", responseStrategy=" + responseStrategy +
                ", status=" + status +
                ", httpMethod=" + httpMethod +
                ", grpcVersion=" + grpcVersion +
                ", defaultBody='" + defaultBody + '\'' +
                ", currentResponseSequenceIndex=" + currentResponseSequenceIndex +
                ", forwardedEndpoint='" + forwardedEndpoint + '\'' +
                ", originalEndpoint='" + originalEndpoint + '\'' +
                ", simulateNetworkDelay=" + simulateNetworkDelay +
                ", networkDelay=" + networkDelay +
                ", defaultMockResponseId='" + defaultMockResponseId + '\'' +
                ", protoServiceId='" + protoServiceId + '\'' +
                ", mockOnFailure=" + mockOnFailure +
                ", identifyStrategy=" + identifyStrategy +
                ", mockResponses=" + mockResponses +
                ", invokeAddress='" + invokeAddress + '\'' +
                ", defaultResponseName='" + defaultResponseName + '\'' +
                ", automaticForward=" + automaticForward +
                '}';
    }

    public static Builder builder() {
        return new Builder();
    }

    public Builder toBuilder() {
        return builder()
                .id(id)
                .automaticForward(automaticForward)
                .mockOnFailure(mockOnFailure)
                .protoServiceId(protoServiceId)
                .simulateNetworkDelay(simulateNetworkDelay)
                .identifyStrategy(identifyStrategy)
                .currentResponseSequenceIndex(currentResponseSequenceIndex)
                .defaultBody(defaultBody)
                .defaultResponseName(defaultResponseName)
                .responseRules(responseRules)
                .noEnabledMockResponse(noEnabledMockResponse)
                .defaultMockResponseId(defaultMockResponseId)
                .name(name)
                .methodIdentifier(methodIdentifier)
                .responseStrategy(responseStrategy)
                .invokeAddress(invokeAddress)
                .grpcVersion(grpcVersion)
                .forwardedEndpoint(forwardedEndpoint)
                .mockResponses(Optional.ofNullable(mockResponses)
                        .map(responses -> responses.stream()
                                .map(GrpcMockResponse::toBuilder)
                                .map(GrpcMockResponse.Builder::build)
                                .collect(Collectors.toList()))
                        .orElse(null))
                .originalEndpoint(originalEndpoint)
                .status(status)
                .httpMethod(httpMethod)
                .networkDelay(networkDelay);
    }

    @JsonPOJOBuilder(withPrefix = "")
    public static final class Builder {
        private String id;
        private String name;
        private GrpcMethodIdentifier methodIdentifier;
        private GrpcResponseStrategy responseStrategy;
        private GrpcMethodStatus status;
        private HttpMethod httpMethod;
        private GrpcVersion grpcVersion;
        private String defaultBody;
        private Integer currentResponseSequenceIndex;
        private String forwardedEndpoint;
        private String originalEndpoint;
        private Boolean simulateNetworkDelay;
        private Long networkDelay;
        private String defaultMockResponseId;
        private String protoServiceId;
        private Boolean mockOnFailure;
        private GrpcMethodIdentifyStrategy identifyStrategy;
        private List<GrpcMockResponse> mockResponses;
        private String invokeAddress;
        private List<ResponseRule> responseRules;
        private String defaultResponseName;
        private Boolean noEnabledMockResponse;
        private Boolean automaticForward;

        private Builder() {
        }

        public Builder id(final String id) {
            this.id = id;
            return this;
        }

        public Builder name(final String name) {
            this.name = name;
            return this;
        }

        public Builder methodIdentifier(final GrpcMethodIdentifier methodIdentifier) {
            this.methodIdentifier = methodIdentifier;
            return this;
        }

        public Builder responseStrategy(final GrpcResponseStrategy responseStrategy) {
            this.responseStrategy = responseStrategy;
            return this;
        }

        public Builder status(final GrpcMethodStatus status) {
            this.status = status;
            return this;
        }

        public Builder httpMethod(final HttpMethod httpMethod) {
            this.httpMethod = httpMethod;
            return this;
        }

        public Builder grpcVersion(final GrpcVersion grpcVersion) {
            this.grpcVersion = grpcVersion;
            return this;
        }

        public Builder defaultBody(final String defaultBody) {
            this.defaultBody = defaultBody;
            return this;
        }

        public Builder currentResponseSequenceIndex(final Integer currentResponseSequenceIndex) {
            this.currentResponseSequenceIndex = currentResponseSequenceIndex;
            return this;
        }

        public Builder forwardedEndpoint(final String forwardedEndpoint) {
            this.forwardedEndpoint = forwardedEndpoint;
            return this;
        }

        public Builder originalEndpoint(final String originalEndpoint) {
            this.originalEndpoint = originalEndpoint;
            return this;
        }

        public Builder simulateNetworkDelay(final Boolean simulateNetworkDelay) {
            this.simulateNetworkDelay = simulateNetworkDelay;
            return this;
        }

        public Builder networkDelay(final Long networkDelay) {
            this.networkDelay = networkDelay;
            return this;
        }

        public Builder defaultMockResponseId(final String defaultMockResponseId) {
            this.defaultMockResponseId = defaultMockResponseId;
            return this;
        }

        public Builder protoServiceId(final String protoServiceId) {
            this.protoServiceId = protoServiceId;
            return this;
        }

        public Builder mockOnFailure(final Boolean mockOnFailure) {
            this.mockOnFailure = mockOnFailure;
            return this;
        }

        public Builder identifyStrategy(final GrpcMethodIdentifyStrategy identifyStrategy) {
            this.identifyStrategy = identifyStrategy;
            return this;
        }

        public Builder mockResponses(final List<GrpcMockResponse> mockResponses) {
            this.mockResponses = mockResponses;
            return this;
        }

        public Builder invokeAddress(final String invokeAddress) {
            this.invokeAddress = invokeAddress;
            return this;
        }

        public Builder noEnabledMockResponse(final Boolean noEnabledMockResponse) {
            this.noEnabledMockResponse = noEnabledMockResponse;
            return this;
        }

        public Builder responseRules(final List<ResponseRule> responseRules) {
            this.responseRules = responseRules;
            return this;
        }

        public Builder defaultResponseName(final String defaultResponseName) {
            this.defaultResponseName = defaultResponseName;
            return this;
        }

        public Builder automaticForward(final Boolean automaticForward) {
            this.automaticForward = automaticForward;
            return this;
        }

        public GrpcMethod build() {
            return new GrpcMethod(this);
        }
    }
}
