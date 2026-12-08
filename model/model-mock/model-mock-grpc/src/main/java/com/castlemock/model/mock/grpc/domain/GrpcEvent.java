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

package com.castlemock.model.mock.grpc.domain;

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
public class GrpcEvent extends Event {

    @XmlElement
    private final GrpcRequest request;

    @XmlElement
    private final GrpcResponse response;

    @XmlElement
    private final String projectId;

    @XmlElement
    private final String protoServiceId;

    @XmlElement
    private final String methodId;


    private GrpcEvent(final Builder builder){
        super(builder);
        this.request = Objects.requireNonNull(builder.request, "request");
        this.response = builder.response;
        this.projectId = Objects.requireNonNull(builder.projectId, "projectId");
        this.protoServiceId = Objects.requireNonNull(builder.protoServiceId, "protoServiceId");
        this.methodId = Objects.requireNonNull(builder.methodId, "methodId");
    }

    /**
     * Returns the GRPC request
     * @return The GRPC request
     */

    public GrpcRequest getRequest() {
        return request;
    }

    /**
     * Returns the GRPC response variable
     * @return The GRPC response variable. The GRPC response will be null if the event has not yet finished
     */
    public Optional<GrpcResponse> getResponse() {
        return Optional.ofNullable(response);
    }

    /**
     * Returns the GRPC method id
     * @return The GRPC method id
     */
    public String getMethodId() {
        return methodId;
    }

    /**
     * The GRPC project id is used to identify the project for which the
     * event spans from
     * @return The id of the project which the event affected
     */
    public String getProjectId() {
        return projectId;
    }


    /**
     * The GRPC protoService id is used to identify the protoService for which the
     * event spans from
     * @return The id of the protoService which the event affected
     */
    public String getProtoServiceId() {
        return protoServiceId;
    }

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
                .callbacks(this.callbacks)
                .protoServiceId(this.protoServiceId)
                .methodId(this.methodId)
                .request(this.request)
                .response(this.response)
                .projectId(this.projectId);
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        final GrpcEvent event = (GrpcEvent) o;
        return Objects.equals(request, event.request) && Objects.equals(response, event.response) && Objects.equals(projectId, event.projectId) && Objects.equals(protoServiceId, event.protoServiceId) && Objects.equals(methodId, event.methodId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(request, response, projectId, protoServiceId, methodId);
    }

    @Override
    public String toString() {
        return "GrpcEvent{" +
                "request=" + request +
                ", response=" + response +
                ", projectId='" + projectId + '\'' +
                ", protoServiceId='" + protoServiceId + '\'' +
                ", methodId='" + methodId + '\'' +
                ", id='" + id + '\'' +
                ", resourceName='" + resourceName + '\'' +
                ", startDate=" + startDate +
                ", endDate=" + endDate +
                '}';
    }

    @JsonPOJOBuilder(withPrefix = "")
    public static final class Builder extends Event.Builder<Builder> {

        private GrpcRequest request;
        private GrpcResponse response;
        private String projectId;
        private String protoServiceId;
        private String methodId;

        private Builder() {
        }

        public Builder request(final GrpcRequest request) {
            this.request = request;
            return this;
        }

        public Builder response(final GrpcResponse response) {
            this.response = response;
            return this;
        }

        public Builder projectId(final String projectId) {
            this.projectId = projectId;
            return this;
        }

        public Builder protoServiceId(final String protoServiceId) {
            this.protoServiceId = protoServiceId;
            return this;
        }

        public Builder methodId(final String methodId) {
            this.methodId = methodId;
            return this;
        }

        public GrpcEvent build() {
            return new GrpcEvent(this);
        }
    }
}
