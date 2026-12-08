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

package com.castlemock.service.mock.grpc.project.input;

import com.castlemock.model.core.Input;
import com.castlemock.model.mock.grpc.domain.GrpcMockResponseStatus;

import java.util.Objects;

/**
 * @author Karl Dahlgren
 * @since 1.52
 */
public final class UpdateGrpcMockResponseStatusInput implements Input {

    private final String projectId;
    private final String protoServiceId;
    private final String methodId;
    private final String mockResponseId;
    private final GrpcMockResponseStatus mockResponseStatus;

    public UpdateGrpcMockResponseStatusInput(final Builder builder) {
        this.projectId = Objects.requireNonNull(builder.projectId, "projectId");
        this.protoServiceId = Objects.requireNonNull(builder.protoServiceId, "protoServiceId");
        this.methodId = Objects.requireNonNull(builder.methodId, "methodId");
        this.mockResponseId = Objects.requireNonNull(builder.mockResponseId, "mockResponseId");
        this.mockResponseStatus = Objects.requireNonNull(builder.mockResponseStatus, "mockResponseStatus");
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

    public String getMockResponseId() {
        return mockResponseId;
    }

    public GrpcMockResponseStatus getMockResponseStatus() {
        return mockResponseStatus;
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        final UpdateGrpcMockResponseStatusInput that = (UpdateGrpcMockResponseStatusInput) o;
        return Objects.equals(projectId, that.projectId)
                && Objects.equals(protoServiceId, that.protoServiceId)
                && Objects.equals(methodId, that.methodId)
                && Objects.equals(mockResponseId, that.mockResponseId)
                && Objects.equals(mockResponseStatus, that.mockResponseStatus);
    }

    @Override
    public int hashCode() {
        return Objects.hash(projectId, protoServiceId, methodId, mockResponseId, mockResponseStatus);
    }

    @Override
    public String toString() {
        return "UpdateGrpcMockResponseStatusInput{"
                + "projectId=" + projectId
                + ", protoServiceId=" + protoServiceId
                + ", methodId=" + methodId
                + ", mockResponseId=" + mockResponseId
                + ", mockResponseStatus=" + mockResponseStatus
                + '}';
    }

    public static Builder builder(){
        return new Builder();
    }

    public static class Builder {
        private String projectId;
        private String protoServiceId;
        private String methodId;
        private String mockResponseId;
        private GrpcMockResponseStatus mockResponseStatus;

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

        public Builder mockResponseId(final String mockResponseId){
            this.mockResponseId = mockResponseId;
            return this;
        }

        public Builder mockResponseStatus(final GrpcMockResponseStatus mockResponseStatus){
            this.mockResponseStatus = mockResponseStatus;
            return this;
        }

        public UpdateGrpcMockResponseStatusInput build(){
            return new UpdateGrpcMockResponseStatusInput(this);
        }
    }
}
