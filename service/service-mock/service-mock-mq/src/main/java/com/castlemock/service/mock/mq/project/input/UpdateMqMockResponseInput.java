/*
 * Copyright 2020 Karl Dahlgren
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
 * @since 1.52
 */
public final class UpdateMqMockResponseInput implements Input {

    private final String projectId;
    private final String channelId;
    private final String mockResponseId;
    private final String name;
    private final String body;
    private final MqMockResponseStatus status;
    private final Integer publishInterval;
    private final List<HttpHeader> httpHeaders;
    private final List<MqJsonPathExpression> jsonPathExpressions;
    private final List<MqMetadataQuery> metadataQueries;
    private final Boolean usingExpressions;
    private final Boolean usingAdvancedTemplate;
    private final String messageKey;


    public UpdateMqMockResponseInput(final Builder builder) {
        this.projectId = Objects.requireNonNull(builder.projectId, "projectId");
        this.channelId = Objects.requireNonNull(builder.channelId, "channelId");
        this.mockResponseId = Objects.requireNonNull(builder.mockResponseId, "mockResponseId");
        this.name = Objects.requireNonNull(builder.name, "name");
        this.body = Objects.requireNonNull(builder.body, "body");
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

    public String getProjectId() {
        return projectId;
    }


    public String getChannelId() {
        return channelId;
    }

    public String getMockResponseId() {
        return mockResponseId;
    }

    public String getName() {
        return name;
    }

    public String getBody() {
        return body;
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
        return List.copyOf(httpHeaders);
    }


    public List<MqJsonPathExpression> getJsonPathExpressions() {
        return List.copyOf(jsonPathExpressions);
    }

    public List<MqMetadataQuery> getMetadataQueries() {
        return List.copyOf(metadataQueries);
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        final UpdateMqMockResponseInput that = (UpdateMqMockResponseInput) o;
        return Objects.equals(projectId, that.projectId)
                && Objects.equals(channelId, that.channelId)
                && Objects.equals(mockResponseId, that.mockResponseId)
                && Objects.equals(name, that.name)
                && Objects.equals(body, that.body)
                && Objects.equals(status, that.status)
                && Objects.equals(publishInterval, that.publishInterval)
                && Objects.equals(httpHeaders, that.httpHeaders)
                && Objects.equals(jsonPathExpressions, that.jsonPathExpressions)
                && Objects.equals(usingExpressions, that.usingExpressions)
                && Objects.equals(usingAdvancedTemplate, that.usingAdvancedTemplate)
                && Objects.equals(messageKey, that.messageKey);
    }

    @Override
    public int hashCode() {
        return Objects.hash(projectId, channelId, mockResponseId, name, body, status, publishInterval, httpHeaders, jsonPathExpressions, usingExpressions, usingAdvancedTemplate, messageKey);
    }

    @Override
    public String toString() {
        return "UpdateMqMockResponseInput{"
                + "projectId=" + projectId
                + ", channelId=" + channelId
                + ", mockResponseId=" + mockResponseId
                + ", name=" + name
                + ", body=" + body
                + ", status=" + status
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
        private String mockResponseId;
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

        public Builder mockResponseId(final String mockResponseId){
            this.mockResponseId = mockResponseId;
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

        public UpdateMqMockResponseInput build(){
            return new UpdateMqMockResponseInput(this);
        }
    }
}
