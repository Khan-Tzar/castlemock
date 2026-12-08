/*
 * Copyright 2017 Karl Dahlgren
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
import com.castlemock.model.mock.grpc.domain.GrpcProtoFile;

import java.util.Objects;
import java.util.Optional;

/**
 * @author Karl Dahlgren
 * @since 1.16
 */
public final class ReadGrpcProtoFileOutput implements Output{

    private final GrpcProtoFile resource;

    private ReadGrpcProtoFileOutput(final Builder builder) {
        this.resource = builder.resource;
    }

    public Optional<GrpcProtoFile> getResource() {
        return Optional.ofNullable(resource);
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        final ReadGrpcProtoFileOutput that = (ReadGrpcProtoFileOutput) o;
        return Objects.equals(resource, that.resource);
    }

    @Override
    public int hashCode() {
        return Objects.hash(resource);
    }

    @Override
    public String toString() {
        return "ReadGrpcProtoFileOutput{"
                + "resource=" + resource
                + '}';
    }

    public static Builder builder(){
        return new Builder();
    }

    public static class Builder {
        private GrpcProtoFile resource;

        private Builder(){

        }

        public Builder resource(final GrpcProtoFile resource){
            this.resource = resource;
            return this;
        }

        public ReadGrpcProtoFileOutput build(){
            return new ReadGrpcProtoFileOutput(this);
        }
    }
}
