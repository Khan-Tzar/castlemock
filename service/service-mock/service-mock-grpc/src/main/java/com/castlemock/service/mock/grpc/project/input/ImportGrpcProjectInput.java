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

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
public final class ImportGrpcProjectInput implements Input {

    private final String projectRaw;
    private final String importerTeam;
    private final boolean importerAdmin;

    private ImportGrpcProjectInput(final Builder builder) {
        this.projectRaw = Objects.requireNonNull(builder.projectRaw, "projectRaw");
        this.importerTeam = builder.importerTeam;
        this.importerAdmin = builder.importerAdmin;
    }

    public String getProjectRaw() {
        return projectRaw;
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        final ImportGrpcProjectInput that = (ImportGrpcProjectInput) o;
        return Objects.equals(projectRaw, that.projectRaw)
                && Objects.equals(importerTeam, that.importerTeam)
                && Objects.equals(importerAdmin, that.importerAdmin);
    }

    @Override
    public int hashCode() {
        return Objects.hash(projectRaw, importerTeam, importerAdmin);
    }

    @Override
    public String toString() {
        return "ImportGrpcProjectInput{"
                + "projectRaw=" + projectRaw
                + ", importerTeam=" + importerTeam
                + ", importerAdmin=" + importerAdmin
                + '}';
    }

    /**
     * The team of the user who imports: the owner of the project when its file names none.
     */
    public String getImporterTeam() {
        return importerTeam;
    }

    /**
     * An administrator imports a project as it is in the file, with its edit setting.
     */
    public boolean isImporterAdmin() {
        return importerAdmin;
    }

    public static Builder builder(){
        return new Builder();
    }

    public static class Builder {
        private String projectRaw;
        private String importerTeam;
        private boolean importerAdmin = true;

        private Builder(){

        }

        public Builder projectRaw(final String projectRaw){
            this.projectRaw = projectRaw;
            return this;
        }

        public Builder importerTeam(final String importerTeam){
            this.importerTeam = importerTeam;
            return this;
        }

        public Builder importerAdmin(final boolean importerAdmin){
            this.importerAdmin = importerAdmin;
            return this;
        }

        public ImportGrpcProjectInput build(){
            return new ImportGrpcProjectInput(this);
        }
    }

}
