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
 * @author Karl Dahlgren
 * @since 1.0
 */
public final class UpdateCurrentMqMockResponseSequenceIndexInput implements Input {

    private final String projectId;
    private final String channelId;
    private final Integer currentResponseSequenceIndex;

    public UpdateCurrentMqMockResponseSequenceIndexInput(final Builder builder) {
        this.projectId = Objects.requireNonNull(builder.projectId, "projectId");
        this.channelId = Objects.requireNonNull(builder.channelId, "channelId");
        this.currentResponseSequenceIndex = Objects.requireNonNull(builder.currentResponseSequenceIndex, "currentResponseSequenceIndex");
    }

    public String getChannelId() {
        return channelId;
    }

    public Integer getCurrentResponseSequenceIndex() {
        return currentResponseSequenceIndex;
    }

    public String getProjectId() {
        return projectId;
    }


    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        final UpdateCurrentMqMockResponseSequenceIndexInput that = (UpdateCurrentMqMockResponseSequenceIndexInput) o;
        return Objects.equals(projectId, that.projectId)
                && Objects.equals(channelId, that.channelId)
                && Objects.equals(currentResponseSequenceIndex, that.currentResponseSequenceIndex);
    }

    @Override
    public int hashCode() {
        return Objects.hash(projectId, channelId, currentResponseSequenceIndex);
    }

    @Override
    public String toString() {
        return "UpdateCurrentMqMockResponseSequenceIndexInput{"
                + "projectId=" + projectId
                + ", channelId=" + channelId
                + ", currentResponseSequenceIndex=" + currentResponseSequenceIndex
                + '}';
    }

    public static Builder builder(){
        return new Builder();
    }

    public static class Builder {
        private String projectId;
        private String channelId;
        private Integer currentResponseSequenceIndex;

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

        public Builder currentResponseSequenceIndex(final Integer currentResponseSequenceIndex){
            this.currentResponseSequenceIndex = currentResponseSequenceIndex;
            return this;
        }

        public UpdateCurrentMqMockResponseSequenceIndexInput build(){
            return new UpdateCurrentMqMockResponseSequenceIndexInput(this);
        }
    }
}
