/*
 * Copyright 2018 Karl Dahlgren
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

package com.castlemock.repository.grpc.project;

import com.castlemock.model.core.http.HttpMethod;
import com.castlemock.model.mock.grpc.domain.GrpcMethod;
import com.castlemock.model.mock.grpc.domain.GrpcMethodIdentifier;
import com.castlemock.model.mock.grpc.domain.GrpcVersion;
import com.castlemock.repository.Repository;

import java.util.List;
import java.util.Optional;

public interface GrpcMethodRepository extends Repository<GrpcMethod, String> {

    void deleteWithProtoServiceId(String protoServiceId);

    List<GrpcMethod> findWithProtoServiceId(String protoServiceId);

    /**
     * The method provides the functionality to find a GRPC method with a specific name
     * @param grpcProtoServiceId The id of the GRPC protoService.
     * @param grpcMethodName The name of the GRPC method that should be retrieved
     * @return A GRPC method that matches the search criteria. If no GRPC method matches the provided
     * name then null will be returned.
     */
    Optional<GrpcMethod> findWithName(String grpcProtoServiceId, String grpcMethodName);

    /**
     * Find a {@link GrpcMethod} with a provided {@link HttpMethod}, {@link GrpcVersion}
     * and an identifier.
     * @param protoServiceId The id of the protoService
     * @param method The HTTP method
     * @param version The GRPC version
     * @param methodIdentifier The identifier
     * @return A {@link GrpcMethod} that matches the provided search criteria.
     */
    Optional<GrpcMethod> findWithMethodAndVersionAndIdentifier(String protoServiceId, HttpMethod method,
                                                        GrpcVersion version,
                                                        GrpcMethodIdentifier methodIdentifier);

    /**
     * Retrieve the {@link com.castlemock.model.mock.grpc.domain.GrpcProtoService} id
     * for the {@link GrpcMethod} with the provided id.
     * @param methodId The id of the {@link GrpcMethod}.
     * @return The id of the protoService.
     * @since 1.20
     */
    String getProtoServiceId(String methodId);

}
