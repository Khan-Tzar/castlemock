/*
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

import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * The .proto files of a project, uploaded for the first time or again.
 *
 * @since 2.1
 */
public final class CreateGrpcProtoServicesInput implements Input {

    private final String projectId;
    private final Boolean generateResponse;
    private final Map<String, String> protoFiles;

    private CreateGrpcProtoServicesInput(final Builder builder) {
        this.projectId = Objects.requireNonNull(builder.projectId, "projectId");
        this.protoFiles = Map.copyOf(Objects.requireNonNull(builder.protoFiles, "protoFiles"));
        this.generateResponse = builder.generateResponse;
    }

    public String getProjectId() {
        return projectId;
    }

    /**
     * The text of every .proto file, by its path. They replace the files of the project.
     */
    public Map<String, String> getProtoFiles() {
        return protoFiles;
    }

    public Optional<Boolean> getGenerateResponse() {
        return Optional.ofNullable(generateResponse);
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        final CreateGrpcProtoServicesInput that = (CreateGrpcProtoServicesInput) o;
        return Objects.equals(projectId, that.projectId)
                && Objects.equals(generateResponse, that.generateResponse)
                && Objects.equals(protoFiles, that.protoFiles);
    }

    @Override
    public int hashCode() {
        return Objects.hash(projectId, generateResponse, protoFiles);
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {

        private String projectId;
        private Boolean generateResponse;
        private Map<String, String> protoFiles;

        private Builder() {
        }

        public Builder projectId(final String projectId) {
            this.projectId = projectId;
            return this;
        }

        public Builder generateResponse(final Boolean generateResponse) {
            this.generateResponse = generateResponse;
            return this;
        }

        public Builder protoFiles(final Map<String, String> protoFiles) {
            this.protoFiles = protoFiles;
            return this;
        }

        public CreateGrpcProtoServicesInput build() {
            return new CreateGrpcProtoServicesInput(this);
        }
    }
}
