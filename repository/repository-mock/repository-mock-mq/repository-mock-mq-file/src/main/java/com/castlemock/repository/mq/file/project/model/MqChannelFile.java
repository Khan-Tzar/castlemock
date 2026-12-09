/*
 * Copyright 2024 Karl Dahlgren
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

package com.castlemock.repository.mq.file.project.model;

import com.castlemock.model.core.Saveable;
import com.castlemock.model.mock.mq.domain.MqChannelStatus;
import com.castlemock.model.mock.mq.domain.MqResponseStrategy;

import javax.xml.bind.annotation.XmlAccessType;
import javax.xml.bind.annotation.XmlAccessorType;
import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlRootElement;
import java.util.Objects;

@XmlRootElement(name = "mqChannel")
@XmlAccessorType(XmlAccessType.NONE)
public class MqChannelFile implements Saveable<String> {

    @XmlElement
    private String id;
    @XmlElement
    private String name;
    @XmlElement
    private String projectId;
    @XmlElement
    private MqResponseStrategy responseStrategy;
    @XmlElement
    private String identifier;
    @XmlElement
    private MqChannelStatus status;
    @XmlElement
    private Integer currentResponseSequenceIndex;

    @XmlElement
    private String replyDestination;

    @XmlElement
    private String requestDestination;
    @XmlElement
    private String defaultMockResponseId;
    @XmlElement
    private Boolean simulateNetworkDelay;
    @XmlElement
    private Long networkDelay;

    @XmlElement
    private Boolean topic;


    private MqChannelFile() {

    }

    private MqChannelFile(final Builder builder) {
        this.id = Objects.requireNonNull(builder.id, "id");
        this.name = Objects.requireNonNull(builder.name, "name");
        this.responseStrategy = Objects.requireNonNull(builder.responseStrategy, "responseStrategy");
        this.status = Objects.requireNonNull(builder.status, "status");
        this.currentResponseSequenceIndex = Objects.requireNonNull(builder.currentResponseSequenceIndex, "currentResponseSequenceIndex");
        this.projectId = Objects.requireNonNull(builder.projectId, "projectId");

        this.topic = builder.topic;
        this.simulateNetworkDelay = builder.simulateNetworkDelay;
        this.replyDestination = builder.replyDestination;
        this.requestDestination = builder.requestDestination;
        this.networkDelay = builder.networkDelay;
        this.defaultMockResponseId = builder.defaultMockResponseId;
    }

    @Override
    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getIdentifier() {
        return identifier;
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


    public Integer getCurrentResponseSequenceIndex() {
        return currentResponseSequenceIndex;
    }


    public String getReplyDestination() {
        return replyDestination;
    }

    public String getRequestDestination() {
        return requestDestination;
    }

    public Boolean getSimulateNetworkDelay() {
        return simulateNetworkDelay;
    }

    public Long getNetworkDelay() {
        return networkDelay;
    }


    public String getDefaultMockResponseId() {
        return defaultMockResponseId;
    }


    public Boolean getTopic() {
        return topic;
    }


    public static Builder builder() {
        return new Builder();
    }


    public static final class Builder {
        private String id;
        private String name;
        private String projectId;
        private MqResponseStrategy responseStrategy;
        private MqChannelStatus status;
        private Integer currentResponseSequenceIndex;
        private String replyDestination;
        private String requestDestination;
        private String defaultMockResponseId;
        private Boolean simulateNetworkDelay;
        private Long networkDelay;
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

        public Builder projectId(final String projectId) {
            this.projectId = projectId;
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

        public Builder defaultMockResponseId(final String defaultMockResponseId) {
            this.defaultMockResponseId = defaultMockResponseId;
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


        public Builder topic(final Boolean topic) {
            this.topic = topic;
            return this;
        }


        public MqChannelFile build() {
            return new MqChannelFile(this);
        }
    }
}