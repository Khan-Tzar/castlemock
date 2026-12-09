/*
 * Copyright 2024 Karl Dahlgren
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

package com.castlemock.repository.grpc.file.project.model;

import com.castlemock.repository.core.file.rule.ResponseRuleFile;
import java.util.List;
import javax.xml.bind.annotation.XmlElementWrapper;
import com.castlemock.model.core.Saveable;
import com.castlemock.model.mock.grpc.domain.GrpcMethodStatus;
import com.castlemock.model.mock.grpc.domain.GrpcResponseStrategy;

import javax.xml.bind.annotation.XmlAccessType;
import javax.xml.bind.annotation.XmlAccessorType;
import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlRootElement;
import java.util.Objects;

@XmlRootElement(name = "grpcMethod")
@XmlAccessorType(XmlAccessType.NONE)
public class GrpcMethodFile implements Saveable<String> {

    @XmlElement
    private String id;
    @XmlElement
    private String name;
    @XmlElement
    private String protoServiceId;
    @XmlElement
    private GrpcResponseStrategy responseStrategy;
    @XmlElement
    private String identifier;
    @XmlElement
    private GrpcMethodStatus status;
    @XmlElement
    private String defaultBody;
    @XmlElement
    private Integer currentResponseSequenceIndex;
    @XmlElement
    private String forwardedEndpoint;

    @XmlElement
    private String outputType;

    @XmlElement
    private String inputType;
    @XmlElement
    private String defaultMockResponseId;
    @XmlElement
    private Boolean simulateNetworkDelay;
    @XmlElement
    private Long networkDelay;
    @XmlElement
    private Boolean mockOnFailure;
    @XmlElement
    private Boolean automaticForward;

    @XmlElement
    private Boolean serverStreaming;

    @XmlElement
    private Boolean clientStreaming;
    @XmlElementWrapper(name = "responseRules")
    @XmlElement(name = "responseRule")
    private List<ResponseRuleFile> responseRules;

    private GrpcMethodFile() {

    }

    private GrpcMethodFile(final Builder builder) {
        this.id = Objects.requireNonNull(builder.id, "id");
        this.name = Objects.requireNonNull(builder.name, "name");
        this.responseStrategy = Objects.requireNonNull(builder.responseStrategy, "responseStrategy");
        this.status = Objects.requireNonNull(builder.status, "status");
        this.currentResponseSequenceIndex = Objects.requireNonNull(builder.currentResponseSequenceIndex, "currentResponseSequenceIndex");
        this.protoServiceId = Objects.requireNonNull(builder.protoServiceId, "protoServiceId");

        this.mockOnFailure = builder.mockOnFailure;
        this.automaticForward = builder.automaticForward;
        this.serverStreaming = builder.serverStreaming;
        this.clientStreaming = builder.clientStreaming;
        this.responseRules = builder.responseRules;
        this.simulateNetworkDelay = builder.simulateNetworkDelay;
        this.defaultBody = builder.defaultBody;
        this.forwardedEndpoint = builder.forwardedEndpoint;
        this.outputType = builder.outputType;
        this.inputType = builder.inputType;
        this.networkDelay = builder.networkDelay;
        this.defaultMockResponseId = builder.defaultMockResponseId;
    }

    @Override
    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getIdentifier() {
        return identifier;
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

    public String getDefaultBody() {
        return defaultBody;
    }

    public Integer getCurrentResponseSequenceIndex() {
        return currentResponseSequenceIndex;
    }

    public String getForwardedEndpoint() {
        return forwardedEndpoint;
    }

    public String getOutputType() {
        return outputType;
    }

    public String getInputType() {
        return inputType;
    }

    public Boolean getSimulateNetworkDelay() {
        return simulateNetworkDelay;
    }

    public Long getNetworkDelay() {
        return networkDelay;
    }

    public Boolean getMockOnFailure() {
        return mockOnFailure;
    }

    public String getDefaultMockResponseId() {
        return defaultMockResponseId;
    }

    public Boolean getAutomaticForward() {
        return automaticForward;
    }

    public Boolean getServerStreaming() {
        return serverStreaming;
    }

    public Boolean getClientStreaming() {
        return clientStreaming;
    }

    public List<ResponseRuleFile> getResponseRules() {
        return responseRules;
    }

    public static Builder builder() {
        return new Builder();
    }


    public static final class Builder {
        private String id;
        private String name;
        private String protoServiceId;
        private GrpcResponseStrategy responseStrategy;
        private GrpcMethodStatus status;
        private String defaultBody;
        private Integer currentResponseSequenceIndex;
        private String forwardedEndpoint;
        private String outputType;
        private String inputType;
        private String defaultMockResponseId;
        private Boolean simulateNetworkDelay;
        private Long networkDelay;
        private Boolean mockOnFailure;
        private List<ResponseRuleFile> responseRules;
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

        public Builder protoServiceId(final String protoServiceId) {
            this.protoServiceId = protoServiceId;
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

        public Builder defaultMockResponseId(final String defaultMockResponseId) {
            this.defaultMockResponseId = defaultMockResponseId;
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

        public Builder mockOnFailure(final Boolean mockOnFailure) {
            this.mockOnFailure = mockOnFailure;
            return this;
        }

        public Builder responseRules(final List<ResponseRuleFile> responseRules) {
            this.responseRules = responseRules;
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

        public GrpcMethodFile build() {
            return new GrpcMethodFile(this);
        }
    }
}