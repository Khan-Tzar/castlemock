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
 * @since 1.52
 */
public final class UpdateGrpcMockResponseInput implements Input {

    private final String projectId;
    private final String protoServiceId;
    private final String methodId;
    private final String mockResponseId;
    private final String name;
    private final String body;
    private final GrpcMockResponseStatus status;
    private final Integer statusCode;
    private final List<HttpHeader> httpHeaders;
    private final List<MockCallback> callbacks;
    private final List<GrpcJsonPathExpression> jsonPathExpressions;
    private final List<GrpcMetadataQuery> metadataQueries;
    private final Boolean usingExpressions;
    private final Boolean usingAdvancedTemplate;
    private final String statusMessage;


    public UpdateGrpcMockResponseInput(final Builder builder) {
        this.projectId = Objects.requireNonNull(builder.projectId, "projectId");
        this.protoServiceId = Objects.requireNonNull(builder.protoServiceId, "protoServiceId");
        this.methodId = Objects.requireNonNull(builder.methodId, "methodId");
        this.mockResponseId = Objects.requireNonNull(builder.mockResponseId, "mockResponseId");
        this.name = Objects.requireNonNull(builder.name, "name");
        this.body = Objects.requireNonNull(builder.body, "body");
        this.status = Objects.requireNonNull(builder.status, "status");
        this.statusCode = Objects.requireNonNull(builder.statusCode, "statusCode");
        this.usingExpressions = builder.usingExpressions;
        this.usingAdvancedTemplate = builder.usingAdvancedTemplate;
        this.statusMessage = builder.statusMessage;
        this.httpHeaders = Optional.ofNullable(builder.httpHeaders)
                .orElseGet(List::of);
        this.callbacks = builder.callbacks;
        this.jsonPathExpressions = Optional.ofNullable(builder.jsonPathExpressions)
                .orElseGet(List::of);
        this.metadataQueries = Optional.ofNullable(builder.metadataQueries)
                .orElseGet(List::of);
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

    public String getName() {
        return name;
    }

    public String getBody() {
        return body;
    }

    public GrpcMockResponseStatus getStatus() {
        return status;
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
        return List.copyOf(httpHeaders);
    }

    public Optional<List<MockCallback>> getCallbacks() {
        return Optional.ofNullable(callbacks)
                .map(List::copyOf);
    }

    public List<GrpcJsonPathExpression> getJsonPathExpressions() {
        return List.copyOf(jsonPathExpressions);
    }

    public List<GrpcMetadataQuery> getMetadataQueries() {
        return List.copyOf(metadataQueries);
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        final UpdateGrpcMockResponseInput that = (UpdateGrpcMockResponseInput) o;
        return Objects.equals(projectId, that.projectId)
                && Objects.equals(protoServiceId, that.protoServiceId)
                && Objects.equals(methodId, that.methodId)
                && Objects.equals(mockResponseId, that.mockResponseId)
                && Objects.equals(name, that.name)
                && Objects.equals(body, that.body)
                && Objects.equals(status, that.status)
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
        return Objects.hash(projectId, protoServiceId, methodId, mockResponseId, name, body, status, statusCode, httpHeaders, callbacks, jsonPathExpressions, usingExpressions, usingAdvancedTemplate, statusMessage);
    }

    @Override
    public String toString() {
        return "UpdateGrpcMockResponseInput{"
                + "projectId=" + projectId
                + ", protoServiceId=" + protoServiceId
                + ", methodId=" + methodId
                + ", mockResponseId=" + mockResponseId
                + ", name=" + name
                + ", body=" + body
                + ", status=" + status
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
        private String mockResponseId;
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

        public Builder mockResponseId(final String mockResponseId){
            this.mockResponseId = mockResponseId;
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

        public UpdateGrpcMockResponseInput build(){
            return new UpdateGrpcMockResponseInput(this);
        }
    }
}
