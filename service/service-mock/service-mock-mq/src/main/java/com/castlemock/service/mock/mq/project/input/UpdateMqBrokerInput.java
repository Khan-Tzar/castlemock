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
import com.castlemock.model.mock.mq.domain.MqBrokerType;

import java.util.Objects;
import java.util.Optional;

/**
 * @since 2.2
 */
public final class UpdateMqBrokerInput implements Input {

    private final String projectId;
    private final MqBrokerType brokerType;
    private final String brokerUrl;
    private final String brokerUser;
    private final String brokerPassword;

    private UpdateMqBrokerInput(final Builder builder) {
        this.projectId = Objects.requireNonNull(builder.projectId, "projectId");
        this.brokerType = builder.brokerType;
        this.brokerUrl = builder.brokerUrl;
        this.brokerUser = builder.brokerUser;
        this.brokerPassword = builder.brokerPassword;
    }

    public String getProjectId() {
        return projectId;
    }

    public Optional<MqBrokerType> getBrokerType() {
        return Optional.ofNullable(brokerType);
    }

    public Optional<String> getBrokerUrl() {
        return Optional.ofNullable(brokerUrl);
    }

    public Optional<String> getBrokerUser() {
        return Optional.ofNullable(brokerUser);
    }

    public Optional<String> getBrokerPassword() {
        return Optional.ofNullable(brokerPassword);
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        final UpdateMqBrokerInput that = (UpdateMqBrokerInput) o;
        return Objects.equals(projectId, that.projectId)
                && Objects.equals(brokerType, that.brokerType)
                && Objects.equals(brokerUrl, that.brokerUrl)
                && Objects.equals(brokerUser, that.brokerUser)
                && Objects.equals(brokerPassword, that.brokerPassword);
    }

    @Override
    public int hashCode() {
        return Objects.hash(projectId, brokerType, brokerUrl, brokerUser, brokerPassword);
    }

    @Override
    public String toString() {
        return "UpdateMqBrokerInput{"
                + "projectId=" + projectId
                + ", brokerType=" + brokerType
                + ", brokerUrl=" + brokerUrl
                + ", brokerUser=" + brokerUser
                + '}';
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {

        private String projectId;
        private MqBrokerType brokerType;
        private String brokerUrl;
        private String brokerUser;
        private String brokerPassword;

        private Builder() {
        }

        public Builder projectId(final String projectId) {
            this.projectId = projectId;
            return this;
        }

        public Builder brokerType(final MqBrokerType brokerType) {
            this.brokerType = brokerType;
            return this;
        }

        public Builder brokerUrl(final String brokerUrl) {
            this.brokerUrl = brokerUrl;
            return this;
        }

        public Builder brokerUser(final String brokerUser) {
            this.brokerUser = brokerUser;
            return this;
        }

        public Builder brokerPassword(final String brokerPassword) {
            this.brokerPassword = brokerPassword;
            return this;
        }

        public UpdateMqBrokerInput build() {
            return new UpdateMqBrokerInput(this);
        }
    }
}
