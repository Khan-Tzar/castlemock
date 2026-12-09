/*
 * Copyright 2024 Karl Dahlgren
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

package com.castlemock.repository.grpc.file.project.model;

import com.castlemock.repository.core.file.http.model.MockCallbackFile;
import com.castlemock.model.core.Saveable;
import com.castlemock.model.mock.grpc.domain.GrpcMockResponseStatus;
import com.castlemock.repository.core.file.http.model.HttpHeaderFile;

import javax.xml.bind.annotation.XmlAccessType;
import javax.xml.bind.annotation.XmlAccessorType;
import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlElementWrapper;
import javax.xml.bind.annotation.XmlRootElement;
import javax.xml.bind.annotation.XmlSeeAlso;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@XmlRootElement(name = "grpcMockResponse")
@XmlAccessorType(XmlAccessType.NONE)
@XmlSeeAlso({HttpHeaderFile.class, GrpcJsonPathExpressionFile.class})
public class GrpcMockResponseFile implements Saveable<String> {

    @XmlElement
    private String id;
    @XmlElement
    private String name;
    @XmlElement
    private String body;
    @XmlElement
    private String methodId;
    @XmlElement
    private GrpcMockResponseStatus status;
    @XmlElement
    private Integer statusCode;
    @XmlElement
    private Boolean usingExpressions;

    @XmlElement
    private Boolean usingAdvancedTemplate;

    @XmlElement
    private String statusMessage;
    @XmlElementWrapper(name = "httpHeaders")
    @XmlElement(name = "httpHeader")
    private List<HttpHeaderFile> httpHeaders;
    @XmlElementWrapper(name = "callbacks")
    @XmlElement(name = "callback")
    private List<MockCallbackFile> callbacks;
    @XmlElementWrapper(name = "jsonPathExpressions")
    @XmlElement(name = "jsonPathExpression")
    private List<GrpcJsonPathExpressionFile> jsonPathExpressions;

    @XmlElementWrapper(name = "metadataQueries")
    @XmlElement(name = "metadataQuery")
    private List<GrpcMetadataQueryFile> metadataQueries;

    private GrpcMockResponseFile() {

    }

    private GrpcMockResponseFile(final Builder builder) {
        this.id = Objects.requireNonNull(builder.id, "id");
        this.name = Objects.requireNonNull(builder.name, "name");
        this.body = Objects.requireNonNull(builder.body, "body");
        this.methodId = Objects.requireNonNull(builder.methodId, "methodId");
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

    @Override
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

    public Boolean getUsingExpressions() {
        return usingExpressions;
    }

    public Boolean getUsingAdvancedTemplate() {
        return usingAdvancedTemplate;
    }

    public String getStatusMessage() {
        return statusMessage;
    }

    public List<HttpHeaderFile> getHttpHeaders() {
        return httpHeaders;
    }

    public List<MockCallbackFile> getCallbacks() {
        return Optional.ofNullable(callbacks)
                .map(List::copyOf)
                .orElseGet(List::of);
    }

    public List<GrpcJsonPathExpressionFile> getJsonPathExpressions() {
        return jsonPathExpressions;
    }

    public List<GrpcMetadataQueryFile> getMetadataQueries() {
        return metadataQueries;
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        final GrpcMockResponseFile that = (GrpcMockResponseFile) o;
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

    public static Builder builder() {
        return new Builder();
    }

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
        private List<HttpHeaderFile> httpHeaders;
        private List<MockCallbackFile> callbacks;
        private List<GrpcJsonPathExpressionFile> jsonPathExpressions;
        private List<GrpcMetadataQueryFile> metadataQueries;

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

        public Builder httpHeaders(final List<HttpHeaderFile> httpHeaders) {
            this.httpHeaders = httpHeaders;
            return this;
        }

        public Builder callbacks(final List<MockCallbackFile> callbacks) {
            this.callbacks = callbacks;
            return this;
        }

        public Builder jsonPathExpressions(final List<GrpcJsonPathExpressionFile> jsonPathExpressions) {
            this.jsonPathExpressions = jsonPathExpressions;
            return this;
        }

        public Builder metadataQueries(final List<GrpcMetadataQueryFile> metadataQueries) {
            this.metadataQueries = metadataQueries;
            return this;
        }

        public GrpcMockResponseFile build() {
            return new GrpcMockResponseFile(this);
        }
    }
}