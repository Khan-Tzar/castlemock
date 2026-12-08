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

import com.castlemock.model.core.http.HttpHeader;
import com.castlemock.model.core.http.HttpMethod;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonPOJOBuilder;

import javax.xml.bind.annotation.XmlAccessType;
import javax.xml.bind.annotation.XmlAccessorType;
import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlElementWrapper;
import javax.xml.bind.annotation.XmlRootElement;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
@XmlRootElement
@XmlAccessorType(XmlAccessType.NONE)
@JsonDeserialize(builder = GrpcRequest.Builder.class)
public class GrpcRequest {

    @XmlElement
    private final String body;

    @XmlElement
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private final String envelope;

    @XmlElement
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private final String contentType;

    @XmlElement
    private final String uri;

    @XmlElement
    private final HttpMethod httpMethod;

    @XmlElement
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private final String methodName;

    @XmlElement
    private final GrpcVersion grpcVersion;

    @XmlElementWrapper(name = "httpHeaders")
    @XmlElement(name = "httpHeader")
    private final Set<HttpHeader> httpHeaders;

    @XmlElement
    private final GrpcMethodIdentifier methodIdentifier;

    private GrpcRequest(final Builder builder){
        this.body = Objects.requireNonNull(builder.body, "body");
        this.envelope = builder.envelope;
        this.contentType = builder.contentType;
        this.uri = Objects.requireNonNull(builder.uri, "uri");
        this.httpMethod = Objects.requireNonNull(builder.httpMethod, "httpMethod");
        this.methodName = builder.methodName;
        this.grpcVersion = Objects.requireNonNull(builder.grpcVersion, "grpcVersion");
        this.httpHeaders = Optional.ofNullable(builder.httpHeaders).orElseGet(Set::of);
        this.methodIdentifier = Objects.requireNonNull(builder.methodIdentifier, "methodIdentifier");
    }


    public String getBody() {
        return body;
    }

    public String getEnvelope() {
        return envelope;
    }

    public String getContentType() {
        return contentType;
    }

    public String getUri() {
        return uri;
    }

    public HttpMethod getHttpMethod() {
        return httpMethod;
    }

    public String getMethodName() {
        return methodName;
    }

    public GrpcMethodIdentifier getMethodIdentifier() {
        return methodIdentifier;
    }

    public GrpcVersion getGrpcVersion() {
        return grpcVersion;
    }

    public Set<HttpHeader> getHttpHeaders() {
        return Optional.ofNullable(httpHeaders)
                .map(Set::copyOf)
                .orElseGet(Set::of);
    }

    public static Builder builder() {
        return new Builder();
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        final GrpcRequest that = (GrpcRequest) o;
        return Objects.equals(body, that.body) && Objects.equals(envelope, that.envelope) && Objects.equals(contentType, that.contentType) && Objects.equals(uri, that.uri) && httpMethod == that.httpMethod && Objects.equals(methodName, that.methodName) && grpcVersion == that.grpcVersion && Objects.equals(httpHeaders, that.httpHeaders) && Objects.equals(methodIdentifier, that.methodIdentifier);
    }

    @Override
    public int hashCode() {
        return Objects.hash(body, envelope, contentType, uri, httpMethod, methodName,
                grpcVersion, httpHeaders, methodIdentifier);
    }

    @Override
    public String toString() {
        // Not the body, the envelope and the values of the headers: this text ends in logs and in
        // messages of exceptions, and a request carries personal data, cookies and credentials
        return "GrpcRequest{" +
                "contentType='" + contentType + '\'' +
                ", uri='" + uri + '\'' +
                ", httpMethod=" + httpMethod +
                ", methodName='" + methodName + '\'' +
                ", grpcVersion=" + grpcVersion +
                ", httpHeaders=" + (httpHeaders == null ? null
                        : httpHeaders.stream().map(HttpHeader::getName).toList()) +
                ", methodIdentifier=" + methodIdentifier +
                '}';
    }

    @JsonPOJOBuilder(withPrefix = "")
    public static final class Builder {

        private String body;
        private String envelope;
        private String contentType;
        private String uri;
        private HttpMethod httpMethod;
        private String methodName;
        private GrpcVersion grpcVersion;
        private Set<HttpHeader> httpHeaders;
        private GrpcMethodIdentifier methodIdentifier;

        private Builder() {
        }

        public Builder body(final String body) {
            this.body = body;
            return this;
        }

        public Builder envelope(final String envelope) {
            this.envelope = envelope;
            return this;
        }

        public Builder contentType(final String contentType) {
            this.contentType = contentType;
            return this;
        }

        public Builder uri(final String uri) {
            this.uri = uri;
            return this;
        }

        public Builder httpMethod(final HttpMethod httpMethod) {
            this.httpMethod = httpMethod;
            return this;
        }

        public Builder methodName(final String methodName) {
            this.methodName = methodName;
            return this;
        }

        public Builder grpcVersion(final GrpcVersion grpcVersion) {
            this.grpcVersion = grpcVersion;
            return this;
        }

        public Builder httpHeaders(final Set<HttpHeader> httpHeaders) {
            this.httpHeaders = httpHeaders;
            return this;
        }

        public Builder methodIdentifier(final GrpcMethodIdentifier methodIdentifier) {
            this.methodIdentifier = methodIdentifier;
            return this;
        }

        public GrpcRequest build() {
            return new GrpcRequest(this);
        }
    }
}
