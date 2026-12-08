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
    private final GrpcResponseStrategy responseStrategy;

    @XmlElement
    private final GrpcMethodStatus status;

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
    private final String outputType;

    @XmlElement
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private final String inputType;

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

    @XmlElementWrapper(name = "mockResponses")
    @XmlElement(name = "mockResponse")
    private final List<GrpcMockResponse> mockResponses;

    @XmlElement
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private final String defaultResponseName;

    /** The responses by test data, see {@link ResponseRule} */
    @XmlElementWrapper(name = "responseRules")
    @XmlElement(name = "responseRule")
    private final List<ResponseRule> responseRules;

    @XmlElement
    private final Boolean automaticForward;

    @XmlElement
    private final Boolean serverStreaming;

    @XmlElement
    private final Boolean clientStreaming;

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
        this.responseStrategy = Objects.requireNonNull(builder.responseStrategy, "responseStrategy");
        this.status = Objects.requireNonNull(builder.status, "status");
        this.currentResponseSequenceIndex = Objects.requireNonNull(builder.currentResponseSequenceIndex, "currentResponseSequenceIndex");
        this.protoServiceId = Objects.requireNonNull(builder.protoServiceId, "protoServiceId");

        this.simulateNetworkDelay = builder.simulateNetworkDelay;
        this.defaultBody = builder.defaultBody;
        this.forwardedEndpoint = builder.forwardedEndpoint;
        this.outputType = builder.outputType;
        this.inputType = builder.inputType;
        this.networkDelay = builder.networkDelay;
        this.defaultMockResponseId = builder.defaultMockResponseId;
        this.defaultResponseName = builder.defaultResponseName;
        this.responseRules = builder.responseRules == null ? List.of() : List.copyOf(builder.responseRules);
        this.mockOnFailure = builder.mockOnFailure;
        this.automaticForward = builder.automaticForward;
        this.serverStreaming = builder.serverStreaming;
        this.clientStreaming = builder.clientStreaming;
        this.noEnabledMockResponse = builder.noEnabledMockResponse;
        this.mockResponses = Optional.ofNullable(builder.mockResponses).orElseGet(List::of);
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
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

    public Optional<String> getDefaultBody() {
        return Optional.ofNullable(defaultBody);
    }

    public Integer getCurrentResponseSequenceIndex() {
        return currentResponseSequenceIndex;
    }

    public Optional<String> getForwardedEndpoint() {
        return Optional.ofNullable(forwardedEndpoint);
    }

    public Optional<String> getOutputType() {
        return Optional.ofNullable(outputType);
    }

    public Optional<String> getInputType() {
        return Optional.ofNullable(inputType);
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

    public Optional<String> getDefaultMockResponseId() {
        return Optional.ofNullable(defaultMockResponseId);
    }

    public Optional<Boolean> getAutomaticForward() {
        return Optional.ofNullable(automaticForward);
    }

    public Optional<Boolean> getServerStreaming() {
        return Optional.ofNullable(serverStreaming);
    }

    public Optional<Boolean> getClientStreaming() {
        return Optional.ofNullable(clientStreaming);
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        final GrpcMethod that = (GrpcMethod) o;
        return Objects.equals(id, that.id)
                && Objects.equals(name, that.name)
                && Objects.equals(responseStrategy, that.responseStrategy)
                && Objects.equals(status, that.status)
                && Objects.equals(defaultBody, that.defaultBody)
                && Objects.equals(currentResponseSequenceIndex, that.currentResponseSequenceIndex)
                && Objects.equals(forwardedEndpoint, that.forwardedEndpoint)
                && Objects.equals(outputType, that.outputType)
                && Objects.equals(inputType, that.inputType)
                && Objects.equals(simulateNetworkDelay, that.simulateNetworkDelay)
                && Objects.equals(networkDelay, that.networkDelay)
                && Objects.equals(defaultMockResponseId, that.defaultMockResponseId)
                && Objects.equals(protoServiceId, that.protoServiceId)
                && Objects.equals(mockOnFailure, that.mockOnFailure)
                && Objects.equals(mockResponses, that.mockResponses)
                && Objects.equals(defaultResponseName, that.defaultResponseName)
                && Objects.equals(responseRules, that.responseRules)
                && Objects.equals(automaticForward, that.automaticForward)
                && Objects.equals(serverStreaming, that.serverStreaming)
                && Objects.equals(clientStreaming, that.clientStreaming)
                && Objects.equals(noEnabledMockResponse, that.noEnabledMockResponse);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name, responseStrategy, status, defaultBody, currentResponseSequenceIndex, forwardedEndpoint, outputType, inputType, simulateNetworkDelay, networkDelay, defaultMockResponseId, protoServiceId, mockOnFailure, mockResponses, defaultResponseName, responseRules, automaticForward, serverStreaming, clientStreaming, noEnabledMockResponse);
    }

    @Override
    public String toString() {
        return "GrpcMethod{"
                + "id=" + id
                + ", name=" + name
                + ", responseStrategy=" + responseStrategy
                + ", status=" + status
                + ", defaultBody=" + defaultBody
                + ", currentResponseSequenceIndex=" + currentResponseSequenceIndex
                + ", forwardedEndpoint=" + forwardedEndpoint
                + ", outputType=" + outputType
                + ", inputType=" + inputType
                + ", simulateNetworkDelay=" + simulateNetworkDelay
                + ", networkDelay=" + networkDelay
                + ", defaultMockResponseId=" + defaultMockResponseId
                + ", protoServiceId=" + protoServiceId
                + ", mockOnFailure=" + mockOnFailure
                + ", mockResponses=" + mockResponses
                + ", defaultResponseName=" + defaultResponseName
                + ", responseRules=" + responseRules
                + ", automaticForward=" + automaticForward
                + ", serverStreaming=" + serverStreaming
                + ", clientStreaming=" + clientStreaming
                + ", noEnabledMockResponse=" + noEnabledMockResponse
                + '}';
    }

    public static Builder builder() {
        return new Builder();
    }

    public Builder toBuilder() {
        return builder()
                .id(id)
                .automaticForward(automaticForward)
                .serverStreaming(serverStreaming)
                .clientStreaming(clientStreaming)
                .mockOnFailure(mockOnFailure)
                .protoServiceId(protoServiceId)
                .simulateNetworkDelay(simulateNetworkDelay)
                .currentResponseSequenceIndex(currentResponseSequenceIndex)
                .defaultBody(defaultBody)
                .defaultResponseName(defaultResponseName)
                .responseRules(responseRules)
                .noEnabledMockResponse(noEnabledMockResponse)
                .defaultMockResponseId(defaultMockResponseId)
                .name(name)
                .responseStrategy(responseStrategy)
                .forwardedEndpoint(forwardedEndpoint)
                .outputType(outputType)
                .inputType(inputType)
                .mockResponses(Optional.ofNullable(mockResponses)
                        .map(responses -> responses.stream()
                                .map(GrpcMockResponse::toBuilder)
                                .map(GrpcMockResponse.Builder::build)
                                .collect(Collectors.toList()))
                        .orElse(null))
                .status(status)
                .networkDelay(networkDelay);
    }

    @JsonPOJOBuilder(withPrefix = "")
    public static final class Builder {
        private String id;
        private String name;
        private GrpcResponseStrategy responseStrategy;
        private GrpcMethodStatus status;
        private String defaultBody;
        private Integer currentResponseSequenceIndex;
        private String forwardedEndpoint;
        private String outputType;
        private String inputType;
        private Boolean simulateNetworkDelay;
        private Long networkDelay;
        private String defaultMockResponseId;
        private String protoServiceId;
        private Boolean mockOnFailure;
        private List<GrpcMockResponse> mockResponses;
        private List<ResponseRule> responseRules;
        private String defaultResponseName;
        private Boolean noEnabledMockResponse;
        private Boolean automaticForward;
        private Boolean serverStreaming;
        private Boolean clientStreaming;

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

        public Builder responseStrategy(final GrpcResponseStrategy responseStrategy) {
            this.responseStrategy = responseStrategy;
            return this;
        }

        public Builder status(final GrpcMethodStatus status) {
            this.status = status;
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

        public Builder outputType(final String outputType) {
            this.outputType = outputType;
            return this;
        }

        public Builder inputType(final String inputType) {
            this.inputType = inputType;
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

        public Builder mockResponses(final List<GrpcMockResponse> mockResponses) {
            this.mockResponses = mockResponses;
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

        public Builder serverStreaming(final Boolean serverStreaming) {
            this.serverStreaming = serverStreaming;
            return this;
        }

        public Builder clientStreaming(final Boolean clientStreaming) {
            this.clientStreaming = clientStreaming;
            return this;
        }

        public GrpcMethod build() {
            return new GrpcMethod(this);
        }
    }
}
