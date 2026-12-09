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

import java.util.Objects;
import java.util.Optional;

/**
 * @since 2.2
 */
public final class CreateMqChannelInput implements Input {

    private final String projectId;
    private final String name;
    private final String requestDestination;
    private final String replyDestination;
    private final Boolean topic;

    private CreateMqChannelInput(final Builder builder) {
        this.projectId = Objects.requireNonNull(builder.projectId, "projectId");
        this.name = Objects.requireNonNull(builder.name, "name");
        this.requestDestination = builder.requestDestination;
        this.replyDestination = builder.replyDestination;
        this.topic = builder.topic;
    }

    public String getProjectId() {
        return projectId;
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

    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        final CreateMqChannelInput that = (CreateMqChannelInput) o;
        return Objects.equals(projectId, that.projectId)
                && Objects.equals(name, that.name)
                && Objects.equals(requestDestination, that.requestDestination)
                && Objects.equals(replyDestination, that.replyDestination)
                && Objects.equals(topic, that.topic);
    }

    @Override
    public int hashCode() {
        return Objects.hash(projectId, name, requestDestination, replyDestination, topic);
    }

    @Override
    public String toString() {
        return "CreateMqChannelInput{"
                + "projectId=" + projectId
                + ", name=" + name
                + ", requestDestination=" + requestDestination
                + ", replyDestination=" + replyDestination
                + ", topic=" + topic
                + '}';
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {

        private String projectId;
        private String name;
        private String requestDestination;
        private String replyDestination;
        private Boolean topic;

        private Builder() {
        }

        public Builder projectId(final String projectId) {
            this.projectId = projectId;
            return this;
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

        public CreateMqChannelInput build() {
            return new CreateMqChannelInput(this);
        }
    }
}
