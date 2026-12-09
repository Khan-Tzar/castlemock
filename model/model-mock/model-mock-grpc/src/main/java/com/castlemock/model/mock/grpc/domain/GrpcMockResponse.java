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
import com.castlemock.model.core.http.HttpHeader;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonPOJOBuilder;

import javax.xml.bind.annotation.XmlAccessType;
import javax.xml.bind.annotation.XmlAccessorType;
import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlElementWrapper;
import javax.xml.bind.annotation.XmlRootElement;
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

    @XmlElement
    private final String statusMessage;

    @XmlElementWrapper(name = "httpHeaders")
    @XmlElement(name = "httpHeader")
    private final List<HttpHeader> httpHeaders;
    @XmlElementWrapper(name = "callbacks")
    @XmlElement(name = "callback")
    private final List<MockCallback> callbacks;

    @XmlElementWrapper(name = "jsonPathExpressions")
    @XmlElement(name = "jsonPathExpression")
    private final List<GrpcJsonPathExpression> jsonPathExpressions;

    @XmlElementWrapper(name = "metadataQueries")
    @XmlElement(name = "metadataQuery")
    private final List<GrpcMetadataQuery> metadataQueries;

    private GrpcMockResponse(final Builder builder){
        this.id = Objects.requireNonNull(builder.id, "id");
        this.name = Objects.requireNonNull(builder.name, "name");
        this.body = Objects.requireNonNull(builder.body, "body");
        this.methodId = Objects.requireNonNull(builder.methodId, "methodId");
        this.status = Objects.requireNonNull(builder.status, "status");
        this.statusCode = Objects.requireNonNull(builder.statusCode, "statusCode");
        this.usingExpressions = builder.usingExpressions;
        this.usingAdvancedTemplate = builder.usingAdvancedTemplate;
        // An export writes a missing text as an empty one: both are "no message"
        this.statusMessage = builder.statusMessage == null || builder.statusMessage.isEmpty() ? null : builder.statusMessage;
        this.httpHeaders = Optional.ofNullable(builder.httpHeaders).orElseGet(List::of);
        this.callbacks = Optional.ofNullable(builder.callbacks).orElseGet(List::of);
        this.jsonPathExpressions = Optional.ofNullable(builder.jsonPathExpressions).orElseGet(List::of);
        this.metadataQueries = Optional.ofNullable(builder.metadataQueries).orElseGet(List::of);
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
                .statusMessage(statusMessage)
                .httpHeaders(Optional.ofNullable(httpHeaders)
                        .map(headers -> headers
                                .stream()
                                .map(HttpHeader::toBuilder)
                                .map(HttpHeader.Builder::build)
                                .collect(Collectors.toList()))
                        .orElse(null))
                .callbacks(callbacks)
                .jsonPathExpressions(Optional.ofNullable(jsonPathExpressions)
                        .map(expressions -> expressions
                                .stream()
                                .map(GrpcJsonPathExpression::toBuilder)
                                .map(GrpcJsonPathExpression.Builder::build)
                                .collect(Collectors.toList()))
                        .orElse(null))
                .metadataQueries(Optional.ofNullable(metadataQueries)
                        .map(expressions -> expressions
                                .stream()
                                .map(GrpcMetadataQuery::toBuilder)
                                .map(GrpcMetadataQuery.Builder::build)
                                .collect(Collectors.toList()))
                        .orElse(null));
    }

    public static Builder builder() {
        return new Builder();
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        final GrpcMockResponse that = (GrpcMockResponse) o;
        return Objects.equals(id, that.id)
                && Objects.equals(name, that.name)
                && Objects.equals(body, that.body)
                && Objects.equals(methodId, that.methodId)
                && Objects.equals(status, that.status)
                && Objects.equals(statusCode, that.statusCode)
                && Objects.equals(usingExpressions, that.usingExpressions)
                && Objects.equals(usingAdvancedTemplate, that.usingAdvancedTemplate)
                && Objects.equals(statusMessage, that.statusMessage)
                && Objects.equals(httpHeaders, that.httpHeaders)
                && Objects.equals(callbacks, that.callbacks)
                && Objects.equals(jsonPathExpressions, that.jsonPathExpressions)
                && Objects.equals(metadataQueries, that.metadataQueries);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name, body, methodId, status, statusCode, usingExpressions, usingAdvancedTemplate, statusMessage, httpHeaders, callbacks, jsonPathExpressions, metadataQueries);
    }

    @Override
    public String toString() {
        return "GrpcMockResponse{"
                + "id=" + id
                + ", name=" + name
                + ", body=" + body
                + ", methodId=" + methodId
                + ", status=" + status
                + ", statusCode=" + statusCode
                + ", usingExpressions=" + usingExpressions
                + ", usingAdvancedTemplate=" + usingAdvancedTemplate
                + ", statusMessage=" + statusMessage
                + ", httpHeaders=" + httpHeaders
                + ", callbacks=" + callbacks
                + ", jsonPathExpressions=" + jsonPathExpressions
                + ", metadataQueries=" + metadataQueries
                + '}';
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
        private String statusMessage;
        private List<HttpHeader> httpHeaders;
        private List<MockCallback> callbacks;
        private List<GrpcJsonPathExpression> jsonPathExpressions;
        private List<GrpcMetadataQuery> metadataQueries;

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

        public GrpcMockResponse build() {
            return new GrpcMockResponse(this);
        }
    }
}
