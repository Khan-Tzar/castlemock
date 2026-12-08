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
import com.castlemock.model.mock.grpc.domain.GrpcMethodStatus;

import java.util.Objects;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
public final class UpdateGrpcMethodsStatusInput implements Input {

    private final String projectId;
    private final String protoServiceId;
    private final String methodId;
    private final GrpcMethodStatus methodStatus;

    public UpdateGrpcMethodsStatusInput(final Builder builder) {
        this.projectId = Objects.requireNonNull(builder.projectId, "projectId");
        this.protoServiceId = Objects.requireNonNull(builder.protoServiceId, "protoServiceId");
        this.methodId = Objects.requireNonNull(builder.methodId, "methodId");
        this.methodStatus = Objects.requireNonNull(builder.methodStatus, "methodStatus");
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

    public GrpcMethodStatus getMethodStatus() {
        return methodStatus;
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        final UpdateGrpcMethodsStatusInput that = (UpdateGrpcMethodsStatusInput) o;
        return Objects.equals(projectId, that.projectId)
                && Objects.equals(protoServiceId, that.protoServiceId)
                && Objects.equals(methodId, that.methodId)
                && Objects.equals(methodStatus, that.methodStatus);
    }

    @Override
    public int hashCode() {
        return Objects.hash(projectId, protoServiceId, methodId, methodStatus);
    }

    @Override
    public String toString() {
        return "UpdateGrpcMethodsStatusInput{"
                + "projectId=" + projectId
                + ", protoServiceId=" + protoServiceId
                + ", methodId=" + methodId
                + ", methodStatus=" + methodStatus
                + '}';
    }

    public static Builder builder(){
        return new Builder();
    }

    public static class Builder {
        private String projectId;
        private String protoServiceId;
        private String methodId;
        private GrpcMethodStatus methodStatus;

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

        public Builder methodStatus(final GrpcMethodStatus methodStatus){
            this.methodStatus = methodStatus;
            return this;
        }

        public UpdateGrpcMethodsStatusInput build(){
            return new UpdateGrpcMethodsStatusInput(this);
        }
    }
}
