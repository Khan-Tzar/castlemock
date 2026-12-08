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

public final class GrpcMethodFileConverter {

    private GrpcMethodFileConverter() {

    }

    public static GrpcMethod toGrpcMethod(final GrpcMethodFile grpcMethodFile) {
        return GrpcMethod.builder()
                .id(grpcMethodFile.getId())
                .name(grpcMethodFile.getName())
                .protoServiceId(grpcMethodFile.getProtoServiceId())
                .responseStrategy(grpcMethodFile.getResponseStrategy())
                .methodIdentifier(GrpcMethodIdentifierFileConverter
                        .toGrpcMethodIdentifier(grpcMethodFile.getMethodIdentifier()))
                .status(grpcMethodFile.getStatus())
                .httpMethod(grpcMethodFile.getHttpMethod())
                .grpcVersion(grpcMethodFile.getGrpcVersion())
                .defaultBody(grpcMethodFile.getDefaultBody())
                .currentResponseSequenceIndex(grpcMethodFile.getCurrentResponseSequenceIndex())
                .forwardedEndpoint(grpcMethodFile.getForwardedEndpoint())
                .originalEndpoint(grpcMethodFile.getOriginalEndpoint())
                .defaultMockResponseId(grpcMethodFile.getDefaultMockResponseId())
                .simulateNetworkDelay(grpcMethodFile.getSimulateNetworkDelay())
                .networkDelay(grpcMethodFile.getNetworkDelay())
                .mockOnFailure(grpcMethodFile.getMockOnFailure())
                .identifyStrategy(grpcMethodFile.getIdentifyStrategy())
                .responseRules(ResponseRuleFile.toRules(grpcMethodFile.getResponseRules()))
                .automaticForward(grpcMethodFile.getAutomaticForward())
                .build();
    }

}
