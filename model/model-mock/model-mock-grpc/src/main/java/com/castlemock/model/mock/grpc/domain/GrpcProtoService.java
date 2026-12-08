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
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
@XmlRootElement
@XmlAccessorType(XmlAccessType.NONE)
@JsonDeserialize(builder = GrpcProtoService.Builder.class)
public class GrpcProtoService {

    @XmlElement
    private final String id;

    @XmlElement
    private final String name;

    @XmlElement
    private final String uri;

    @XmlElement
    private final String projectId;

    @XmlTransient
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private final String invokeAddress;

    @XmlElementWrapper(name = "methods")
    @XmlElement(name = "method")
    private final List<GrpcMethod> methods;

    @XmlTransient
    private final Map<GrpcMethodStatus, Integer> statusCount;

    private GrpcProtoService(final Builder builder){
        this.id = Objects.requireNonNull(builder.id);
        this.name = Objects.requireNonNull(builder.name);
        this.uri = Objects.requireNonNull(builder.uri);
        this.projectId = Objects.requireNonNull(builder.projectId);
        this.invokeAddress = builder.invokeAddress;
        this.methods = Optional.ofNullable(builder.methods).orElseGet(List::of);
        this.statusCount = Optional.ofNullable(builder.statusCount).orElseGet(Map::of);
    }


    public String getId() {
        return id;
    }


    public List<GrpcMethod> getMethods() {
        return Optional.ofNullable(methods)
                .map(List::copyOf)
                .orElseGet(List::of);
    }


    public Map<GrpcMethodStatus, Integer> getStatusCount() {
        return Optional.ofNullable(statusCount)
                .map(Map::copyOf)
                .orElseGet(Map::of);
    }


    public String getName() {
        return name;
    }

    public String getUri() {
        return uri;
    }

    public String getProjectId() {
        return projectId;
    }

    public Optional<String> getInvokeAddress() {
        return Optional.ofNullable(invokeAddress);
    }

    public static Builder builder() {
        return new Builder();
    }

    public Builder toBuilder() {
        return builder()
                .id(this.id)
                .projectId(this.projectId)
                .invokeAddress(this.invokeAddress)
                .name(this.name)
                .uri(this.uri)
                .methods(Optional.ofNullable(this.methods)
                        .map(methods -> methods.stream()
                                .map(GrpcMethod::toBuilder)
                                .map(GrpcMethod.Builder::build)
                                .collect(Collectors.toList()))
                        .orElse(null))
                .statusCount(Optional.ofNullable(this.statusCount)
                        .map(HashMap::new)
                        .orElse(null));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        GrpcProtoService grpcProtoService = (GrpcProtoService) o;
        return Objects.equals(id, grpcProtoService.id) && Objects.equals(name, grpcProtoService.name) && Objects.equals(uri, grpcProtoService.uri) && Objects.equals(projectId, grpcProtoService.projectId) && Objects.equals(invokeAddress, grpcProtoService.invokeAddress) && Objects.equals(methods, grpcProtoService.methods) && Objects.equals(statusCount, grpcProtoService.statusCount);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name, uri, projectId, invokeAddress, methods, statusCount);
    }

    @Override
    public String toString() {
        return "GrpcProtoService{" +
                "id='" + id + '\'' +
                ", name='" + name + '\'' +
                ", uri='" + uri + '\'' +
                ", projectId='" + projectId + '\'' +
                ", invokeAddress='" + invokeAddress + '\'' +
                ", methods=" + methods +
                ", statusCount=" + statusCount +
                '}';
    }

    @JsonPOJOBuilder(withPrefix = "")
    public static final class Builder {
        private String id;
        private String name;
        private String uri;
        private String projectId;
        private String invokeAddress;
        private List<GrpcMethod> methods;
        private Map<GrpcMethodStatus, Integer> statusCount;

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

        public Builder uri(final String uri) {
            this.uri = uri;
            return this;
        }

        public Builder projectId(final String projectId) {
            this.projectId = projectId;
            return this;
        }

        public Builder methods(final List<GrpcMethod> methods) {
            this.methods = methods;
            return this;
        }

        public Builder invokeAddress(final String invokeAddress) {
            this.invokeAddress = invokeAddress;
            return this;
        }

        public Builder statusCount(final Map<GrpcMethodStatus, Integer> statusCount) {
            this.statusCount = statusCount;
            return this;
        }

        public GrpcProtoService build() {
            return new GrpcProtoService(this);
        }
    }
}
