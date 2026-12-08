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
import com.castlemock.model.core.http.HttpMethod;
import com.castlemock.model.mock.grpc.domain.GrpcMethodIdentifier;
import com.castlemock.model.mock.grpc.domain.GrpcVersion;

import java.util.Objects;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
public final class IdentifyGrpcMethodInput implements Input {

    private final String projectId;
    private final GrpcMethodIdentifier methodIdentifier;
    private final String uri;
    private final HttpMethod httpMethod;
    private final GrpcVersion type;

    private IdentifyGrpcMethodInput(final Builder builder) {
        this.projectId = Objects.requireNonNull(builder.projectId);
        this.methodIdentifier = Objects.requireNonNull(builder.methodIdentifier);
        this.uri = Objects.requireNonNull(builder.uri);
        this.httpMethod = Objects.requireNonNull(builder.httpMethod);
        this.type = Objects.requireNonNull(builder.type);
    }

    public String getProjectId() {
        return projectId;
    }

    public GrpcMethodIdentifier getMethodIdentifier() {
        return methodIdentifier;
    }

    public String getUri() {
        return uri;
    }

    public HttpMethod getHttpMethod() {
        return httpMethod;
    }

    public GrpcVersion getType() {
        return type;
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        final IdentifyGrpcMethodInput that = (IdentifyGrpcMethodInput) o;
        return Objects.equals(projectId, that.projectId) && Objects.equals(methodIdentifier, that.methodIdentifier) &&
                Objects.equals(uri, that.uri) && httpMethod == that.httpMethod && type == that.type;
    }

    @Override
    public int hashCode() {
        return Objects.hash(projectId, methodIdentifier, uri, httpMethod, type);
    }

    @Override
    public String toString() {
        return "IdentifyGrpcMethodInput{" +
                "projectId='" + projectId + '\'' +
                ", methodIdentifier=" + methodIdentifier +
                ", uri='" + uri + '\'' +
                ", httpMethod=" + httpMethod +
                ", type=" + type +
                '}';
    }

    public static Builder builder(){
        return new Builder();
    }

    public static class Builder {

        private String projectId;
        private GrpcMethodIdentifier methodIdentifier;
        private String uri;
        private HttpMethod httpMethod;
        private GrpcVersion type;

        private Builder(){

        }

        public Builder projectId(final String projectId){
            this.projectId = projectId;
            return this;
        }

        public Builder methodIdentifier(final GrpcMethodIdentifier methodIdentifier){
            this.methodIdentifier = methodIdentifier;
            return this;
        }

        public Builder uri(final String uri){
            this.uri = uri;
            return this;
        }

        public Builder httpMethod(final HttpMethod httpMethod){
            this.httpMethod = httpMethod;
            return this;
        }

        public Builder type(final GrpcVersion type){
            this.type = type;
            return this;
        }

        public IdentifyGrpcMethodInput build(){
            return new IdentifyGrpcMethodInput(this);
        }
    }

}
