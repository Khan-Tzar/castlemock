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
import com.castlemock.model.core.http.HttpMethod;
import com.castlemock.model.mock.grpc.domain.GrpcMethodIdentifyStrategy;
import com.castlemock.model.mock.grpc.domain.GrpcMethodStatus;
import com.castlemock.model.mock.grpc.domain.GrpcResponseStrategy;
import com.castlemock.model.mock.grpc.domain.GrpcVersion;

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
    private GrpcMethodIdentifierFile methodIdentifier;
    @XmlElement
    private GrpcMethodStatus status;
    @XmlElement
    private HttpMethod httpMethod;
    @XmlElement
    private GrpcVersion grpcVersion;
    @XmlElement
    private String defaultBody;
    @XmlElement
    private Integer currentResponseSequenceIndex;
    @XmlElement
    private String forwardedEndpoint;
    @XmlElement
    private String originalEndpoint;
    @XmlElement
    private String defaultMockResponseId;
    @XmlElement
    private Boolean simulateNetworkDelay;
    @XmlElement
    private Long networkDelay;
    @XmlElement
    private Boolean mockOnFailure;
    @XmlElement
    private GrpcMethodIdentifyStrategy identifyStrategy;
    @XmlElement
    private Boolean automaticForward;
    @XmlElementWrapper(name = "responseRules")
    @XmlElement(name = "responseRule")
    private List<ResponseRuleFile> responseRules;

    private GrpcMethodFile() {

    }

    private GrpcMethodFile(final Builder builder) {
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

        this.mockOnFailure = builder.mockOnFailure;
        this.automaticForward = builder.automaticForward;
        this.responseRules = builder.responseRules;
        this.simulateNetworkDelay = builder.simulateNetworkDelay;
        this.defaultBody = builder.defaultBody;
        this.originalEndpoint = builder.originalEndpoint;
        this.forwardedEndpoint = builder.forwardedEndpoint;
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

    public GrpcMethodIdentifierFile getMethodIdentifier() {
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

    public HttpMethod getHttpMethod() {
        return httpMethod;
    }

    public GrpcVersion getGrpcVersion() {
        return grpcVersion;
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

    public String getOriginalEndpoint() {
        return originalEndpoint;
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

    public GrpcMethodIdentifyStrategy getIdentifyStrategy() {
        return identifyStrategy;
    }

    public String getDefaultMockResponseId() {
        return defaultMockResponseId;
    }

    public Boolean getAutomaticForward() {
        return automaticForward;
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
        private GrpcMethodIdentifierFile methodIdentifier;
        private GrpcMethodStatus status;
        private HttpMethod httpMethod;
        private GrpcVersion grpcVersion;
        private String defaultBody;
        private Integer currentResponseSequenceIndex;
        private String forwardedEndpoint;
        private String originalEndpoint;
        private String defaultMockResponseId;
        private Boolean simulateNetworkDelay;
        private Long networkDelay;
        private Boolean mockOnFailure;
        private GrpcMethodIdentifyStrategy identifyStrategy;
        private List<ResponseRuleFile> responseRules;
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

        public Builder protoServiceId(final String protoServiceId) {
            this.protoServiceId = protoServiceId;
            return this;
        }

        public Builder responseStrategy(final GrpcResponseStrategy responseStrategy) {
            this.responseStrategy = responseStrategy;
            return this;
        }

        public Builder methodIdentifier(final GrpcMethodIdentifierFile methodIdentifier) {
            this.methodIdentifier = methodIdentifier;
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

        public Builder identifyStrategy(final GrpcMethodIdentifyStrategy identifyStrategy) {
            this.identifyStrategy = identifyStrategy;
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

        public GrpcMethodFile build() {
            return new GrpcMethodFile(this);
        }
    }
}