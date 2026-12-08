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

package com.castlemock.web.mock.grpc.model;

public final class UpdateGrpcProtoServiceRequestTestBuilder {

    private UpdateGrpcProtoServiceRequestTestBuilder() {

    }

    public static UpdateGrpcProtoServiceRequest.Builder builder() {
        return UpdateGrpcProtoServiceRequest.builder()
                .uri("http://localhost:8080/");
    }

    public static UpdateGrpcProtoServiceRequest build() {
        return builder().build();
    }

}
