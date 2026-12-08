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

package com.castlemock.model.mock.grpc.domain;

import com.castlemock.model.core.callback.MockCallback;
import com.castlemock.model.core.http.HttpContentEncoding;
import com.castlemock.model.core.http.HttpHeader;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonPOJOBuilder;

import javax.xml.bind.annotation.XmlAccessType;
import javax.xml.bind.annotation.XmlAccessorType;
import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlElementWrapper;
import javax.xml.bind.annotation.XmlRootElement;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
@XmlRootElement
@XmlAccessorType(XmlAccessType.NONE)
@JsonDeserialize(builder = GrpcMockResponse.Builder.class)
public class GrpcMockResponse {

    @XmlElement
    private final String id;

    @XmlElement
    private final String name;

    @XmlElement
    private final String body;

    @XmlElement
    private final String methodId;

    @XmlElement
    private final GrpcMockResponseStatus status;

    @XmlElement
    private final Integer statusCode;

    @XmlElement
    private final Boolean usingExpressions;

    @XmlElement
    private final Boolean usingAdvancedTemplate;

    @XmlElementWrapper(name = "httpHeaders")
    @XmlElement(name = "httpHeader")
    private final List<HttpHeader> httpHeaders;
    @XmlElementWrapper(name = "callbacks")
    @XmlElement(name = "callback")
    private final List<MockCallback> callbacks;

    @XmlElementWrapper(name = "contentEncodings")
    @XmlElement(name = "contentEncoding")
    private final List<HttpContentEncoding> contentEncodings;

    @XmlElementWrapper(name = "jsonPathExpressions")
    @XmlElement(name = "jsonPathExpression")
    private final List<GrpcJsonPathExpression> jsonPathExpressions;

    private GrpcMockResponse(final Builder builder){
        this.id = Objects.requireNonNull(builder.id, "id");
        this.name = Objects.requireNonNull(builder.name, "name");
        this.body = Objects.requireNonNull(builder.body, "body");
        this.methodId = Objects.requireNonNull(builder.methodId, "methodId");
        this.status = Objects.requireNonNull(builder.status, "status");
        this.statusCode = Objects.requireNonNull(builder.statusCode, "statusCode");
        this.usingExpressions = builder.usingExpressions;
        this.usingAdvancedTemplate = builder.usingAdvancedTemplate;
        this.httpHeaders = Optional.ofNullable(builder.httpHeaders).orElseGet(List::of);
        this.callbacks = Optional.ofNullable(builder.callbacks).orElseGet(List::of);
        this.contentEncodings = Optional.ofNullable(builder.contentEncodings).orElseGet(List::of);
        this.jsonPathExpressions = Optional.ofNullable(builder.jsonPathExpressions).orElseGet(List::of);
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getBody() {
        return body;
    }

    public String getMethodId() {
        return methodId;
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


    public List<HttpContentEncoding> getContentEncodings() {
        return Optional.ofNullable(contentEncodings)
                .map(List::copyOf)
                .orElseGet(List::of);
    }


    public List<GrpcJsonPathExpression> getJsonPathExpressions() {
        return Optional.ofNullable(jsonPathExpressions)
                .map(List::copyOf)
                .orElseGet(List::of);
    }

    public Builder toBuilder() {
        return builder()
                .id(id)
                .name(name)
                .body(body)
                .methodId(methodId)
                .status(status)
                .statusCode(statusCode)
                .usingExpressions(usingExpressions)
                .usingAdvancedTemplate(usingAdvancedTemplate)
                .httpHeaders(Optional.ofNullable(httpHeaders)
                        .map(headers -> headers
                                .stream()
                                .map(HttpHeader::toBuilder)
                                .map(HttpHeader.Builder::build)
                                .collect(Collectors.toList()))
                        .orElse(null))
                .callbacks(callbacks)
                .contentEncodings(Optional.ofNullable(contentEncodings)
                        .map(ArrayList::new)
                        .orElse(null))
                .jsonPathExpressions(Optional.ofNullable(jsonPathExpressions)
                        .map(expressions -> expressions
                                .stream()
                                .map(GrpcJsonPathExpression::toBuilder)
                                .map(GrpcJsonPathExpression.Builder::build)
                                .collect(Collectors.toList()))
                        .orElse(null));
    }

    public static Builder builder() {
        return new Builder();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        GrpcMockResponse that = (GrpcMockResponse) o;
        return usingExpressions == that.usingExpressions && Objects.equals(usingAdvancedTemplate, that.usingAdvancedTemplate) && Objects.equals(id, that.id)
                && Objects.equals(name, that.name) && Objects.equals(body, that.body)
                && Objects.equals(methodId, that.methodId) && status == that.status
                && Objects.equals(statusCode, that.statusCode) && Objects.equals(httpHeaders, that.httpHeaders) && Objects.equals(callbacks, that.callbacks)
                && Objects.equals(contentEncodings, that.contentEncodings) && Objects.equals(jsonPathExpressions, that.jsonPathExpressions);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name, body, methodId, status, statusCode,
                usingExpressions, usingAdvancedTemplate, httpHeaders, callbacks, contentEncodings, jsonPathExpressions);
    }

    @Override
    public String toString() {
        return "GrpcMockResponse{" +
                "id='" + id + '\'' +
                ", name='" + name + '\'' +
                ", body='" + body + '\'' +
                ", methodId='" + methodId + '\'' +
                ", status=" + status +
                ", statusCode=" + statusCode +
                ", usingExpressions=" + usingExpressions +
                ", usingAdvancedTemplate=" + usingAdvancedTemplate +
                ", httpHeaders=" + httpHeaders +
                ", callbacks=" + callbacks +
                ", contentEncodings=" + contentEncodings +
                ", jsonPathExpressions=" + jsonPathExpressions +
                '}';
    }

    @JsonPOJOBuilder(withPrefix = "")
    public static final class Builder {
        private String id;
        private String name;
        private String body;
        private String methodId;
        private GrpcMockResponseStatus status;
        private Integer statusCode;
        private Boolean usingExpressions;
        private Boolean usingAdvancedTemplate;
        private List<HttpHeader> httpHeaders;
        private List<MockCallback> callbacks;
        private List<HttpContentEncoding> contentEncodings;
        private List<GrpcJsonPathExpression> jsonPathExpressions;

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

        public Builder body(final String body) {
            this.body = body;
            return this;
        }

        public Builder methodId(final String methodId) {
            this.methodId = methodId;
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

        public Builder httpHeaders(final List<HttpHeader> httpHeaders) {
            this.httpHeaders = httpHeaders;
            return this;
        }

        public Builder callbacks(final List<MockCallback> callbacks) {
            this.callbacks = callbacks;
            return this;
        }

        public Builder contentEncodings(final List<HttpContentEncoding> contentEncodings) {
            this.contentEncodings = contentEncodings;
            return this;
        }

        public Builder jsonPathExpressions(final List<GrpcJsonPathExpression> jsonPathExpressions) {
            this.jsonPathExpressions = jsonPathExpressions;
            return this;
        }

        public GrpcMockResponse build() {
            return new GrpcMockResponse(this);
        }
    }
}
