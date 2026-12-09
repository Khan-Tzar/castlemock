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
import java.util.Set;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
public final class DuplicateMqMockResponsesInput implements Input {

    private final String projectId;
    private final String channelId;
    private final Set<String> mockResponseIds;

    public DuplicateMqMockResponsesInput(final Builder builder) {
        this.projectId = Objects.requireNonNull(builder.projectId, "projectId");
        this.channelId = Objects.requireNonNull(builder.channelId, "channelId");
        this.mockResponseIds = Objects.requireNonNull(builder.mockResponseIds, "mockResponseIds");
    }

    public String getProjectId() {
        return projectId;
    }


    public String getChannelId() {
        return channelId;
    }

    public Set<String> getMockResponseIds() {
        return mockResponseIds;
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        final DuplicateMqMockResponsesInput that = (DuplicateMqMockResponsesInput) o;
        return Objects.equals(projectId, that.projectId)
                && Objects.equals(channelId, that.channelId)
                && Objects.equals(mockResponseIds, that.mockResponseIds);
    }

    @Override
    public int hashCode() {
        return Objects.hash(projectId, channelId, mockResponseIds);
    }

    @Override
    public String toString() {
        return "DuplicateMqMockResponsesInput{"
                + "projectId=" + projectId
                + ", channelId=" + channelId
                + ", mockResponseIds=" + mockResponseIds
                + '}';
    }

    public static Builder builder(){
        return new Builder();
    }

    public static class Builder {

        private String projectId;
        private String channelId;
        private Set<String> mockResponseIds;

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

        public Builder mockResponseIds(final Set<String> mockResponseIds){
            this.mockResponseIds = mockResponseIds;
            return this;
        }

        public DuplicateMqMockResponsesInput build(){
            return new DuplicateMqMockResponsesInput(this);
        }
    }
}
