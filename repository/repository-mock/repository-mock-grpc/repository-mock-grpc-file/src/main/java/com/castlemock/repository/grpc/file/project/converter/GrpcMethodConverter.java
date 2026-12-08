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

package com.castlemock.repository.grpc.file.project.converter;

import com.castlemock.repository.core.file.rule.ResponseRuleFile;
import com.castlemock.model.mock.grpc.domain.GrpcMethod;
import com.castlemock.repository.grpc.file.project.model.GrpcMethodFile;

public final class GrpcMethodConverter {

    private GrpcMethodConverter() {

    }

    public static GrpcMethodFile toGrpcMethodFile(final GrpcMethod grpcMethod) {
        return GrpcMethodFile.builder()
                .id(grpcMethod.getId())
                .name(grpcMethod.getName())
                .protoServiceId(grpcMethod.getProtoServiceId())
                .responseStrategy(grpcMethod.getResponseStrategy())
                .status(grpcMethod.getStatus())
                .defaultBody(grpcMethod.getDefaultBody()
                        .orElse(null))
                .currentResponseSequenceIndex(grpcMethod.getCurrentResponseSequenceIndex())
                .forwardedEndpoint(grpcMethod.getForwardedEndpoint()
                        .orElse(null))
                .outputType(grpcMethod.getOutputType()
                        .orElse(null))
                .inputType(grpcMethod.getInputType()
                        .orElse(null))
                .defaultMockResponseId(grpcMethod.getDefaultMockResponseId()
                        .orElse(null))
                .simulateNetworkDelay(grpcMethod.getSimulateNetworkDelay()
                        .orElse(null))
                .networkDelay(grpcMethod.getNetworkDelay()
                        .orElse(null))
                .mockOnFailure(grpcMethod.getMockOnFailure()
                        .orElse(null))
                .responseRules(ResponseRuleFile.ofRules(grpcMethod.getResponseRules()))
                .automaticForward(grpcMethod.getAutomaticForward()
                        .orElse(null))
                .serverStreaming(grpcMethod.getServerStreaming()
                        .orElse(null))
                .clientStreaming(grpcMethod.getClientStreaming()
                        .orElse(null))
                .build();
    }

}
