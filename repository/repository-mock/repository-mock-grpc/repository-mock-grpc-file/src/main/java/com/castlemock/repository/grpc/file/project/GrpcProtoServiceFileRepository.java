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


package com.castlemock.repository.grpc.file.project;

import com.castlemock.model.mock.grpc.domain.GrpcProtoService;
import com.castlemock.model.mock.grpc.domain.GrpcProject;
import com.castlemock.repository.Profiles;
import com.castlemock.repository.core.file.FileRepository;
import com.castlemock.repository.grpc.file.project.converter.GrpcProtoServiceConverter;
import com.castlemock.repository.grpc.file.project.converter.GrpcProtoServiceFileConverter;
import com.castlemock.repository.grpc.file.project.model.GrpcProtoServiceFile;
import com.castlemock.repository.grpc.project.GrpcProtoServiceRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@Profile(Profiles.FILE)
public class GrpcProtoServiceFileRepository extends FileRepository<GrpcProtoServiceFile, GrpcProtoService, String> implements GrpcProtoServiceRepository {

    @Value(value = "${grpc.protoservice.file.directory}")
    private String fileDirectory;
    @Value(value = "${grpc.protoservice.file.extension}")
    private String fileExtension;

    public GrpcProtoServiceFileRepository() {
        super(GrpcProtoServiceFileConverter::toGrpcProtoServiceFile, GrpcProtoServiceConverter::toGrpcProtoService);
    }

    /**
     * The method returns the directory for the specific file repository. The directory will be used to indicate
     * where files should be saved and loaded from. The method is abstract and every subclass is responsible for
     * overriding the method and provided the directory for their corresponding file type.
     *
     * @return The file directory where the files for the specific file repository could be saved and loaded from.
     */
    @Override
    protected String getFileDirectory() {
        return fileDirectory;
    }

    /**
     * The method returns the postfix for the file that the file repository is responsible for managing.
     * The method is abstract and every subclass is responsible for overriding the method and provided the postfix
     * for their corresponding file type.
     *
     * @return The file extension for the file type that the repository is responsible for managing .
     */
    @Override
    protected String getFileExtension() {
        return fileExtension;
    }

    /**
     * The method is responsible for controller that the type that is about the be saved to the file system is valid.
     * The method should check if the type contains all the necessary values and that the values are valid. This method
     * will always be called before a type is about to be saved. The main reason for why this is vital and done before
     * saving is to make sure that the type can be correctly saved to the file system, but also loaded from the
     * file system upon application startup. The method will throw an exception in case of the type not being acceptable.
     *
     * @param type The instance of the type that will be checked and controlled before it is allowed to be saved on
     *             the file system.
     * @see #save
     */
    @Override
    protected void checkType(final GrpcProtoServiceFile type) {

    }

    @Override
    public void deleteWithProjectId(final String projectId) {
        this.collection.values()
                .stream()
                .filter(protoService -> protoService.getProjectId().equals(projectId))
                .map(GrpcProtoServiceFile::getId)
                .toList()
                .forEach(this::delete);
    }

    @Override
    public List<GrpcProtoService> findWithProjectId(final String projectId) {
        return this.collection.values()
                .stream()
                .filter(protoService -> protoService.getProjectId().equals(projectId))
                .map(GrpcProtoServiceFileConverter::toGrpcProtoServiceFile)
                .toList();
    }

    /**
     * The method finds a {@link GrpcProtoService} with the provided name
     * @param grpcProtoServiceName The name of the {@link GrpcProtoService}
     * @return A {@link GrpcProtoService} that matches the provided search criteria.
     */
    @Override
    public Optional<GrpcProtoService> findWithName(final String projectId, final String grpcProtoServiceName) {
        return this.collection.values()
                .stream()
                .filter(protoService -> protoService.getProjectId().equals(projectId))
                .filter(protoService -> protoService.getName().equals(grpcProtoServiceName))
                .findFirst()
                .map(GrpcProtoServiceFileConverter::toGrpcProtoServiceFile);
    }

    /**
     * The method finds a {@link GrpcProtoService} with the provided uri
     *
     * @param uri       The uri used by the {@link GrpcProtoService}
     * @return A {@link GrpcProtoService} that matches the provided search criteria.
     */
    @Override
    public Optional<GrpcProtoService> findWithUri(final String projectId, final String uri) {
        return this.collection.values()
                .stream()
                .filter(protoService -> protoService.getProjectId().equals(projectId))
                .filter(protoService -> protoService.getUri().equals(uri))
                .findFirst()
                .map(GrpcProtoServiceFileConverter::toGrpcProtoServiceFile);
    }

    /**
     * Retrieve the {@link GrpcProject} id
     * for the {@link GrpcProtoService} with the provided id.
     *
     * @param protoServiceId The id of the {@link GrpcProtoService}.
     * @return The id of the project.
     * @since 1.20
     */
    @Override
    public String getProjectId(final String protoServiceId) {
        final GrpcProtoServiceFile protoServiceFile = this.collection.get(protoServiceId);

        if(protoServiceFile == null){
            throw new IllegalArgumentException("Unable to find a protoService with the following id: " + protoServiceId);
        }
        return protoServiceFile.getProjectId();
    }



}
