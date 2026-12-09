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
@JsonDeserialize(builder = MqMockResponse.Builder.class)
public class MqMockResponse {

    @XmlElement
    private final String id;

    @XmlElement
    private final String name;

    @XmlElement
    private final String body;

    @XmlElement
    private final String channelId;

    @XmlElement
    private final MqMockResponseStatus status;

    @XmlElement
    private final Integer publishInterval;

    @XmlElement
    private final Boolean usingExpressions;

    @XmlElement
    private final Boolean usingAdvancedTemplate;

    @XmlElement
    private final String messageKey;

    @XmlElementWrapper(name = "httpHeaders")
    @XmlElement(name = "httpHeader")
    private final List<HttpHeader> httpHeaders;

    @XmlElementWrapper(name = "jsonPathExpressions")
    @XmlElement(name = "jsonPathExpression")
    private final List<MqJsonPathExpression> jsonPathExpressions;

    @XmlElementWrapper(name = "metadataQueries")
    @XmlElement(name = "metadataQuery")
    private final List<MqMetadataQuery> metadataQueries;

    private MqMockResponse(final Builder builder){
        this.id = Objects.requireNonNull(builder.id, "id");
        this.name = Objects.requireNonNull(builder.name, "name");
        this.body = Objects.requireNonNull(builder.body, "body");
        this.channelId = Objects.requireNonNull(builder.channelId, "channelId");
        this.status = Objects.requireNonNull(builder.status, "status");
        this.publishInterval = Optional.ofNullable(builder.publishInterval).orElse(0);
        this.usingExpressions = builder.usingExpressions;
        this.usingAdvancedTemplate = builder.usingAdvancedTemplate;
        // An export writes a missing text as an empty one: both are "no message"
        this.messageKey = builder.messageKey == null || builder.messageKey.isEmpty() ? null : builder.messageKey;
        this.httpHeaders = Optional.ofNullable(builder.httpHeaders).orElseGet(List::of);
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

    public String getChannelId() {
        return channelId;
    }

    public MqMockResponseStatus getStatus() {
        return status;
    }

    public Integer getPublishInterval() {
        return publishInterval;
    }


    public Optional<Boolean> getUsingExpressions() {
        return Optional.ofNullable(usingExpressions);
    }

    public Optional<Boolean> getUsingAdvancedTemplate() {
        return Optional.ofNullable(usingAdvancedTemplate);
    }

    public Optional<String> getMessageKey() {
        return Optional.ofNullable(messageKey);
    }


    public List<HttpHeader> getHttpHeaders() {
        return Optional.ofNullable(httpHeaders)
                .map(List::copyOf)
                .orElseGet(List::of);
    }


    public List<MqJsonPathExpression> getJsonPathExpressions() {
        return Optional.ofNullable(jsonPathExpressions)
                .map(List::copyOf)
                .orElseGet(List::of);
    }

    public List<MqMetadataQuery> getMetadataQueries() {
        return Optional.ofNullable(metadataQueries)
                .map(List::copyOf)
                .orElseGet(List::of);
    }

    public Builder toBuilder() {
        return builder()
                .id(id)
                .name(name)
                .body(body)
                .channelId(channelId)
                .status(status)
                .publishInterval(publishInterval)
                .usingExpressions(usingExpressions)
                .usingAdvancedTemplate(usingAdvancedTemplate)
                .messageKey(messageKey)
                .httpHeaders(Optional.ofNullable(httpHeaders)
                        .map(headers -> headers
                                .stream()
                                .map(HttpHeader::toBuilder)
                                .map(HttpHeader.Builder::build)
                                .collect(Collectors.toList()))
                        .orElse(null))
                .jsonPathExpressions(Optional.ofNullable(jsonPathExpressions)
                        .map(expressions -> expressions
                                .stream()
                                .map(MqJsonPathExpression::toBuilder)
                                .map(MqJsonPathExpression.Builder::build)
                                .collect(Collectors.toList()))
                        .orElse(null))
                .metadataQueries(Optional.ofNullable(metadataQueries)
                        .map(expressions -> expressions
                                .stream()
                                .map(MqMetadataQuery::toBuilder)
                                .map(MqMetadataQuery.Builder::build)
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
        final MqMockResponse that = (MqMockResponse) o;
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

    @Override
    public String toString() {
        return "MqMockResponse{"
                + "id=" + id
                + ", name=" + name
                + ", body=" + body
                + ", channelId=" + channelId
                + ", status=" + status
                + ", publishInterval=" + publishInterval
                + ", usingExpressions=" + usingExpressions
                + ", usingAdvancedTemplate=" + usingAdvancedTemplate
                + ", messageKey=" + messageKey
                + ", httpHeaders=" + httpHeaders
                + ", jsonPathExpressions=" + jsonPathExpressions
                + ", metadataQueries=" + metadataQueries
                + '}';
    }

    @JsonPOJOBuilder(withPrefix = "")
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
        private List<HttpHeader> httpHeaders;
        private List<MqJsonPathExpression> jsonPathExpressions;
        private List<MqMetadataQuery> metadataQueries;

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

        public Builder httpHeaders(final List<HttpHeader> httpHeaders) {
            this.httpHeaders = httpHeaders;
            return this;
        }


        public Builder jsonPathExpressions(final List<MqJsonPathExpression> jsonPathExpressions) {
            this.jsonPathExpressions = jsonPathExpressions;
            return this;
        }

        public Builder metadataQueries(final List<MqMetadataQuery> metadataQueries) {
            this.metadataQueries = metadataQueries;
            return this;
        }

        public MqMockResponse build() {
            return new MqMockResponse(this);
        }
    }
}
