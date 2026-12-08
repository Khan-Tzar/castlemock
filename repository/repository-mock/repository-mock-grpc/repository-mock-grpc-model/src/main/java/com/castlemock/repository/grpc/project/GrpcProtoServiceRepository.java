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

import com.castlemock.model.mock.grpc.domain.GrpcProtoService;
import com.castlemock.repository.Repository;

import java.util.List;
import java.util.Optional;

public interface GrpcProtoServiceRepository extends Repository<GrpcProtoService, String> {

    void deleteWithProjectId(String projectId);

    List<GrpcProtoService> findWithProjectId(String projectId);

    /**
     * The method finds a {@link GrpcProtoService} with the provided name
     * @param grpcProtoServiceName The name of the {@link GrpcProtoService}
     * @return A {@link GrpcProtoService} that matches the provided search criteria.
     */
    Optional<GrpcProtoService> findWithName(String projectId, String grpcProtoServiceName);

    /**
     * The method finds a {@link GrpcProtoService} with the provided uri
     * @param uri The uri used by the {@link GrpcProtoService}
     * @return A {@link GrpcProtoService} that matches the provided search criteria.
     */
    Optional<GrpcProtoService> findWithUri(String projectId, String uri);

    /**
     * Retrieve the {@link com.castlemock.model.mock.grpc.domain.GrpcProject} id
     * for the {@link GrpcProtoService} with the provided id.
     * @param protoServiceId The id of the {@link GrpcProtoService}.
     * @return The id of the project.
     * @since 1.20
     */
    String getProjectId(String protoServiceId);
}
