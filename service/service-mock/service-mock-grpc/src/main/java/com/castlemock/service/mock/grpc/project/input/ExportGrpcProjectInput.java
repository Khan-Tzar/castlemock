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
public final class ExportGrpcProjectInput implements Input {

    private final String projectId;
    private final boolean leaveOutMissing;

    private ExportGrpcProjectInput(final Builder builder) {
        this.projectId = Objects.requireNonNull(builder.projectId, "projectId");
        this.leaveOutMissing = builder.leaveOutMissing;
    }

    /** A resource whose file cannot be read is left out and named, instead of stopping the export (for a backup) */
    public boolean isLeaveOutMissing() {
        return leaveOutMissing;
    }

    public String getProjectId() {
        return projectId;
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        final ExportGrpcProjectInput that = (ExportGrpcProjectInput) o;
        return Objects.equals(projectId, that.projectId)
                && Objects.equals(leaveOutMissing, that.leaveOutMissing);
    }

    @Override
    public int hashCode() {
        return Objects.hash(projectId, leaveOutMissing);
    }

    @Override
    public String toString() {
        return "ExportGrpcProjectInput{"
                + "projectId=" + projectId
                + ", leaveOutMissing=" + leaveOutMissing
                + '}';
    }

    public static Builder builder(){
        return new Builder();
    }

    public static class Builder {
        private String projectId;
        private boolean leaveOutMissing;

        private Builder(){

        }

        public Builder projectId(final String projectId){
            this.projectId = projectId;
            return this;
        }

        public Builder leaveOutMissing(final boolean leaveOutMissing){
            this.leaveOutMissing = leaveOutMissing;
            return this;
        }

        public ExportGrpcProjectInput build(){
            return new ExportGrpcProjectInput(this);
        }
    }
}
