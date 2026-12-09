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

import com.castlemock.model.core.project.Project;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonPOJOBuilder;

import javax.xml.bind.annotation.XmlAccessType;
import javax.xml.bind.annotation.XmlAccessorType;
import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlElementWrapper;
import javax.xml.bind.annotation.XmlRootElement;
import javax.xml.bind.annotation.XmlTransient;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * The DTO class for the Project class
 * @author Karl Dahlgren
 * @since 1.0
 */
@XmlRootElement(name = "mqProject")
@XmlAccessorType(XmlAccessType.NONE)
@JsonDeserialize(builder = MqProject.Builder.class)
public class MqProject extends Project {

    @XmlElementWrapper(name = "channels")
    @XmlElement(name = "channel")
    private final List<MqChannel> channels;

    /** The kind of the broker; without it the project is not connected */
    @XmlElement
    private final MqBrokerType brokerType;

    /** The address of the broker: a JMS URL or the bootstrap servers of Kafka */
    @XmlElement
    private final String brokerUrl;

    @XmlElement
    private final String brokerUser;

    /** True when a password is kept for the broker. The password itself is never part of a project */
    @XmlTransient
    private final Boolean brokerPasswordSet;

    @XmlTransient
    private final Map<MqChannelStatus, Integer> statusCount;

    private MqProject(final Builder builder){
        super(builder);
        this.channels = Optional.ofNullable(builder.channels).orElseGet(List::of);
        this.brokerType = builder.brokerType;
        this.brokerUrl = builder.brokerUrl;
        this.brokerUser = builder.brokerUser;
        this.brokerPasswordSet = builder.brokerPasswordSet;
        this.statusCount = Optional.ofNullable(builder.statusCount).orElseGet(Map::of);
    }

    /**
     * Returns the channels of the project
     * @return The channels of the project
     */
    public List<MqChannel> getChannels() {
        return Optional.ofNullable(channels)
                .map(List::copyOf)
                .orElseGet(List::of);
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

    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    public Optional<Boolean> getBrokerPasswordSet() {
        return Optional.ofNullable(brokerPasswordSet);
    }

    /**
     * The status count is used in the GUI to inform the user on the channel status distribution.
     * @return The status counts.
     */

    public Map<MqChannelStatus, Integer> getStatusCount() {
        return Optional.ofNullable(statusCount)
                .map(Map::copyOf)
                .orElseGet(Map::of);
    }

    public static Builder builder() {
        return new Builder();
    }

    public Builder toBuilder() {
        return builder()
                .id(id)
                .name(name)
                .created(created)
                .updated(updated)
                .description(description)
                .ownerTeam(ownerTeam)
                .ownerOnly(ownerOnly)
                .brokerType(brokerType)
                .brokerUrl(brokerUrl)
                .brokerUser(brokerUser)
                .brokerPasswordSet(brokerPasswordSet)
                .channels(Optional.ofNullable(channels)
                        .map(channels -> channels.stream()
                                .map(MqChannel::toBuilder)
                                .map(MqChannel.Builder::build)
                                .collect(Collectors.toList()))
                        .orElse(null))
                .statusCount(Optional.ofNullable(statusCount)
                        .map(HashMap::new)
                        .orElse(null));
    }

    @JsonPOJOBuilder(withPrefix = "")
    public static final class Builder extends Project.Builder<Builder> {

        private List<MqChannel> channels;
        private MqBrokerType brokerType;
        private String brokerUrl;
        private String brokerUser;
        private Boolean brokerPasswordSet;
        private Map<MqChannelStatus, Integer> statusCount;

        private Builder() {
        }

        public Builder channels(final List<MqChannel> channels) {
            this.channels = channels;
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

        public Builder brokerPasswordSet(final Boolean brokerPasswordSet) {
            this.brokerPasswordSet = brokerPasswordSet;
            return this;
        }

        public Builder statusCount(final Map<MqChannelStatus, Integer> statusCount) {
            this.statusCount = statusCount;
            return this;
        }

        public MqProject build() {
            return new MqProject(this);
        }
    }
}
