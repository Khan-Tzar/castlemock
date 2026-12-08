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

import java.util.Objects;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
public final class UpdateCurrentGrpcMockResponseSequenceIndexInput implements Input {

    private final String projectId;
    private final String protoServiceId;
    private final String methodId;
    private final Integer currentResponseSequenceIndex;

    public UpdateCurrentGrpcMockResponseSequenceIndexInput(final Builder builder) {
        this.projectId = Objects.requireNonNull(builder.projectId, "projectId");
        this.protoServiceId = Objects.requireNonNull(builder.protoServiceId, "protoServiceId");
        this.methodId = Objects.requireNonNull(builder.methodId, "methodId");
        this.currentResponseSequenceIndex = Objects.requireNonNull(builder.currentResponseSequenceIndex, "currentResponseSequenceIndex");
    }

    public String getMethodId() {
        return methodId;
    }

    public Integer getCurrentResponseSequenceIndex() {
        return currentResponseSequenceIndex;
    }

    public String getProjectId() {
        return projectId;
    }

    public String getProtoServiceId() {
        return protoServiceId;
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        final UpdateCurrentGrpcMockResponseSequenceIndexInput that = (UpdateCurrentGrpcMockResponseSequenceIndexInput) o;
        return Objects.equals(projectId, that.projectId)
                && Objects.equals(protoServiceId, that.protoServiceId)
                && Objects.equals(methodId, that.methodId)
                && Objects.equals(currentResponseSequenceIndex, that.currentResponseSequenceIndex);
    }

    @Override
    public int hashCode() {
        return Objects.hash(projectId, protoServiceId, methodId, currentResponseSequenceIndex);
    }

    @Override
    public String toString() {
        return "UpdateCurrentGrpcMockResponseSequenceIndexInput{"
                + "projectId=" + projectId
                + ", protoServiceId=" + protoServiceId
                + ", methodId=" + methodId
                + ", currentResponseSequenceIndex=" + currentResponseSequenceIndex
                + '}';
    }

    public static Builder builder(){
        return new Builder();
    }

    public static class Builder {
        private String projectId;
        private String protoServiceId;
        private String methodId;
        private Integer currentResponseSequenceIndex;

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

        public Builder currentResponseSequenceIndex(final Integer currentResponseSequenceIndex){
            this.currentResponseSequenceIndex = currentResponseSequenceIndex;
            return this;
        }

        public UpdateCurrentGrpcMockResponseSequenceIndexInput build(){
            return new UpdateCurrentGrpcMockResponseSequenceIndexInput(this);
        }
    }
}
