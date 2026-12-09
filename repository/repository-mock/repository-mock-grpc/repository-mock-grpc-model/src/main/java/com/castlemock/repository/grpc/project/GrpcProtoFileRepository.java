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

import com.castlemock.model.mock.grpc.domain.GrpcProtoFile;
import com.castlemock.model.mock.grpc.domain.GrpcProtoFileType;
import com.castlemock.repository.Repository;

import java.util.Collection;
import java.util.List;


public interface GrpcProtoFileRepository extends Repository<GrpcProtoFile, String> {

    void deleteWithProjectId(String projectId);

    List<GrpcProtoFile> findWithProjectId(String projectId);

    /**
     * The method loads a resource that matching the search criteria and returns the result
     * @param grpcProtoFileId The id of the resource that will be loaded
     * @return Returns the loaded resource and returns it as a String.
     * @throws IllegalArgumentException IllegalArgumentException will be thrown jf no matching GRPC method was found
     * @see GrpcProtoFile
     * @since 1.16
     */
    String loadGrpcProtoFile(String grpcProtoFileId);


    /**
     * The method adds a new {@link GrpcProtoFile}.
     * @param grpcProtoFile The  instance of {@link GrpcProtoFile} that will be saved.
     * @param resource The raw resource
     * @return The saved {@link GrpcProtoFile}
     * @see GrpcProtoFile
     */
    GrpcProtoFile saveGrpcProtoFile(GrpcProtoFile grpcProtoFile, String resource);

    /**
     * The method returns a list of {@link GrpcProtoFile} that matches the
     * search criteria.
     * @param grpcProjectId The id of the project.
     * @param types The types of {@link GrpcProtoFile} that should be returned.
     * @return A list of {@link GrpcProtoFile} of the specific provided type.
     * All resources will be returned if the type is null.
     * @since 1.16
     */
    Collection<GrpcProtoFile> findGrpcProtoFiles(String grpcProjectId, GrpcProtoFileType... types);


    /**
     * Retrieve the {@link com.castlemock.model.mock.grpc.domain.GrpcProject} id
     * for the {@link GrpcProtoFile} with the provided id.
     * @param protoServiceId The id of the {@link GrpcProtoFile}.
     * @return The id of the project.
     * @since 1.20
     */
    String getProjectId(String protoServiceId);

}
