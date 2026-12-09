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

import com.castlemock.model.core.project.Project;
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
@XmlRootElement(name = "grpcProject")
@XmlAccessorType(XmlAccessType.NONE)
@JsonDeserialize(builder = GrpcProject.Builder.class)
public class GrpcProject extends Project {

    @XmlElementWrapper(name = "protoServices")
    @XmlElement(name = "protoService")
    private final List<GrpcProtoService> protoServices;

    @XmlElementWrapper(name = "resources")
    @XmlElement(name = "resource")
    private final List<GrpcProtoFile> resources;

    @XmlTransient
    private final Map<GrpcMethodStatus, Integer> statusCount;

    private GrpcProject(final Builder builder){
        super(builder);
        this.protoServices = Optional.ofNullable(builder.protoServices).orElseGet(List::of);
        this.resources = Optional.ofNullable(builder.resources).orElseGet(List::of);
        this.statusCount = Optional.ofNullable(builder.statusCount).orElseGet(Map::of);
    }

    /**
     * Returns all the GRPC protoServices
     * @return The GRPC protoServices for the GRPC project
     */
    public List<GrpcProtoService> getProtoServices() {
        return Optional.ofNullable(protoServices)
                .map(List::copyOf)
                .orElseGet(List::of);
    }

    /**
     * Returns all the GRPC resources
     * @return The GRPC resources for the GRPC resources
     */
    public List<GrpcProtoFile> getResources() {
        return Optional.ofNullable(resources)
                .map(List::copyOf)
                .orElseGet(List::of);
    }

    /**
     * The status count is used in the GUI to information the user on the GRPC method status distribution.
     * @return The status counts.
     */

    public Map<GrpcMethodStatus, Integer> getStatusCount() {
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
                .protoServices(Optional.ofNullable(protoServices)
                        .map(protoServices -> protoServices.stream()
                                .map(GrpcProtoService::toBuilder)
                                .map(GrpcProtoService.Builder::build)
                                .collect(Collectors.toList()))
                        .orElse(null))
                .resources(Optional.ofNullable(resources)
                        .map(protoServices -> protoServices.stream()
                                .map(GrpcProtoFile::toBuilder)
                                .map(GrpcProtoFile.Builder::build)
                                .collect(Collectors.toList()))
                        .orElse(null))
                .statusCount(Optional.ofNullable(statusCount)
                        .map(HashMap::new)
                        .orElse(null));
    }

    @JsonPOJOBuilder(withPrefix = "")
    public static final class Builder extends Project.Builder<Builder> {

        private List<GrpcProtoService> protoServices;
        private List<GrpcProtoFile> resources;
        private Map<GrpcMethodStatus, Integer> statusCount;

        private Builder() {
        }


        public Builder protoServices(final List<GrpcProtoService> protoServices) {
            this.protoServices = protoServices;
            return this;
        }

        public Builder resources(final List<GrpcProtoFile> resources) {
            this.resources = resources;
            return this;
        }

        public Builder statusCount(final Map<GrpcMethodStatus, Integer> statusCount) {
            this.statusCount = statusCount;
            return this;
        }

        public GrpcProject build() {
            return new GrpcProject(this);
        }
    }
}
