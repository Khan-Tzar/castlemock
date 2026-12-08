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

package com.castlemock.model.mock.grpc;

import com.castlemock.model.core.ExportContainer;
import com.castlemock.model.mock.grpc.domain.GrpcMockResponse;
import com.castlemock.model.mock.grpc.domain.GrpcMethod;
import com.castlemock.model.mock.grpc.domain.GrpcProtoService;
import com.castlemock.model.mock.grpc.domain.GrpcProject;
import com.castlemock.model.mock.grpc.domain.GrpcProtoFile;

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
public class GrpcExportContainer extends ExportContainer {

    @XmlElement
    private GrpcProject project;

    @XmlElementWrapper(name = "protoServices")
    @XmlElement(name = "protoService")
    private List<GrpcProtoService> protoServices;

    @XmlElementWrapper(name = "resources")
    @XmlElement(name = "resource")
    private List<GrpcProtoFile> resources;

    @XmlElementWrapper(name = "methods")
    @XmlElement(name = "method")
    private List<GrpcMethod> methods;

    @XmlElementWrapper(name = "mockResponses")
    @XmlElement(name = "mockResponse")
    private List<GrpcMockResponse> mockResponses;

    private GrpcExportContainer() {

    }

    private GrpcExportContainer(final Builder builder) {
        this.project = Objects.requireNonNull(builder.project, "project");
        this.protoServices = Optional.ofNullable(builder.protoServices).orElseGet(List::of);
        this.resources = Optional.ofNullable(builder.resources).orElseGet(List::of);
        this.methods = Optional.ofNullable(builder.methods).orElseGet(List::of);
        this.mockResponses = Optional.ofNullable(builder.mockResponses).orElseGet(List::of);
    }

    public GrpcProject getProject() {
        return project;
    }


    public List<GrpcProtoService> getProtoServices() {
        return Optional.ofNullable(protoServices)
                .map(List::copyOf)
                .orElseGet(List::of);
    }


    public List<GrpcProtoFile> getResources() {
        return Optional.ofNullable(resources)
                .map(List::copyOf)
                .orElseGet(List::of);
    }


    public List<GrpcMethod> getMethods() {
        return Optional.ofNullable(methods)
                .map(List::copyOf)
                .orElseGet(List::of);
    }


    public List<GrpcMockResponse> getMockResponses() {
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
        final GrpcExportContainer that = (GrpcExportContainer) o;
        return Objects.equals(project, that.project)
                && Objects.equals(protoServices, that.protoServices)
                && Objects.equals(resources, that.resources)
                && Objects.equals(methods, that.methods)
                && Objects.equals(mockResponses, that.mockResponses);
    }

    @Override
    public int hashCode() {
        return Objects.hash(project, protoServices, resources, methods, mockResponses);
    }

    @Override
    public String toString() {
        return "GrpcExportContainer{"
                + "project=" + project
                + ", protoServices=" + protoServices
                + ", resources=" + resources
                + ", methods=" + methods
                + ", mockResponses=" + mockResponses
                + '}';
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private GrpcProject project;
        private List<GrpcProtoService> protoServices;
        private List<GrpcProtoFile> resources;
        private List<GrpcMethod> methods;
        private List<GrpcMockResponse> mockResponses;

        private Builder() {
        }

        public Builder project(final GrpcProject project) {
            this.project = project;
            return this;
        }

        public Builder protoServices(final List<GrpcProtoService> protoServices) {
            this.protoServices = protoServices;
            return this;
        }

        public Builder resources(final List<GrpcProtoFile> resources) {
            this.resources = resources;
            return this;
        }

        public Builder methods(final List<GrpcMethod> methods) {
            this.methods = methods;
            return this;
        }

        public Builder mockResponses(final List<GrpcMockResponse> mockResponses) {
            this.mockResponses = mockResponses;
            return this;
        }

        public GrpcExportContainer build() {
            return new GrpcExportContainer(this);
        }
    }
}
