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

package com.castlemock.web.core.model.project;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonPOJOBuilder;

import javax.xml.bind.annotation.XmlAccessType;
import javax.xml.bind.annotation.XmlAccessorType;
import javax.xml.bind.annotation.XmlRootElement;
import java.util.Objects;
import java.util.Optional;

@XmlRootElement
@XmlAccessorType(XmlAccessType.NONE)
@JsonDeserialize(builder = UpdateProjectRequest.Builder.class)
public class UpdateProjectRequest {

    private final String name;
    private final String description;
    private final String ownerTeam;
    private final Boolean ownerOnly;

    private UpdateProjectRequest(final Builder builder){
        this.name = Objects.requireNonNull(builder.name, "name");
        this.description = builder.description;
        this.ownerTeam = builder.ownerTeam;
        this.ownerOnly = builder.ownerOnly;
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
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        UpdateProjectRequest that = (UpdateProjectRequest) o;
        return Objects.equals(name, that.name) &&
                Objects.equals(description, that.description);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, description);
    }

    @Override
    public String toString() {
        return "CreateProjectRequest{" +
                "name='" + name + '\'' +
                ", description='" + description + '\'' +
                '}';
    }

    public static Builder builder() {
        return new Builder();
    }

    @JsonPOJOBuilder(withPrefix = "")
    public static final class Builder {
        private String name;
        private String description;
        private String ownerTeam;
        private Boolean ownerOnly;

        private Builder() {
        }

        public Builder name(final String name) {
            this.name = name;
            return this;
        }

        public Builder description(final String description) {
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

        public UpdateProjectRequest build() {
            return new UpdateProjectRequest(this);
        }
    }
}
