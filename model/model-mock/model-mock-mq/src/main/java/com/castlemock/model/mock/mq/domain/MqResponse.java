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

package com.castlemock.model.mock.mq.domain;

import com.castlemock.model.core.http.HttpHeader;
import com.fasterxml.jackson.annotation.JsonInclude;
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
 * @since 1.0
 */
@XmlRootElement
@XmlAccessorType(XmlAccessType.NONE)
@JsonDeserialize(builder = MqResponse.Builder.class)
public class MqResponse {

    @XmlElement
    private final String body;

    @XmlElement
    private final String mockResponseName;


    @XmlElement
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private final String destination;

    @XmlElementWrapper(name = "httpHeaders")
    @XmlElement(name = "httpHeader")
    private final List<HttpHeader> httpHeaders;

    private MqResponse(final Builder builder){
        this.body = Objects.requireNonNull(builder.body, "body");
        this.httpHeaders = Optional.ofNullable(builder.httpHeaders).orElseGet(List::of);
        this.destination = builder.destination;
        this.mockResponseName = builder.mockResponseName;
    }

    public String getBody() {
        return body;
    }


    public Optional<String> getMockResponseName() {
        return Optional.ofNullable(mockResponseName);
    }


    public Optional<String> getDestination() {
        return Optional.ofNullable(destination);
    }

    public List<HttpHeader> getHttpHeaders() {
        return Optional.ofNullable(httpHeaders)
                .map(List::copyOf)
                .orElseGet(List::of);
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
        final MqResponse that = (MqResponse) o;
        return Objects.equals(body, that.body)
                && Objects.equals(mockResponseName, that.mockResponseName)
                && Objects.equals(destination, that.destination)
                && Objects.equals(httpHeaders, that.httpHeaders);
    }

    @Override
    public int hashCode() {
        return Objects.hash(body, mockResponseName, destination, httpHeaders);
    }

    @Override
    public String toString() {
        return "MqResponse{"
                + "body=" + body
                + ", mockResponseName=" + mockResponseName
                + ", destination=" + destination
                + ", httpHeaders=" + httpHeaders
                + '}';
    }

    @JsonPOJOBuilder(withPrefix = "")
    public static final class Builder {

        private String body;
        private String mockResponseName;
        private String destination;
        private List<HttpHeader> httpHeaders;
        private Builder() {
        }

        public Builder body(final String body) {
            this.body = body;
            return this;
        }

        public Builder mockResponseName(final String mockResponseName) {
            this.mockResponseName = mockResponseName;
            return this;
        }


        public Builder destination(final String destination) {
            this.destination = destination;
            return this;
        }

        public Builder httpHeaders(final List<HttpHeader> httpHeaders) {
            this.httpHeaders = httpHeaders;
            return this;
        }

        public MqResponse build() {
            return new MqResponse(this);
        }
    }
}
