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

package com.castlemock.service.mock.grpc.project.output;

import com.castlemock.model.core.Output;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
public final class ExportGrpcProjectOutput implements Output{

    private final String project;
    private final List<String> leftOut;

    private ExportGrpcProjectOutput(final Builder builder) {
        this.project = builder.project;
        this.leftOut = builder.leftOut == null ? List.of() : List.copyOf(builder.leftOut);
    }

    /** The resources that could not be read and are not in the export, one sentence each */
    public List<String> getLeftOut() {
        return leftOut;
    }

    public Optional<String> getProject() {
        return Optional.ofNullable(project);
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        final ExportGrpcProjectOutput that = (ExportGrpcProjectOutput) o;
        return Objects.equals(project, that.project)
                && Objects.equals(leftOut, that.leftOut);
    }

    @Override
    public int hashCode() {
        return Objects.hash(project, leftOut);
    }

    @Override
    public String toString() {
        return "ExportGrpcProjectOutput{"
                + "project=" + project
                + ", leftOut=" + leftOut
                + '}';
    }

    public static Builder builder(){
        return new Builder();
    }

    public static class Builder {
        private String project;
        private List<String> leftOut;

        private Builder(){

        }

        public Builder project(final String project){
            this.project = project;
            return this;
        }

        public Builder leftOut(final List<String> leftOut){
            this.leftOut = leftOut;
            return this;
        }

        public ExportGrpcProjectOutput build(){
            return new ExportGrpcProjectOutput(this);
        }
    }
}
