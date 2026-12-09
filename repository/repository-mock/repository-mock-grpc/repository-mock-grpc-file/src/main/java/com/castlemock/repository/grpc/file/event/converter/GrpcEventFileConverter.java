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

import com.castlemock.model.mock.grpc.domain.GrpcEvent;
import com.castlemock.repository.core.file.event.converter.EventFileConverter;
import com.castlemock.repository.grpc.file.event.model.GrpcEventFile;

import java.util.Optional;

public final class GrpcEventFileConverter {

    private GrpcEventFileConverter() {

    }

    public static GrpcEvent toGrpcEvent(final GrpcEventFile grpcEventFile) {
        return EventFileConverter.toEvent(grpcEventFile, GrpcEvent.builder())
                .projectId(grpcEventFile.getProjectId())
                .protoServiceId(grpcEventFile.getProtoServiceId())
                .methodId(grpcEventFile.getMethodId())
                .request(GrpcRequestFileConverter.toGrpcRequest(grpcEventFile.getRequest()))
                .response(Optional.ofNullable(grpcEventFile.getResponse())
                        .map(GrpcResponseFileConverter::toGrpcResponse)
                        .orElse(null))
                .build();
    }
}
