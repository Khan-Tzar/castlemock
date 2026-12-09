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

import com.castlemock.model.core.callback.MockCallback;
import com.castlemock.model.core.Input;
import com.castlemock.model.core.http.HttpHeader;
import com.castlemock.model.mock.grpc.domain.GrpcMockResponseStatus;
import com.castlemock.model.mock.grpc.domain.GrpcJsonPathExpression;
import com.castlemock.model.mock.grpc.domain.GrpcMetadataQuery;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
public final class CreateGrpcMockResponseInput implements Input {

    private final String projectId;
    private final String protoServiceId;
    private final String methodId;
    private final String name;
    private final GrpcMockResponseStatus status;

    private final String body;
    private final Integer statusCode;
    private final List<HttpHeader> httpHeaders;
    private final List<MockCallback> callbacks;
    private final List<GrpcJsonPathExpression> jsonPathExpressions;
    private final List<GrpcMetadataQuery> metadataQueries;

    private final Boolean usingExpressions;
    private final Boolean usingAdvancedTemplate;
    private final String statusMessage;


    private CreateGrpcMockResponseInput(final Builder builder) {
        this.projectId = Objects.requireNonNull(builder.projectId, "projectId");
        this.protoServiceId = Objects.requireNonNull(builder.protoServiceId, "protoServiceId");
        this.methodId = Objects.requireNonNull(builder.methodId, "methodId");
        this.name = Objects.requireNonNull(builder.name,"name");
        this.status = Objects.requireNonNull(builder.status, "status");
        this.statusCode = Objects.requireNonNull(builder.statusCode, "statusCode");
        this.httpHeaders = builder.httpHeaders;
        this.callbacks = builder.callbacks;
        this.jsonPathExpressions = builder.jsonPathExpressions;
        this.metadataQueries = builder.metadataQueries;
        this.body = builder.body;
        this.usingExpressions = builder.usingExpressions;
        this.usingAdvancedTemplate = builder.usingAdvancedTemplate;
        this.statusMessage = builder.statusMessage;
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

    public String getName() {
        return name;
    }

    public GrpcMockResponseStatus getStatus() {
        return status;
    }

    public Optional<String> getBody() {
        return Optional.ofNullable(body);
    }

    public Integer getStatusCode() {
        return statusCode;
    }

    public Optional<Boolean> getUsingExpressions() {
        return Optional.ofNullable(usingExpressions);
    }

    public Optional<Boolean> getUsingAdvancedTemplate() {
        return Optional.ofNullable(usingAdvancedTemplate);
    }

    public Optional<String> getStatusMessage() {
        return Optional.ofNullable(statusMessage);
    }

    public List<HttpHeader> getHttpHeaders() {
        return Optional.ofNullable(httpHeaders)
                .map(List::copyOf)
                .orElseGet(List::of);
    }

    public List<MockCallback> getCallbacks() {
        return Optional.ofNullable(callbacks)
                .map(List::copyOf)
                .orElseGet(List::of);
    }

    public List<GrpcJsonPathExpression> getJsonPathExpressions() {
        return Optional.ofNullable(jsonPathExpressions)
                .map(List::copyOf)
                .orElseGet(List::of);
    }

    public List<GrpcMetadataQuery> getMetadataQueries() {
        return Optional.ofNullable(metadataQueries)
                .map(List::copyOf)
                .orElseGet(List::of);
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        final CreateGrpcMockResponseInput that = (CreateGrpcMockResponseInput) o;
        return Objects.equals(projectId, that.projectId)
                && Objects.equals(protoServiceId, that.protoServiceId)
                && Objects.equals(methodId, that.methodId)
                && Objects.equals(name, that.name)
                && Objects.equals(status, that.status)
                && Objects.equals(body, that.body)
                && Objects.equals(statusCode, that.statusCode)
                && Objects.equals(httpHeaders, that.httpHeaders)
                && Objects.equals(callbacks, that.callbacks)
                && Objects.equals(jsonPathExpressions, that.jsonPathExpressions)
                && Objects.equals(usingExpressions, that.usingExpressions)
                && Objects.equals(usingAdvancedTemplate, that.usingAdvancedTemplate)
                && Objects.equals(statusMessage, that.statusMessage);
    }

    @Override
    public int hashCode() {
        return Objects.hash(projectId, protoServiceId, methodId, name, status, body, statusCode, httpHeaders, callbacks, jsonPathExpressions, usingExpressions, usingAdvancedTemplate, statusMessage);
    }

    @Override
    public String toString() {
        return "CreateGrpcMockResponseInput{"
                + "projectId=" + projectId
                + ", protoServiceId=" + protoServiceId
                + ", methodId=" + methodId
                + ", name=" + name
                + ", status=" + status
                + ", body=" + body
                + ", statusCode=" + statusCode
                + ", httpHeaders=" + httpHeaders
                + ", callbacks=" + callbacks
                + ", jsonPathExpressions=" + jsonPathExpressions
                + ", usingExpressions=" + usingExpressions
                + ", usingAdvancedTemplate=" + usingAdvancedTemplate
                + ", statusMessage=" + statusMessage
                + '}';
    }

    public static Builder builder(){
        return new Builder();
    }

    public static class Builder {
        private String projectId;
        private String protoServiceId;
        private String methodId;
        private String name;
        private String body;
        private GrpcMockResponseStatus status;
        private Integer statusCode;
        private Boolean usingExpressions;
        private Boolean usingAdvancedTemplate;
        private String statusMessage;
        private List<HttpHeader> httpHeaders;
        private List<MockCallback> callbacks;
        private List<GrpcJsonPathExpression> jsonPathExpressions;
        private List<GrpcMetadataQuery> metadataQueries;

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

        public Builder name(final String name) {
            this.name = name;
            return this;
        }

        public Builder body(final String body) {
            this.body = body;
            return this;
        }

        public Builder status(final GrpcMockResponseStatus status) {
            this.status = status;
            return this;
        }

        public Builder statusCode(final Integer statusCode) {
            this.statusCode = statusCode;
            return this;
        }

        public Builder usingExpressions(final Boolean usingExpressions) {
            this.usingExpressions = usingExpressions;
            return this;
        }

        public Builder usingAdvancedTemplate(final Boolean usingAdvancedTemplate) {
            this.usingAdvancedTemplate = usingAdvancedTemplate;
            return this;
        }

        public Builder statusMessage(final String statusMessage) {
            this.statusMessage = statusMessage;
            return this;
        }

        public Builder httpHeaders(final List<HttpHeader> httpHeaders) {
            this.httpHeaders = httpHeaders;
            return this;
        }

        public Builder callbacks(final List<MockCallback> callbacks) {
            this.callbacks = callbacks;
            return this;
        }

        public Builder jsonPathExpressions(final List<GrpcJsonPathExpression> jsonPathExpressions) {
            this.jsonPathExpressions = jsonPathExpressions;
            return this;
        }

        public Builder metadataQueries(final List<GrpcMetadataQuery> metadataQueries) {
            this.metadataQueries = metadataQueries;
            return this;
        }

        public CreateGrpcMockResponseInput build(){
            return new CreateGrpcMockResponseInput(this);
        }
    }

}
