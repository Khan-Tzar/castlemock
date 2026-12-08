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

package com.castlemock.service.mock.grpc.project.input;

import com.castlemock.model.core.Input;
import com.castlemock.model.mock.grpc.domain.GrpcMethodIdentifyStrategy;
import com.castlemock.model.mock.grpc.domain.GrpcMethodStatus;
import com.castlemock.model.mock.grpc.domain.GrpcResponseStrategy;

import java.util.Objects;
import java.util.Optional;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
public final class UpdateGrpcMethodInput implements Input {

    private final String projectId;
    private final String protoServiceId;
    private final String methodId;
    private final GrpcResponseStrategy responseStrategy;
    private final GrpcMethodStatus status;
    private final String forwardedEndpoint;
    private final Boolean simulateNetworkDelay;
    private final Long networkDelay;
    private final String defaultMockResponseId;
    private final Boolean mockOnFailure;
    private final GrpcMethodIdentifyStrategy identifyStrategy;
    private final Boolean automaticForward;

    public UpdateGrpcMethodInput(final Builder builder) {
        this.projectId = Objects.requireNonNull(builder.projectId, "projectId");
        this.protoServiceId = Objects.requireNonNull(builder.protoServiceId, "protoServiceId");
        this.methodId = Objects.requireNonNull(builder.methodId, "methodId");
        this.responseStrategy = Objects.requireNonNull(builder.responseStrategy, "responseStrategy");
        this.status = Objects.requireNonNull(builder.status, "status");
        this.identifyStrategy = Objects.requireNonNull(builder.identifyStrategy, "identifyStrategy");

        this.automaticForward = builder.automaticForward;
        this.simulateNetworkDelay = builder.simulateNetworkDelay;
        this.defaultMockResponseId = builder.defaultMockResponseId;
        this.networkDelay = builder.networkDelay;
        this.forwardedEndpoint = builder.forwardedEndpoint;
        this.mockOnFailure = builder.mockOnFailure;
    }

    public String getProjectId() {
        return projectId;
    }

    public String getProtoServiceId() {
        return protoServiceId;
    }

    public String getMethodId() {
        return methodId;
    }

    public GrpcResponseStrategy getResponseStrategy() {
        return responseStrategy;
    }

    public GrpcMethodStatus getStatus() {
        return status;
    }

    public Optional<String> getForwardedEndpoint() {
        return Optional.ofNullable(forwardedEndpoint);
    }

    public Optional<Boolean> getSimulateNetworkDelay() {
        return Optional.ofNullable(simulateNetworkDelay);
    }

    public Optional<Long> getNetworkDelay() {
        return Optional.ofNullable(networkDelay);
    }

    public Optional<String> getDefaultMockResponseId() {
        return Optional.ofNullable(defaultMockResponseId);
    }

    public Optional<Boolean> getMockOnFailure() {
        return Optional.ofNullable(mockOnFailure);
    }

    public GrpcMethodIdentifyStrategy getIdentifyStrategy() {
        return identifyStrategy;
    }

    public Optional<Boolean> getAutomaticForward() {
        return Optional.ofNullable(automaticForward);
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        final UpdateGrpcMethodInput that = (UpdateGrpcMethodInput) o;
        return Objects.equals(projectId, that.projectId) && Objects.equals(protoServiceId, that.protoServiceId) &&
                Objects.equals(methodId, that.methodId) && responseStrategy == that.responseStrategy && status == that.status &&
                Objects.equals(forwardedEndpoint, that.forwardedEndpoint) && Objects.equals(simulateNetworkDelay, that.simulateNetworkDelay) &&
                Objects.equals(networkDelay, that.networkDelay) && Objects.equals(defaultMockResponseId, that.defaultMockResponseId) &&
                Objects.equals(mockOnFailure, that.mockOnFailure) && identifyStrategy == that.identifyStrategy && Objects.equals(automaticForward, that.automaticForward);
    }

    @Override
    public int hashCode() {
        return Objects.hash(projectId, protoServiceId, methodId, responseStrategy, status, forwardedEndpoint,
                simulateNetworkDelay, networkDelay, defaultMockResponseId, mockOnFailure, identifyStrategy, automaticForward);
    }

    @Override
    public String toString() {
        return "UpdateGrpcMethodInput{" +
                "projectId='" + projectId + '\'' +
                ", protoServiceId='" + protoServiceId + '\'' +
                ", methodId='" + methodId + '\'' +
                ", responseStrategy=" + responseStrategy +
                ", status=" + status +
                ", forwardedEndpoint='" + forwardedEndpoint + '\'' +
                ", simulateNetworkDelay=" + simulateNetworkDelay +
                ", networkDelay=" + networkDelay +
                ", defaultMockResponseId='" + defaultMockResponseId + '\'' +
                ", mockOnFailure=" + mockOnFailure +
                ", identifyStrategy=" + identifyStrategy +
                ", automaticForward=" + automaticForward +
                '}';
    }

    public static Builder builder(){
        return new Builder();
    }

    public static class Builder {
        private String projectId;
        private String protoServiceId;
        private String methodId;
        private GrpcResponseStrategy responseStrategy;
        private GrpcMethodStatus status;
        private String forwardedEndpoint;
        private Boolean simulateNetworkDelay;
        private Long networkDelay;
        private String defaultMockResponseId;
        private Boolean mockOnFailure;
        private GrpcMethodIdentifyStrategy identifyStrategy;
        private Boolean automaticForward;

        private Builder(){

        }

        public Builder projectId(final String projectId){
            this.projectId = projectId;
            return this;
        }

        public Builder protoServiceId(final String protoServiceId){
            this.protoServiceId = protoServiceId;
            return this;
        }

        public Builder methodId(final String methodId){
            this.methodId = methodId;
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

        public Builder forwardedEndpoint(final String forwardedEndpoint) {
            this.forwardedEndpoint = forwardedEndpoint;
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

        public Builder mockOnFailure(final Boolean mockOnFailure) {
            this.mockOnFailure = mockOnFailure;
            return this;
        }

        public Builder identifyStrategy(final GrpcMethodIdentifyStrategy identifyStrategy) {
            this.identifyStrategy = identifyStrategy;
            return this;
        }

        public Builder automaticForward(final Boolean automaticForward) {
            this.automaticForward = automaticForward;
            return this;
        }

        public UpdateGrpcMethodInput build(){
            return new UpdateGrpcMethodInput(this);
        }
    }
}
