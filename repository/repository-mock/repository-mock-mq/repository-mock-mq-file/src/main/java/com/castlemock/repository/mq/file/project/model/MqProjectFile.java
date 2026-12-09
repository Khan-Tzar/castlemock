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

import com.castlemock.repository.core.file.project.model.ProjectFile;

import javax.xml.bind.annotation.XmlAccessType;
import javax.xml.bind.annotation.XmlAccessorType;
import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlRootElement;

@XmlRootElement(name = "mqProject")
@XmlAccessorType(XmlAccessType.NONE)
public class MqProjectFile extends ProjectFile {

    /** ARTEMIS, ACTIVEMQ or KAFKA. The password of the broker is not part of this file */
    @XmlElement
    private String brokerType;

    @XmlElement
    private String brokerUrl;

    @XmlElement
    private String brokerUser;

    private MqProjectFile() {

    }

    private MqProjectFile(final Builder builder) {
        super(builder);
        this.brokerType = builder.brokerType;
        this.brokerUrl = builder.brokerUrl;
        this.brokerUser = builder.brokerUser;
    }

    public String getBrokerType() {
        return brokerType;
    }

    public String getBrokerUrl() {
        return brokerUrl;
    }

    public String getBrokerUser() {
        return brokerUser;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder extends ProjectFile.Builder<Builder> {

        private String brokerType;
        private String brokerUrl;
        private String brokerUser;

        public Builder brokerType(final String brokerType) {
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

        public MqProjectFile build() {
            return new MqProjectFile(this);
        }

    }

}