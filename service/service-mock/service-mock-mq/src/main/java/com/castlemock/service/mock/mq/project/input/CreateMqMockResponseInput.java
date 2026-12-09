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

package com.castlemock.service.mock.mq.project.input;

import com.castlemock.model.core.Input;
import com.castlemock.model.core.http.HttpHeader;
import com.castlemock.model.mock.mq.domain.MqMockResponseStatus;
import com.castlemock.model.mock.mq.domain.MqJsonPathExpression;
import com.castlemock.model.mock.mq.domain.MqMetadataQuery;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
public final class CreateMqMockResponseInput implements Input {

    private final String projectId;
    private final String channelId;
    private final String name;
    private final MqMockResponseStatus status;

    private final String body;
    private final Integer publishInterval;
    private final List<HttpHeader> httpHeaders;
    private final List<MqJsonPathExpression> jsonPathExpressions;
    private final List<MqMetadataQuery> metadataQueries;

    private final Boolean usingExpressions;
    private final Boolean usingAdvancedTemplate;
    private final String messageKey;


    private CreateMqMockResponseInput(final Builder builder) {
        this.projectId = Objects.requireNonNull(builder.projectId, "projectId");
        this.channelId = Objects.requireNonNull(builder.channelId, "channelId");
        this.name = Objects.requireNonNull(builder.name,"name");
        this.status = Objects.requireNonNull(builder.status, "status");
        this.publishInterval = builder.publishInterval;
        this.httpHeaders = builder.httpHeaders;
        this.jsonPathExpressions = builder.jsonPathExpressions;
        this.metadataQueries = builder.metadataQueries;
        this.body = builder.body;
        this.usingExpressions = builder.usingExpressions;
        this.usingAdvancedTemplate = builder.usingAdvancedTemplate;
        this.messageKey = builder.messageKey;
    }

    public String getProjectId() {
        return projectId;
    }


    public String getChannelId() {
        return channelId;
    }

    public String getName() {
        return name;
    }

    public MqMockResponseStatus getStatus() {
        return status;
    }

    public Optional<String> getBody() {
        return Optional.ofNullable(body);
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

    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        final CreateMqMockResponseInput that = (CreateMqMockResponseInput) o;
        return Objects.equals(projectId, that.projectId)
                && Objects.equals(channelId, that.channelId)
                && Objects.equals(name, that.name)
                && Objects.equals(status, that.status)
                && Objects.equals(body, that.body)
                && Objects.equals(publishInterval, that.publishInterval)
                && Objects.equals(httpHeaders, that.httpHeaders)
                && Objects.equals(jsonPathExpressions, that.jsonPathExpressions)
                && Objects.equals(usingExpressions, that.usingExpressions)
                && Objects.equals(usingAdvancedTemplate, that.usingAdvancedTemplate)
                && Objects.equals(messageKey, that.messageKey);
    }

    @Override
    public int hashCode() {
        return Objects.hash(projectId, channelId, name, status, body, publishInterval, httpHeaders, jsonPathExpressions, usingExpressions, usingAdvancedTemplate, messageKey);
    }

    @Override
    public String toString() {
        return "CreateMqMockResponseInput{"
                + "projectId=" + projectId
                + ", channelId=" + channelId
                + ", name=" + name
                + ", status=" + status
                + ", body=" + body
                + ", publishInterval=" + publishInterval
                + ", httpHeaders=" + httpHeaders
                + ", jsonPathExpressions=" + jsonPathExpressions
                + ", usingExpressions=" + usingExpressions
                + ", usingAdvancedTemplate=" + usingAdvancedTemplate
                + ", messageKey=" + messageKey
                + '}';
    }

    public static Builder builder(){
        return new Builder();
    }

    public static class Builder {
        private String projectId;
        private String channelId;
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

        private Builder(){

        }

        public Builder projectId(final String projectId){
            this.projectId = projectId;
            return this;
        }


        public Builder channelId(final String channelId){
            this.channelId = channelId;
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

        public CreateMqMockResponseInput build(){
            return new CreateMqMockResponseInput(this);
        }
    }

}
