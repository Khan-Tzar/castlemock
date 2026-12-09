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

package com.castlemock.model.mock.grpc;

import com.castlemock.model.mock.grpc.domain.GrpcMockResponseTestBuilder;
import com.castlemock.model.mock.grpc.domain.GrpcMethodTestBuilder;
import com.castlemock.model.mock.grpc.domain.GrpcProtoServiceTestBuilder;
import com.castlemock.model.mock.grpc.domain.GrpcProjectTestBuilder;
import com.castlemock.model.mock.grpc.domain.GrpcProtoFileTestBuilder;

import java.util.List;

public final class GrpcExportContainerTestBuilder {

    private GrpcExportContainerTestBuilder() {

    }

    public static GrpcExportContainer.Builder builder() {
        return GrpcExportContainer.builder()
                .project(GrpcProjectTestBuilder.builder().build())
                .protoServices(List.of(GrpcProtoServiceTestBuilder.builder().build()))
                .methods(List.of(GrpcMethodTestBuilder.builder().build()))
                .mockResponses(List.of(GrpcMockResponseTestBuilder.builder().build()))
                .resources(List.of(GrpcProtoFileTestBuilder.builder().build()));
    }

    public static GrpcExportContainer build() {
        return builder().build();
    }

}
