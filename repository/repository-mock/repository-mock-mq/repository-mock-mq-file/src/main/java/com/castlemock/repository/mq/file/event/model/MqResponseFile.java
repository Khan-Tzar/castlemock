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

package com.castlemock.repository.mq.file.event.model;

import com.castlemock.repository.core.file.http.model.HttpHeaderFile;

import javax.xml.bind.annotation.XmlAccessType;
import javax.xml.bind.annotation.XmlAccessorType;
import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlElementWrapper;
import javax.xml.bind.annotation.XmlRootElement;
import javax.xml.bind.annotation.XmlSeeAlso;
import java.util.List;
import java.util.Objects;

@XmlRootElement(name = "mqResponse")
@XmlAccessorType(XmlAccessType.NONE)
@XmlSeeAlso(HttpHeaderFile.class)
public class MqResponseFile {

    @XmlElement
    private String body;
    @XmlElement
    private String mockResponseName;

    @XmlElement
    private String destination;
    @XmlElementWrapper(name = "httpHeaders")
    @XmlElement(name = "httpHeader")
    private List<HttpHeaderFile> httpHeaders;
    private MqResponseFile() {

    }

    private MqResponseFile(final Builder builder) {
        this.body = Objects.requireNonNull(builder.body, "body");
        this.httpHeaders = Objects.requireNonNull(builder.httpHeaders, "httpHeaders");
        this.destination = builder.destination;
        this.mockResponseName = builder.mockResponseName;
    }

    public String getBody() {
        return body;
    }

    public String getMockResponseName() {
        return mockResponseName;
    }


    public String getDestination() {
        return destination;
    }

    public List<HttpHeaderFile> getHttpHeaders() {
        return httpHeaders;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private String body;
        private String mockResponseName;
        private String destination;
        private List<HttpHeaderFile> httpHeaders;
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

        public Builder httpHeaders(final List<HttpHeaderFile> httpHeaders) {
            this.httpHeaders = httpHeaders;
            return this;
        }

        public MqResponseFile build() {
            return new MqResponseFile(this);
        }
    }
}