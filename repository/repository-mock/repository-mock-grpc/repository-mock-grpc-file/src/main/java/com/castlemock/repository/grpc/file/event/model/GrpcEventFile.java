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

package com.castlemock.repository.grpc.file.event.model;

import com.castlemock.repository.core.file.event.model.EventFile;

import javax.xml.bind.annotation.XmlAccessType;
import javax.xml.bind.annotation.XmlAccessorType;
import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlRootElement;
import java.util.Objects;

@XmlRootElement(name = "grpcEvent")
@XmlAccessorType(XmlAccessType.NONE)
public class GrpcEventFile extends EventFile {

    @XmlElement
    private GrpcRequestFile request;
    @XmlElement
    private GrpcResponseFile response;
    @XmlElement
    private String projectId;
    @XmlElement
    private String protoServiceId;
    @XmlElement
    private String methodId;

    private GrpcEventFile() {

    }

    private GrpcEventFile(final Builder builder) {
        super(builder);
        this.request = Objects.requireNonNull(builder.request, "request");
        this.response = builder.response;
        this.projectId = Objects.requireNonNull(builder.projectId, "projectId");
        this.protoServiceId = Objects.requireNonNull(builder.protoServiceId, "protoServiceId");
        this.methodId = Objects.requireNonNull(builder.methodId, "methodId");
    }


    public GrpcRequestFile getRequest() {
        return request;
    }

    public GrpcResponseFile getResponse() {
        return response;
    }

    public String getProjectId() {
        return projectId;
    }

    public String getProtoServiceId() {
        return protoServiceId;
    }

    public String getMethodId() {
        return methodId;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder extends EventFile.Builder<Builder> {

        private GrpcRequestFile request;
        private GrpcResponseFile response;
        private String projectId;
        private String protoServiceId;
        private String methodId;

        private Builder() {

        }

        public Builder request(final GrpcRequestFile request) {
            this.request = request;
            return this;
        }

        public Builder response(final GrpcResponseFile response) {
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

        public GrpcEventFile build() {
            return new GrpcEventFile(this);
        }

    }

}