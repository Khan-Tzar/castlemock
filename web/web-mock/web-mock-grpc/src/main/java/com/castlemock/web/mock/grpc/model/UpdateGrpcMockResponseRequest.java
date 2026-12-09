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

package com.castlemock.web.mock.grpc.model;

import com.castlemock.model.core.callback.MockCallback;
import com.castlemock.model.core.http.HttpHeader;
import com.castlemock.model.mock.grpc.domain.GrpcMockResponseStatus;
import com.castlemock.model.mock.grpc.domain.GrpcJsonPathExpression;
import com.castlemock.model.mock.grpc.domain.GrpcMetadataQuery;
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

/**
 * @author Karl Dahlgren
 * @since 1.52
 */

@XmlAccessorType(XmlAccessType.NONE)
@JsonDeserialize(builder = UpdateGrpcMockResponseRequest.Builder.class)
@XmlRootElement
public class UpdateGrpcMockResponseRequest {

    private final String name;
    private final String body;
    private final GrpcMockResponseStatus status;
    private final Integer statusCode;
    private final Boolean usingExpressions;
    private final Boolean usingAdvancedTemplate;
    private final String statusMessage;
    private final List<HttpHeader> httpHeaders;
    private final List<MockCallback> callbacks;
    private final List<GrpcJsonPathExpression> jsonPathExpressions;
    private final List<GrpcMetadataQuery> metadataQueries;

    private UpdateGrpcMockResponseRequest(final Builder builder){
        this.name = Objects.requireNonNull(builder.name, "name");
        this.body = Objects.requireNonNull(builder.body, "body");
        this.status = Objects.requireNonNull(builder.status, "status");
        this.statusCode = Objects.requireNonNull(builder.statusCode, "statusCode");
        this.usingExpressions = builder.usingExpressions;
        this.usingAdvancedTemplate = builder.usingAdvancedTemplate;
        this.statusMessage = builder.statusMessage;
        this.httpHeaders = Optional.ofNullable(builder.httpHeaders).orElseGet(List::of);
        this.callbacks = builder.callbacks;
        this.jsonPathExpressions = Optional.ofNullable(builder.jsonPathExpressions).orElseGet(List::of);
        this.metadataQueries = Optional.ofNullable(builder.metadataQueries).orElseGet(List::of);
    }

    @XmlElement
    public String getName() {
        return name;
    }

    @XmlElement
    public String getBody() {
        return body;
    }

    @XmlElement
    public GrpcMockResponseStatus getStatus() {
        return status;
    }

    @XmlElement
    public Integer getStatusCode() {
        return statusCode;
    }

    @XmlElement
    public Optional<Boolean> getUsingExpressions() {
        return Optional.ofNullable(usingExpressions);
    }

    @XmlElement
    public Optional<Boolean> getUsingAdvancedTemplate() {
        return Optional.ofNullable(usingAdvancedTemplate);
    }

    public Optional<String> getStatusMessage() {
        return Optional.ofNullable(statusMessage);
    }

    @XmlElementWrapper(name = "httpHeaders")
    @XmlElement(name = "httpHeader")
    public List<HttpHeader> getHttpHeaders() {
        return Optional.ofNullable(httpHeaders)
                .map(List::copyOf)
                .orElseGet(List::of);
    }

    @XmlElementWrapper(name = "callbacks")
    @XmlElement(name = "callback")
    public Optional<List<MockCallback>> getCallbacks() {
        return Optional.ofNullable(callbacks)
                .map(List::copyOf);
    }

    @XmlElementWrapper(name = "jsonPathExpressions")
    @XmlElement(name = "jsonPathExpression")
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


    public static Builder builder() {
        return new Builder();
    }

    @JsonPOJOBuilder(withPrefix = "")
    public static final class Builder {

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

        private Builder() {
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

        public UpdateGrpcMockResponseRequest build() {
            return new UpdateGrpcMockResponseRequest(this);
        }
    }
}
