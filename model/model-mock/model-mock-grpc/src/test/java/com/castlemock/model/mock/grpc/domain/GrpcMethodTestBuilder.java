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

public final class GrpcMethodTestBuilder {

    private GrpcMethodTestBuilder() {

    }

    public static GrpcMethod.Builder builder(){
        return GrpcMethod.builder()
                .currentResponseSequenceIndex(0)
                .defaultBody("Default body")
                .defaultMockResponseId(null)
                .defaultResponseName(null)
                .forwardedEndpoint("Forwarded event")
                .id("GRPC OPERATION")
                .mockOnFailure(Boolean.FALSE)
                .mockResponses(List.of())
                .name("Grpc method name")
                .networkDelay(1000L)
                .protoServiceId("protoService id")
                .responseStrategy(GrpcResponseStrategy.SEQUENCE)
                .simulateNetworkDelay(Boolean.FALSE)
                .status(GrpcMethodStatus.MOCKED)
                .automaticForward(Boolean.FALSE);
    }

    public static GrpcMethod build() {
        return builder().build();

    }

}
