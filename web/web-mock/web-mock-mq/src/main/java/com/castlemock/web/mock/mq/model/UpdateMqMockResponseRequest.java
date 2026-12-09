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

package com.castlemock.web.mock.mq.model;

import com.castlemock.model.core.http.HttpHeader;
import com.castlemock.model.mock.mq.domain.MqMockResponseStatus;
import com.castlemock.model.mock.mq.domain.MqJsonPathExpression;
import com.castlemock.model.mock.mq.domain.MqMetadataQuery;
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
@JsonDeserialize(builder = UpdateMqMockResponseRequest.Builder.class)
@XmlRootElement
public class UpdateMqMockResponseRequest {

    private final String name;
    private final String body;
    private final MqMockResponseStatus status;
    private final Integer publishInterval;
    private final Boolean usingExpressions;
    private final Boolean usingAdvancedTemplate;
    private final String messageKey;
    private final List<HttpHeader> httpHeaders;
    private final List<MqJsonPathExpression> jsonPathExpressions;
    private final List<MqMetadataQuery> metadataQueries;

    private UpdateMqMockResponseRequest(final Builder builder){
        this.name = Objects.requireNonNull(builder.name, "name");
        this.body = Objects.requireNonNull(builder.body, "body");
        this.status = Objects.requireNonNull(builder.status, "status");
        this.publishInterval = builder.publishInterval;
        this.usingExpressions = builder.usingExpressions;
        this.usingAdvancedTemplate = builder.usingAdvancedTemplate;
        this.messageKey = builder.messageKey;
        this.httpHeaders = Optional.ofNullable(builder.httpHeaders).orElseGet(List::of);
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
    public MqMockResponseStatus getStatus() {
        return status;
    }

    @XmlElement
    public Integer getPublishInterval() {
        return publishInterval;
    }

    @XmlElement
    public Optional<Boolean> getUsingExpressions() {
        return Optional.ofNullable(usingExpressions);
    }

    @XmlElement
    public Optional<Boolean> getUsingAdvancedTemplate() {
        return Optional.ofNullable(usingAdvancedTemplate);
    }

    public Optional<String> getMessageKey() {
        return Optional.ofNullable(messageKey);
    }

    @XmlElementWrapper(name = "httpHeaders")
    @XmlElement(name = "httpHeader")
    public List<HttpHeader> getHttpHeaders() {
        return Optional.ofNullable(httpHeaders)
                .map(List::copyOf)
                .orElseGet(List::of);
    }


    @XmlElementWrapper(name = "jsonPathExpressions")
    @XmlElement(name = "jsonPathExpression")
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


    public static Builder builder() {
        return new Builder();
    }

    @JsonPOJOBuilder(withPrefix = "")
    public static final class Builder {

        private String name;
        private String body;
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

        public Builder name(final String name) {
            this.name = name;
            return this;
        }

        public Builder body(final String body) {
            this.body = body;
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

        public UpdateMqMockResponseRequest build() {
            return new UpdateMqMockResponseRequest(this);
        }
    }
}
