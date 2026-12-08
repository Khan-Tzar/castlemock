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

package com.castlemock.repository.grpc.file.event.converter;

import com.castlemock.model.mock.grpc.domain.GrpcRequest;
import com.castlemock.repository.core.file.http.converter.HttpHeaderFileConverter;
import com.castlemock.repository.grpc.file.event.model.GrpcRequestFile;

import java.util.stream.Collectors;

public final class GrpcRequestFileConverter {

    private GrpcRequestFileConverter() {

    }

    public static GrpcRequest toGrpcRequest(final GrpcRequestFile grpcRequestFile) {
        return GrpcRequest.builder()
                .body(grpcRequestFile.getBody())
                .envelope(grpcRequestFile.getEnvelope())
                .contentType(grpcRequestFile.getContentType())
                .uri(grpcRequestFile.getUri())
                .httpMethod(grpcRequestFile.getHttpMethod())
                .methodName(grpcRequestFile.getMethodName())
                .grpcVersion(grpcRequestFile.getGrpcVersion())
                .httpHeaders(grpcRequestFile.getHttpHeaders()
                        .stream()
                        .map(HttpHeaderFileConverter::toHttpHeader)
                        .collect(Collectors.toSet()))
                .methodIdentifier(GrpcMethodIdentifierFileConverter
                        .toGrpcMethodIdentifier(grpcRequestFile.getMethodIdentifier()))
                .build();
    }

}
