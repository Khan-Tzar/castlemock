/*
 * Copyright 2018 Karl Dahlgren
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

package com.castlemock.model.mock.mq;

import com.castlemock.model.core.ExportContainer;
import com.castlemock.model.mock.mq.domain.MqMockResponse;
import com.castlemock.model.mock.mq.domain.MqChannel;
import com.castlemock.model.mock.mq.domain.MqProject;

import javax.xml.bind.annotation.XmlAccessType;
import javax.xml.bind.annotation.XmlAccessorType;
import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlElementWrapper;
import javax.xml.bind.annotation.XmlRootElement;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * @author Karl Dahlgren
 * @since 1.20
 */
@XmlRootElement
@XmlAccessorType(XmlAccessType.NONE)
public class MqExportContainer extends ExportContainer {

    @XmlElement
    private MqProject project;

    @XmlElementWrapper(name = "channels")
    @XmlElement(name = "channel")
    private List<MqChannel> channels;

    @XmlElementWrapper(name = "mockResponses")
    @XmlElement(name = "mockResponse")
    private List<MqMockResponse> mockResponses;

    private MqExportContainer() {

    }

    private MqExportContainer(final Builder builder) {
        this.project = Objects.requireNonNull(builder.project, "project");
        this.channels = Optional.ofNullable(builder.channels).orElseGet(List::of);
        this.mockResponses = Optional.ofNullable(builder.mockResponses).orElseGet(List::of);
    }

    public MqProject getProject() {
        return project;
    }


    public List<MqChannel> getChannels() {
        return Optional.ofNullable(channels)
                .map(List::copyOf)
                .orElseGet(List::of);
    }


    public List<MqMockResponse> getMockResponses() {
        return Optional.ofNullable(mockResponses)
                .map(List::copyOf)
                .orElseGet(List::of);
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        final MqExportContainer that = (MqExportContainer) o;
        return Objects.equals(project, that.project)
                && Objects.equals(channels, that.channels)
                && Objects.equals(mockResponses, that.mockResponses);
    }

    @Override
    public int hashCode() {
        return Objects.hash(project, channels, mockResponses);
    }

    @Override
    public String toString() {
        return "MqExportContainer{"
                + "project=" + project
                + ", channels=" + channels
                + ", mockResponses=" + mockResponses
                + '}';
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private MqProject project;
        private List<MqChannel> channels;
        private List<MqMockResponse> mockResponses;

        private Builder() {
        }

        public Builder project(final MqProject project) {
            this.project = project;
            return this;
        }

        public Builder channels(final List<MqChannel> channels) {
            this.channels = channels;
            return this;
        }

        public Builder mockResponses(final List<MqMockResponse> mockResponses) {
            this.mockResponses = mockResponses;
            return this;
        }

        public MqExportContainer build() {
            return new MqExportContainer(this);
        }
    }
}
