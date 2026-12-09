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

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonPOJOBuilder;
import com.castlemock.model.mock.mq.domain.MqChannelStatus;
import com.castlemock.model.mock.mq.domain.MqResponseStrategy;

import java.util.Objects;
import java.util.Optional;

/**
 * @since 2.2
 */
@JsonDeserialize(builder = UpdateMqChannelRequest.Builder.class)
public final class UpdateMqChannelRequest {

    private final String name;
    private final String requestDestination;
    private final String replyDestination;
    private final Boolean topic;
    private final MqResponseStrategy responseStrategy;
    private final MqChannelStatus status;
    private final Boolean simulateNetworkDelay;
    private final Long networkDelay;
    private final String defaultMockResponseId;

    private UpdateMqChannelRequest(final Builder builder) {
        this.name = Objects.requireNonNull(builder.name, "name");
        this.requestDestination = builder.requestDestination;
        this.replyDestination = builder.replyDestination;
        this.topic = builder.topic;
        this.responseStrategy = Objects.requireNonNull(builder.responseStrategy, "responseStrategy");
        this.status = Objects.requireNonNull(builder.status, "status");
        this.simulateNetworkDelay = builder.simulateNetworkDelay;
        this.networkDelay = builder.networkDelay;
        this.defaultMockResponseId = builder.defaultMockResponseId;
    }

    public String getName() {
        return name;
    }

    public Optional<String> getRequestDestination() {
        return Optional.ofNullable(requestDestination);
    }

    public Optional<String> getReplyDestination() {
        return Optional.ofNullable(replyDestination);
    }

    public Optional<Boolean> getTopic() {
        return Optional.ofNullable(topic);
    }

    public MqResponseStrategy getResponseStrategy() {
        return responseStrategy;
    }

    public MqChannelStatus getStatus() {
        return status;
    }

    public Optional<Boolean> getSimulateNetworkDelay() {
        return Optional.ofNullable(simulateNetworkDelay);
    }

    public Optional<Long> getNetworkDelay() {
        return Optional.ofNullable(networkDelay);
    }

    public Optional<String> getDefaultMockResponseId() {
        return Optional.ofNullable(defaultMockResponseId);
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        final UpdateMqChannelRequest that = (UpdateMqChannelRequest) o;
        return Objects.equals(name, that.name)
                && Objects.equals(requestDestination, that.requestDestination)
                && Objects.equals(replyDestination, that.replyDestination)
                && Objects.equals(topic, that.topic)
                && Objects.equals(responseStrategy, that.responseStrategy)
                && Objects.equals(status, that.status)
                && Objects.equals(simulateNetworkDelay, that.simulateNetworkDelay)
                && Objects.equals(networkDelay, that.networkDelay)
                && Objects.equals(defaultMockResponseId, that.defaultMockResponseId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, requestDestination, replyDestination, topic, responseStrategy, status, simulateNetworkDelay, networkDelay, defaultMockResponseId);
    }

    @Override
    public String toString() {
        return "UpdateMqChannelRequest{"
                + "name=" + name
                + ", requestDestination=" + requestDestination
                + ", replyDestination=" + replyDestination
                + ", topic=" + topic
                + ", responseStrategy=" + responseStrategy
                + ", status=" + status
                + ", simulateNetworkDelay=" + simulateNetworkDelay
                + ", networkDelay=" + networkDelay
                + ", defaultMockResponseId=" + defaultMockResponseId
                + '}';
    }

    public static Builder builder() {
        return new Builder();
    }

    @JsonPOJOBuilder(withPrefix = "")
    public static final class Builder {

        private String name;
        private String requestDestination;
        private String replyDestination;
        private Boolean topic;
        private MqResponseStrategy responseStrategy;
        private MqChannelStatus status;
        private Boolean simulateNetworkDelay;
        private Long networkDelay;
        private String defaultMockResponseId;

        private Builder() {
        }

        public Builder name(final String name) {
            this.name = name;
            return this;
        }

        public Builder requestDestination(final String requestDestination) {
            this.requestDestination = requestDestination;
            return this;
        }

        public Builder replyDestination(final String replyDestination) {
            this.replyDestination = replyDestination;
            return this;
        }

        public Builder topic(final Boolean topic) {
            this.topic = topic;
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

        public UpdateMqChannelRequest build() {
            return new UpdateMqChannelRequest(this);
        }
    }
}
