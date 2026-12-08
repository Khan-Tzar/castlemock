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

package com.castlemock.model.mock.grpc.domain;

import java.util.List;
import java.util.Map;

public final class GrpcProtoServiceTestBuilder {


    private GrpcProtoServiceTestBuilder() {

    }

    public static GrpcProtoService.Builder builder(){
        return GrpcProtoService.builder()
                .id("GRPC PORT")
                .invokeAddress("grpcproject")
                .name("Grpc protoService name")
                .methods(List.of())
                .projectId("GRPC PROJECT")
                .statusCount(Map.of())
                .uri( "UrlPath");
    }

    public static GrpcProtoService build() {
        return builder().build();
    }

}
