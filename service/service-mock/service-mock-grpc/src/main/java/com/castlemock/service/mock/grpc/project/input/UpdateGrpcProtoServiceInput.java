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
public final class UpdateGrpcProtoServiceInput implements Input {

    private final String projectId;
    private final String protoServiceId;
    private final String uri;

    public UpdateGrpcProtoServiceInput(final Builder builder) {
        this.projectId = Objects.requireNonNull(builder.projectId, "projectId");
        this.protoServiceId = Objects.requireNonNull(builder.protoServiceId, "protoServiceId");
        this.uri = Objects.requireNonNull(builder.uri, "uri");
    }

    public String getProjectId() {
        return projectId;
    }

    public String getProtoServiceId() {
        return protoServiceId;
    }

    public String getUri() {
        return uri;
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        final UpdateGrpcProtoServiceInput that = (UpdateGrpcProtoServiceInput) o;
        return Objects.equals(projectId, that.projectId)
                && Objects.equals(protoServiceId, that.protoServiceId)
                && Objects.equals(uri, that.uri);
    }

    @Override
    public int hashCode() {
        return Objects.hash(projectId, protoServiceId, uri);
    }

    @Override
    public String toString() {
        return "UpdateGrpcProtoServiceInput{"
                + "projectId=" + projectId
                + ", protoServiceId=" + protoServiceId
                + ", uri=" + uri
                + '}';
    }

    public static Builder builder(){
        return new Builder();
    }

    public static class Builder {
        private String projectId;
        private String protoServiceId;
        private String uri;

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

        public Builder uri(final String uri){
            this.uri = uri;
            return this;
        }

        public UpdateGrpcProtoServiceInput build(){
            return new UpdateGrpcProtoServiceInput(this);
        }
    }
}
