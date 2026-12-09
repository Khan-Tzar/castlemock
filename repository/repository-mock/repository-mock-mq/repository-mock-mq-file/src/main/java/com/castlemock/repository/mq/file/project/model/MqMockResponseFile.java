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

package com.castlemock.repository.mq.file.project.model;

import com.castlemock.model.core.Saveable;
import com.castlemock.model.mock.mq.domain.MqMockResponseStatus;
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

@XmlRootElement(name = "mqMockResponse")
@XmlAccessorType(XmlAccessType.NONE)
@XmlSeeAlso({HttpHeaderFile.class, MqJsonPathExpressionFile.class})
public class MqMockResponseFile implements Saveable<String> {

    @XmlElement
    private String id;
    @XmlElement
    private String name;
    @XmlElement
    private String body;
    @XmlElement
    private String channelId;
    @XmlElement
    private MqMockResponseStatus status;
    @XmlElement
    private Integer publishInterval;
    @XmlElement
    private Boolean usingExpressions;

    @XmlElement
    private Boolean usingAdvancedTemplate;

    @XmlElement
    private String messageKey;
    @XmlElementWrapper(name = "httpHeaders")
    @XmlElement(name = "httpHeader")
    private List<HttpHeaderFile> httpHeaders;
    @XmlElementWrapper(name = "jsonPathExpressions")
    @XmlElement(name = "jsonPathExpression")
    private List<MqJsonPathExpressionFile> jsonPathExpressions;

    @XmlElementWrapper(name = "metadataQueries")
    @XmlElement(name = "metadataQuery")
    private List<MqMetadataQueryFile> metadataQueries;

    private MqMockResponseFile() {

    }

    private MqMockResponseFile(final Builder builder) {
        this.id = Objects.requireNonNull(builder.id, "id");
        this.name = Objects.requireNonNull(builder.name, "name");
        this.body = Objects.requireNonNull(builder.body, "body");
        this.channelId = Objects.requireNonNull(builder.channelId, "channelId");
        this.status = Objects.requireNonNull(builder.status, "status");
        this.publishInterval = builder.publishInterval;
        this.usingExpressions = builder.usingExpressions;
        this.usingAdvancedTemplate = builder.usingAdvancedTemplate;
        this.messageKey = builder.messageKey;
        this.httpHeaders = Optional.ofNullable(builder.httpHeaders)
                .orElseGet(List::of);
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

    public String getChannelId() {
        return channelId;
    }

    public MqMockResponseStatus getStatus() {
        return status;
    }

    public Integer getPublishInterval() {
        return publishInterval;
    }

    public Boolean getUsingExpressions() {
        return usingExpressions;
    }

    public Boolean getUsingAdvancedTemplate() {
        return usingAdvancedTemplate;
    }

    public String getMessageKey() {
        return messageKey;
    }

    public List<HttpHeaderFile> getHttpHeaders() {
        return httpHeaders;
    }


    public List<MqJsonPathExpressionFile> getJsonPathExpressions() {
        return jsonPathExpressions;
    }

    public List<MqMetadataQueryFile> getMetadataQueries() {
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
        final MqMockResponseFile that = (MqMockResponseFile) o;
        return Objects.equals(id, that.id)
                && Objects.equals(name, that.name)
                && Objects.equals(body, that.body)
                && Objects.equals(channelId, that.channelId)
                && Objects.equals(status, that.status)
                && Objects.equals(publishInterval, that.publishInterval)
                && Objects.equals(usingExpressions, that.usingExpressions)
                && Objects.equals(usingAdvancedTemplate, that.usingAdvancedTemplate)
                && Objects.equals(messageKey, that.messageKey)
                && Objects.equals(httpHeaders, that.httpHeaders)
                && Objects.equals(jsonPathExpressions, that.jsonPathExpressions)
                && Objects.equals(metadataQueries, that.metadataQueries);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name, body, channelId, status, publishInterval, usingExpressions, usingAdvancedTemplate, messageKey, httpHeaders, jsonPathExpressions, metadataQueries);
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private String id;
        private String name;
        private String body;
        private String channelId;
        private MqMockResponseStatus status;
        private Integer publishInterval;
        private Boolean usingExpressions;
        private Boolean usingAdvancedTemplate;
        private String messageKey;
        private List<HttpHeaderFile> httpHeaders;
        private List<MqJsonPathExpressionFile> jsonPathExpressions;
        private List<MqMetadataQueryFile> metadataQueries;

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

        public Builder channelId(final String channelId) {
            this.channelId = channelId;
            return this;
        }

        public Builder status(final MqMockResponseStatus status) {
            this.status = status;
            return this;
        }

        public Builder publishInterval(final Integer publishInterval) {
            this.publishInterval = publishInterval;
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

        public Builder messageKey(final String messageKey) {
            this.messageKey = messageKey;
            return this;
        }

        public Builder httpHeaders(final List<HttpHeaderFile> httpHeaders) {
            this.httpHeaders = httpHeaders;
            return this;
        }


        public Builder jsonPathExpressions(final List<MqJsonPathExpressionFile> jsonPathExpressions) {
            this.jsonPathExpressions = jsonPathExpressions;
            return this;
        }

        public Builder metadataQueries(final List<MqMetadataQueryFile> metadataQueries) {
            this.metadataQueries = metadataQueries;
            return this;
        }

        public MqMockResponseFile build() {
            return new MqMockResponseFile(this);
        }
    }
}