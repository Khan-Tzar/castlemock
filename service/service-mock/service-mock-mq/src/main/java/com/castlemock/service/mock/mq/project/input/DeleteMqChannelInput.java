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

/**
 * @since 2.2
 */
public final class DeleteMqChannelInput implements Input {

    private final String projectId;
    private final String channelId;

    private DeleteMqChannelInput(final Builder builder) {
        this.projectId = Objects.requireNonNull(builder.projectId, "projectId");
        this.channelId = Objects.requireNonNull(builder.channelId, "channelId");
    }

    public String getProjectId() {
        return projectId;
    }

    public String getChannelId() {
        return channelId;
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        final DeleteMqChannelInput that = (DeleteMqChannelInput) o;
        return Objects.equals(projectId, that.projectId)
                && Objects.equals(channelId, that.channelId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(projectId, channelId);
    }

    @Override
    public String toString() {
        return "DeleteMqChannelInput{"
                + "projectId=" + projectId
                + ", channelId=" + channelId
                + '}';
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {

        private String projectId;
        private String channelId;

        private Builder() {
        }

        public Builder projectId(final String projectId) {
            this.projectId = projectId;
            return this;
        }

        public Builder channelId(final String channelId) {
            this.channelId = channelId;
            return this;
        }

        public DeleteMqChannelInput build() {
            return new DeleteMqChannelInput(this);
        }
    }
}
