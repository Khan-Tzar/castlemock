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
    private final String contentType;

    @XmlElement
    private final String uri;

    @XmlElement
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private final String methodName;

    @XmlElementWrapper(name = "httpHeaders")
    @XmlElement(name = "httpHeader")
    private final Set<HttpHeader> httpHeaders;

    private GrpcRequest(final Builder builder){
        this.body = Objects.requireNonNull(builder.body, "body");
        this.contentType = builder.contentType;
        this.uri = Objects.requireNonNull(builder.uri, "uri");
        this.methodName = builder.methodName;
        this.httpHeaders = Optional.ofNullable(builder.httpHeaders).orElseGet(Set::of);
    }


    public String getBody() {
        return body;
    }

    public String getContentType() {
        return contentType;
    }

    public String getUri() {
        return uri;
    }

    public String getMethodName() {
        return methodName;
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
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        final GrpcRequest that = (GrpcRequest) o;
        return Objects.equals(body, that.body)
                && Objects.equals(contentType, that.contentType)
                && Objects.equals(uri, that.uri)
                && Objects.equals(methodName, that.methodName)
                && Objects.equals(httpHeaders, that.httpHeaders);
    }

    @Override
    public int hashCode() {
        return Objects.hash(body, contentType, uri, methodName, httpHeaders);
    }

    @Override
    public String toString() {
        return "GrpcRequest{"
                + "body=" + body
                + ", contentType=" + contentType
                + ", uri=" + uri
                + ", methodName=" + methodName
                + ", httpHeaders=" + httpHeaders
                + '}';
    }

    @JsonPOJOBuilder(withPrefix = "")
    public static final class Builder {

        private String body;
        private String contentType;
        private String uri;
        private String methodName;
        private Set<HttpHeader> httpHeaders;
        private Builder() {
        }

        public Builder body(final String body) {
            this.body = body;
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

        public Builder methodName(final String methodName) {
            this.methodName = methodName;
            return this;
        }

        public Builder httpHeaders(final Set<HttpHeader> httpHeaders) {
            this.httpHeaders = httpHeaders;
            return this;
        }

        public GrpcRequest build() {
            return new GrpcRequest(this);
        }
    }
}
