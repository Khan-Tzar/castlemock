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

import java.util.Objects;
import java.util.Optional;

/**
 * A call of a client: the full name of the service and the name of the method, and the
 * project the caller named, if it named one.
 *
 * @since 2.1
 */
public final class IdentifyGrpcMethodInput implements Input {

    private final String projectId;
    private final String serviceName;
    private final String methodName;

    private IdentifyGrpcMethodInput(final Builder builder) {
        this.serviceName = Objects.requireNonNull(builder.serviceName, "serviceName");
        this.methodName = Objects.requireNonNull(builder.methodName, "methodName");
        this.projectId = builder.projectId;
    }

    /** The id or the name of the project the caller asked for. */
    public Optional<String> getProjectId() {
        return Optional.ofNullable(projectId);
    }

    public String getServiceName() {
        return serviceName;
    }

    public String getMethodName() {
        return methodName;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {

        private String projectId;
        private String serviceName;
        private String methodName;

        private Builder() {
        }

        public Builder projectId(final String projectId) {
            this.projectId = projectId;
            return this;
        }

        public Builder serviceName(final String serviceName) {
            this.serviceName = serviceName;
            return this;
        }

        public Builder methodName(final String methodName) {
            this.methodName = methodName;
            return this;
        }

        public IdentifyGrpcMethodInput build() {
            return new IdentifyGrpcMethodInput(this);
        }
    }
}
