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
import com.castlemock.model.mock.grpc.domain.GrpcMethod;

import java.util.Objects;
import java.util.Optional;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
public final class UpdateGrpcMethodOutput implements Output {

    private final GrpcMethod method;

    private UpdateGrpcMethodOutput(final Builder builder) {
        this.method = builder.method;
    }

    public Optional<GrpcMethod> getMethod() {
        return Optional.ofNullable(method);
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        final UpdateGrpcMethodOutput that = (UpdateGrpcMethodOutput) o;
        return Objects.equals(method, that.method);
    }

    @Override
    public int hashCode() {
        return Objects.hash(method);
    }

    @Override
    public String toString() {
        return "UpdateGrpcMethodOutput{"
                + "method=" + method
                + '}';
    }

    public static Builder builder(){
        return new Builder();
    }

    public static class Builder {
        private GrpcMethod method;

        private Builder(){

        }

        public Builder method(final GrpcMethod method){
            this.method = method;
            return this;
        }

        public UpdateGrpcMethodOutput build(){
            return new UpdateGrpcMethodOutput(this);
        }
    }
}
