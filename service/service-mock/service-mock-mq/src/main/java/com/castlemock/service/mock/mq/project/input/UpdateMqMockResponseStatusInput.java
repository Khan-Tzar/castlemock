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
import com.castlemock.model.mock.mq.domain.MqMockResponseStatus;

import java.util.Objects;

/**
 * @author Karl Dahlgren
 * @since 1.52
 */
public final class UpdateMqMockResponseStatusInput implements Input {

    private final String projectId;
    private final String channelId;
    private final String mockResponseId;
    private final MqMockResponseStatus mockResponseStatus;

    public UpdateMqMockResponseStatusInput(final Builder builder) {
        this.projectId = Objects.requireNonNull(builder.projectId, "projectId");
        this.channelId = Objects.requireNonNull(builder.channelId, "channelId");
        this.mockResponseId = Objects.requireNonNull(builder.mockResponseId, "mockResponseId");
        this.mockResponseStatus = Objects.requireNonNull(builder.mockResponseStatus, "mockResponseStatus");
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

    public MqMockResponseStatus getMockResponseStatus() {
        return mockResponseStatus;
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        final UpdateMqMockResponseStatusInput that = (UpdateMqMockResponseStatusInput) o;
        return Objects.equals(projectId, that.projectId)
                && Objects.equals(channelId, that.channelId)
                && Objects.equals(mockResponseId, that.mockResponseId)
                && Objects.equals(mockResponseStatus, that.mockResponseStatus);
    }

    @Override
    public int hashCode() {
        return Objects.hash(projectId, channelId, mockResponseId, mockResponseStatus);
    }

    @Override
    public String toString() {
        return "UpdateMqMockResponseStatusInput{"
                + "projectId=" + projectId
                + ", channelId=" + channelId
                + ", mockResponseId=" + mockResponseId
                + ", mockResponseStatus=" + mockResponseStatus
                + '}';
    }

    public static Builder builder(){
        return new Builder();
    }

    public static class Builder {
        private String projectId;
        private String channelId;
        private String mockResponseId;
        private MqMockResponseStatus mockResponseStatus;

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

        public Builder mockResponseStatus(final MqMockResponseStatus mockResponseStatus){
            this.mockResponseStatus = mockResponseStatus;
            return this;
        }

        public UpdateMqMockResponseStatusInput build(){
            return new UpdateMqMockResponseStatusInput(this);
        }
    }
}
