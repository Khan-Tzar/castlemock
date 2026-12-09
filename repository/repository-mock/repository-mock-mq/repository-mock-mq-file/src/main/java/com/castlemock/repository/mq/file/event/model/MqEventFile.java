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

package com.castlemock.repository.mq.file.event.model;

import com.castlemock.repository.core.file.event.model.EventFile;

import javax.xml.bind.annotation.XmlAccessType;
import javax.xml.bind.annotation.XmlAccessorType;
import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlRootElement;
import java.util.Objects;

@XmlRootElement(name = "mqEvent")
@XmlAccessorType(XmlAccessType.NONE)
public class MqEventFile extends EventFile {

    @XmlElement
    private MqRequestFile request;
    @XmlElement
    private MqResponseFile response;
    @XmlElement
    private String projectId;
    @XmlElement
    private String channelId;

    private MqEventFile() {

    }

    private MqEventFile(final Builder builder) {
        super(builder);
        this.request = Objects.requireNonNull(builder.request, "request");
        this.response = builder.response;
        this.projectId = Objects.requireNonNull(builder.projectId, "projectId");
        this.channelId = Objects.requireNonNull(builder.channelId, "channelId");
    }


    public MqRequestFile getRequest() {
        return request;
    }

    public MqResponseFile getResponse() {
        return response;
    }

    public String getProjectId() {
        return projectId;
    }


    public String getChannelId() {
        return channelId;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder extends EventFile.Builder<Builder> {

        private MqRequestFile request;
        private MqResponseFile response;
        private String projectId;
        private String channelId;

        private Builder() {

        }

        public Builder request(final MqRequestFile request) {
            this.request = request;
            return this;
        }

        public Builder response(final MqResponseFile response) {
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

        public MqEventFile build() {
            return new MqEventFile(this);
        }

    }

}