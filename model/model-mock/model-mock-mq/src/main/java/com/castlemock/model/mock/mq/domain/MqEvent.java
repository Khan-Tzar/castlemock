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

import com.castlemock.model.core.event.Event;
import com.fasterxml.jackson.databind.annotation.JsonPOJOBuilder;

import javax.xml.bind.annotation.XmlAccessType;
import javax.xml.bind.annotation.XmlAccessorType;
import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlRootElement;
import java.util.Objects;
import java.util.Optional;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
@XmlRootElement
@XmlAccessorType(XmlAccessType.NONE)
public class MqEvent extends Event {

    @XmlElement
    private final MqRequest request;

    @XmlElement
    private final MqResponse response;

    @XmlElement
    private final String projectId;

    @XmlElement
    private final String channelId;


    private MqEvent(final Builder builder){
        super(builder);
        this.request = Objects.requireNonNull(builder.request, "request");
        this.response = builder.response;
        this.projectId = Objects.requireNonNull(builder.projectId, "projectId");
        this.channelId = Objects.requireNonNull(builder.channelId, "channelId");
    }

    /**
     * Returns the MQ request
     * @return The MQ request
     */

    public MqRequest getRequest() {
        return request;
    }

    /**
     * Returns the MQ response variable
     * @return The MQ response variable. The MQ response will be null if the event has not yet finished
     */
    public Optional<MqResponse> getResponse() {
        return Optional.ofNullable(response);
    }

    /**
     * Returns the channel id
     * @return The channel id
     */
    public String getChannelId() {
        return channelId;
    }

    /**
     * The message queue project id is used to identify the project for which the
     * event spans from
     * @return The id of the project which the event affected
     */
    public String getProjectId() {
        return projectId;
    }


    /**
     * The MQ protoService id is used to identify the protoService for which the
     * event spans from
     * @return The id of the protoService which the event affected
     */

    public static Builder builder() {
        return new Builder();
    }

    public Builder toBuilder() {
        return builder()
                .id(this.id)
                .startDate(this.startDate)
                .endDate(this.endDate)
                .resourceName(this.resourceName)
                .caller(this.caller)
                .chosenBy(this.chosenBy)
                .fault(this.fault)
                .definition(this.definition)
                .channelId(this.channelId)
                .request(this.request)
                .response(this.response)
                .projectId(this.projectId);
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        final MqEvent that = (MqEvent) o;
        return Objects.equals(request, that.request)
                && Objects.equals(response, that.response)
                && Objects.equals(projectId, that.projectId)
                && Objects.equals(channelId, that.channelId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(request, response, projectId, channelId);
    }

    @Override
    public String toString() {
        return "MqEvent{"
                + "request=" + request
                + ", response=" + response
                + ", projectId=" + projectId
                + ", channelId=" + channelId
                + '}';
    }

    @JsonPOJOBuilder(withPrefix = "")
    public static final class Builder extends Event.Builder<Builder> {

        private MqRequest request;
        private MqResponse response;
        private String projectId;
        private String channelId;

        private Builder() {
        }

        public Builder request(final MqRequest request) {
            this.request = request;
            return this;
        }

        public Builder response(final MqResponse response) {
            this.response = response;
            return this;
        }

        public Builder projectId(final String projectId) {
            this.projectId = projectId;
            return this;
        }


        public Builder channelId(final String channelId) {
            this.channelId = channelId;
            return this;
        }

        public MqEvent build() {
            return new MqEvent(this);
        }
    }
}
