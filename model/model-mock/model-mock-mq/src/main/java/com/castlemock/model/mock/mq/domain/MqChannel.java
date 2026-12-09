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
import java.util.stream.Collectors;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
@XmlRootElement
@XmlAccessorType(XmlAccessType.NONE)
@JsonDeserialize(builder = MqChannel.Builder.class)
public class MqChannel {

    @XmlElement
    private final String id;

    @XmlElement
    private final String name;

    @XmlElement
    private final MqResponseStrategy responseStrategy;

    @XmlElement
    private final MqChannelStatus status;


    @XmlElement
    private final Integer currentResponseSequenceIndex;


    @XmlElement
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private final String replyDestination;

    @XmlElement
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private final String requestDestination;

    @XmlElement
    private final Boolean simulateNetworkDelay;

    @XmlElement
    private final Long networkDelay;

    @XmlElement
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private final String defaultMockResponseId;

    @XmlElement
    private final String projectId;


    @XmlElementWrapper(name = "mockResponses")
    @XmlElement(name = "mockResponse")
    private final List<MqMockResponse> mockResponses;

    @XmlElement
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private final String defaultResponseName;


    @XmlElement
    private final Boolean topic;


    /**
     * Set when the channel is read for the pages: the channel is mocked, but a request for
     * it cannot be answered, because none of its mock responses is enabled. It is not stored.
     */
    @XmlElement
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private final Boolean noEnabledMockResponse;


    private MqChannel(final Builder builder){
        this.id = Objects.requireNonNull(builder.id, "id");
        this.name = Objects.requireNonNull(builder.name, "name");
        this.responseStrategy = Objects.requireNonNull(builder.responseStrategy, "responseStrategy");
        this.status = Objects.requireNonNull(builder.status, "status");
        this.currentResponseSequenceIndex = Objects.requireNonNull(builder.currentResponseSequenceIndex, "currentResponseSequenceIndex");
        this.projectId = Objects.requireNonNull(builder.projectId, "projectId");

        this.simulateNetworkDelay = builder.simulateNetworkDelay;
        this.replyDestination = builder.replyDestination;
        this.requestDestination = builder.requestDestination;
        this.networkDelay = builder.networkDelay;
        this.defaultMockResponseId = builder.defaultMockResponseId;
        this.defaultResponseName = builder.defaultResponseName;
        this.topic = builder.topic;
        this.noEnabledMockResponse = builder.noEnabledMockResponse;
        this.mockResponses = Optional.ofNullable(builder.mockResponses).orElseGet(List::of);
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getProjectId() {
        return projectId;
    }

    public MqResponseStrategy getResponseStrategy() {
        return responseStrategy;
    }

    public MqChannelStatus getStatus() {
        return status;
    }


    public List<MqMockResponse> getMockResponses() {
        return Optional.ofNullable(mockResponses)
                .map(List::copyOf)
                .orElseGet(List::of);
    }


    public Integer getCurrentResponseSequenceIndex() {
        return currentResponseSequenceIndex;
    }


    public Optional<String> getReplyDestination() {
        return Optional.ofNullable(replyDestination);
    }

    public Optional<String> getRequestDestination() {
        return Optional.ofNullable(requestDestination);
    }

    public Optional<Boolean> getSimulateNetworkDelay() {
        return Optional.ofNullable(simulateNetworkDelay);
    }

    public Optional<Long> getNetworkDelay() {
        return Optional.ofNullable(networkDelay);
    }

    public Optional<Boolean> getNoEnabledMockResponse() {
        return Optional.ofNullable(noEnabledMockResponse);
    }


    public Optional<String> getDefaultResponseName() {
        return Optional.ofNullable(defaultResponseName);
    }


    public Optional<String> getDefaultMockResponseId() {
        return Optional.ofNullable(defaultMockResponseId);
    }


    public Optional<Boolean> getTopic() {
        return Optional.ofNullable(topic);
    }


    // noEnabledMockResponse is worked out when a channel is read, it is not part of what a channel is
    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        final MqChannel that = (MqChannel) o;
        return Objects.equals(id, that.id)
                && Objects.equals(name, that.name)
                && Objects.equals(responseStrategy, that.responseStrategy)
                && Objects.equals(status, that.status)
                && Objects.equals(currentResponseSequenceIndex, that.currentResponseSequenceIndex)
                && Objects.equals(replyDestination, that.replyDestination)
                && Objects.equals(requestDestination, that.requestDestination)
                && Objects.equals(simulateNetworkDelay, that.simulateNetworkDelay)
                && Objects.equals(networkDelay, that.networkDelay)
                && Objects.equals(defaultMockResponseId, that.defaultMockResponseId)
                && Objects.equals(projectId, that.projectId)
                && Objects.equals(mockResponses, that.mockResponses)
                && Objects.equals(defaultResponseName, that.defaultResponseName)
                && Objects.equals(topic, that.topic);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name, responseStrategy, status, currentResponseSequenceIndex, replyDestination, requestDestination, simulateNetworkDelay, networkDelay, defaultMockResponseId, projectId, mockResponses, defaultResponseName, topic);
    }

    @Override
    public String toString() {
        return "MqChannel{"
                + "id=" + id
                + ", name=" + name
                + ", responseStrategy=" + responseStrategy
                + ", status=" + status
                + ", currentResponseSequenceIndex=" + currentResponseSequenceIndex
                + ", replyDestination=" + replyDestination
                + ", requestDestination=" + requestDestination
                + ", simulateNetworkDelay=" + simulateNetworkDelay
                + ", networkDelay=" + networkDelay
                + ", defaultMockResponseId=" + defaultMockResponseId
                + ", projectId=" + projectId
                + ", mockResponses=" + mockResponses
                + ", defaultResponseName=" + defaultResponseName
                + ", topic=" + topic
                + ", noEnabledMockResponse=" + noEnabledMockResponse
                + '}';
    }

    public static Builder builder() {
        return new Builder();
    }

    public Builder toBuilder() {
        return builder()
                .id(id)
                .topic(topic)
                .projectId(projectId)
                .simulateNetworkDelay(simulateNetworkDelay)
                .currentResponseSequenceIndex(currentResponseSequenceIndex)
                .defaultResponseName(defaultResponseName)
                .noEnabledMockResponse(noEnabledMockResponse)
                .defaultMockResponseId(defaultMockResponseId)
                .name(name)
                .responseStrategy(responseStrategy)
                .replyDestination(replyDestination)
                .requestDestination(requestDestination)
                .mockResponses(Optional.ofNullable(mockResponses)
                        .map(responses -> responses.stream()
                                .map(MqMockResponse::toBuilder)
                                .map(MqMockResponse.Builder::build)
                                .collect(Collectors.toList()))
                        .orElse(null))
                .status(status)
                .networkDelay(networkDelay);
    }

    @JsonPOJOBuilder(withPrefix = "")
    public static final class Builder {
        private String id;
        private String name;
        private MqResponseStrategy responseStrategy;
        private MqChannelStatus status;
        private Integer currentResponseSequenceIndex;
        private String replyDestination;
        private String requestDestination;
        private Boolean simulateNetworkDelay;
        private Long networkDelay;
        private String defaultMockResponseId;
        private String projectId;
        private List<MqMockResponse> mockResponses;
        private String defaultResponseName;
        private Boolean noEnabledMockResponse;
        private Boolean topic;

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

        public Builder responseStrategy(final MqResponseStrategy responseStrategy) {
            this.responseStrategy = responseStrategy;
            return this;
        }

        public Builder status(final MqChannelStatus status) {
            this.status = status;
            return this;
        }


        public Builder currentResponseSequenceIndex(final Integer currentResponseSequenceIndex) {
            this.currentResponseSequenceIndex = currentResponseSequenceIndex;
            return this;
        }


        public Builder replyDestination(final String replyDestination) {
            this.replyDestination = replyDestination;
            return this;
        }

        public Builder requestDestination(final String requestDestination) {
            this.requestDestination = requestDestination;
            return this;
        }

        public Builder simulateNetworkDelay(final Boolean simulateNetworkDelay) {
            this.simulateNetworkDelay = simulateNetworkDelay;
            return this;
        }

        public Builder networkDelay(final Long networkDelay) {
            this.networkDelay = networkDelay;
            return this;
        }

        public Builder defaultMockResponseId(final String defaultMockResponseId) {
            this.defaultMockResponseId = defaultMockResponseId;
            return this;
        }

        public Builder projectId(final String projectId) {
            this.projectId = projectId;
            return this;
        }


        public Builder mockResponses(final List<MqMockResponse> mockResponses) {
            this.mockResponses = mockResponses;
            return this;
        }

        public Builder noEnabledMockResponse(final Boolean noEnabledMockResponse) {
            this.noEnabledMockResponse = noEnabledMockResponse;
            return this;
        }


        public Builder defaultResponseName(final String defaultResponseName) {
            this.defaultResponseName = defaultResponseName;
            return this;
        }


        public Builder topic(final Boolean topic) {
            this.topic = topic;
            return this;
        }


        public MqChannel build() {
            return new MqChannel(this);
        }
    }
}
