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

package com.castlemock.service.mock.grpc.project.input;

import com.castlemock.model.core.Input;

import java.util.Objects;
import java.util.Optional;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
public final class UpdateGrpcProjectInput implements Input {

    private final String projectId;
    private final String name;
    private final String description;
    private final String ownerTeam;
    private final Boolean ownerOnly;

    private UpdateGrpcProjectInput(final Builder builder) {
        this.projectId = Objects.requireNonNull(builder.projectId, "projectId");
        this.name = Objects.requireNonNull(builder.name, "name");
        this.description = builder.description;
        this.ownerTeam = builder.ownerTeam;
        this.ownerOnly = builder.ownerOnly;
    }

    public String getProjectId() {
        return projectId;
    }

    public String getName() {
        return name;
    }

    public Optional<String> getDescription() {
        return Optional.ofNullable(description);
    }

    /**
     * The owner team. Null when it was not given, which leaves it as it is; an empty text takes the owner away.
     */
    public String getOwnerTeam() {
        return ownerTeam;
    }

    /**
     * Only the owner team changes the project. Null when it was not given, which leaves it as it is.
     */
    public Boolean getOwnerOnly() {
        return ownerOnly;
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        final UpdateGrpcProjectInput that = (UpdateGrpcProjectInput) o;
        return Objects.equals(projectId, that.projectId)
                && Objects.equals(name, that.name)
                && Objects.equals(description, that.description)
                && Objects.equals(ownerTeam, that.ownerTeam)
                && Objects.equals(ownerOnly, that.ownerOnly);
    }

    @Override
    public int hashCode() {
        return Objects.hash(projectId, name, description, ownerTeam, ownerOnly);
    }

    @Override
    public String toString() {
        return "UpdateGrpcProjectInput{"
                + "projectId=" + projectId
                + ", name=" + name
                + ", description=" + description
                + ", ownerTeam=" + ownerTeam
                + ", ownerOnly=" + ownerOnly
                + '}';
    }

    public static Builder builder(){
        return new Builder();
    }

    public static class Builder {

        private String projectId;
        private String name;
        private String description;
        private String ownerTeam;
        private Boolean ownerOnly;

        private Builder(){

        }

        public Builder projectId(final String projectId){
            this.projectId = projectId;
            return this;
        }

        public Builder name(final String name){
            this.name = name;
            return this;
        }

        public Builder description(final String description){
            this.description = description;
            return this;
        }

        public Builder ownerTeam(final String ownerTeam) {
            this.ownerTeam = ownerTeam;
            return this;
        }

        public Builder ownerOnly(final Boolean ownerOnly) {
            this.ownerOnly = ownerOnly;
            return this;
        }

        public UpdateGrpcProjectInput build(){
            return new UpdateGrpcProjectInput(this);
        }
    }
}
