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

import com.castlemock.repository.core.file.http.converter.MockCallbackConverter;
import com.castlemock.model.mock.grpc.domain.GrpcMockResponse;
import com.castlemock.repository.core.file.http.converter.HttpHeaderConverter;
import com.castlemock.repository.grpc.file.project.model.GrpcMockResponseFile;

import java.util.stream.Collectors;

public final class GrpcMockResponseConverter {

    private GrpcMockResponseConverter() {

    }

    public static GrpcMockResponseFile toGrpcMockResponseFile(final GrpcMockResponse grpcMockResponse) {
        return GrpcMockResponseFile.builder()
                .id(grpcMockResponse.getId())
                .body(grpcMockResponse.getBody())
                .usingExpressions(grpcMockResponse.getUsingExpressions()
                        .orElse(null))
                .usingAdvancedTemplate(grpcMockResponse.getUsingAdvancedTemplate()
                        .orElse(null))
                .statusMessage(grpcMockResponse.getStatusMessage()
                        .orElse(null))
                .status(grpcMockResponse.getStatus())
                .methodId(grpcMockResponse.getMethodId())
                .statusCode(grpcMockResponse.getStatusCode())
                .name(grpcMockResponse.getName())
                .httpHeaders(grpcMockResponse.getHttpHeaders()
                        .stream()
                        .map(HttpHeaderConverter::toHttpHeaderFile)
                        .collect(Collectors.toList()))
                .callbacks(MockCallbackConverter.toFiles(grpcMockResponse.getCallbacks()))
                .jsonPathExpressions(grpcMockResponse.getJsonPathExpressions()
                        .stream()
                        .map(GrpcJsonPathExpressionConverter::toGrpcJsonPathExpressionFile)
                        .collect(Collectors.toList()))
                .metadataQueries(grpcMockResponse.getMetadataQueries()
                        .stream()
                        .map(GrpcMetadataQueryConverter::toGrpcMetadataQueryFile)
                        .collect(Collectors.toList()))
                .build();
    }
}
