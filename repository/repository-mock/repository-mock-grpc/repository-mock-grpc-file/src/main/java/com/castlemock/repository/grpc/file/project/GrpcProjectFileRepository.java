/*
 * Copyright 2015 Karl Dahlgren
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

import com.castlemock.model.mock.grpc.domain.GrpcProject;
import com.castlemock.repository.Profiles;
import com.castlemock.repository.core.file.project.AbstractProjectFileRepository;
import com.castlemock.repository.grpc.file.project.converter.GrpcProjectConverter;
import com.castlemock.repository.grpc.file.project.converter.GrpcProjectFileConverter;
import com.castlemock.repository.grpc.file.project.model.GrpcProjectFile;
import com.castlemock.repository.grpc.project.GrpcProjectRepository;
import com.google.common.base.Preconditions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * The class is an implementation of the file repository and provides the functionality to interact with the file system.
 * The repository is responsible for loading and saving grpc project from the file system. Each grpc project is stored as
 * a separate file. The class also contains the directory and the filename extension for the grpc project.
 * @author Karl Dahlgren
 * @since 1.0
 * @see GrpcProjectRepository
 */
@Repository
@Profile(Profiles.FILE)
public class GrpcProjectFileRepository extends AbstractProjectFileRepository<GrpcProjectFile, GrpcProject> implements GrpcProjectRepository {

    @Value(value = "${grpc.project.file.directory}")
    private String grpcProjectFileDirectory;
    @Value(value = "${grpc.project.file.extension}")
    private String grpcProjectFileExtension;
    @Value(value = "${grpc.protofile.file.directory}")
    private String grpcProtoFileFileDirectory;
    @Value(value = "${grpc.protofile.file.extension}")
    private String grpcProtoFileFileExtension;

    public GrpcProjectFileRepository() {
        super(GrpcProjectFileConverter::toGrpcProject, GrpcProjectConverter::toGrpcProjectFile);
    }

    /**
     * The method returns the directory for the specific file repository. The directory will be used to indicate
     * where files should be saved and loaded from.
     * @return The file directory where the files for the specific file repository could be saved and loaded from.
     */
    @Override
    protected String getFileDirectory() {
        return grpcProjectFileDirectory;
    }

    /**
     * The method returns the postfix for the file that the file repository is responsible for managing.
     * @return The file extension for the file type that the repository is responsible for managing .
     */
    @Override
    protected String getFileExtension() {
        return grpcProjectFileExtension;
    }

    /**
     * Finds a project by a given name
     * @param name The name of the project that should be retrieved
     * @return Returns a project with the provided name
     */
    @Override
    public Optional<GrpcProject> findGrpcProjectWithName(final String name) {
        Preconditions.checkNotNull(name, "Project name cannot be null");
        Preconditions.checkArgument(!name.isEmpty(), "Project name cannot be empty");
        return this.collection.values()
                .stream()
                .filter(project -> project.getName().equals(name))
                .findFirst()
                .map(GrpcProjectFileConverter::toGrpcProject);
    }

    /**
     * The method is responsible for controller that the type that is about the be saved to the file system is valid.
     * The method should check if the type contains all the necessary values and that the values are valid. This method
     * will always be called before a type is about to be saved. The main reason for why this is vital and done before
     * saving is to make sure that the type can be correctly saved to the file system, but also loaded from the
     * file system upon application startup. The method will throw an exception in case of the type not being acceptable.
     * @param grpcProject The instance of the type that will be checked and controlled before it is allowed to be saved on
     *             the file system.
     * @see #save
     */
    @Override
    protected void checkType(final GrpcProjectFile grpcProject) {

    }

    /**
     * Delete an instance that match the provided id
     * @param grpcProjectId The instance that matches the provided id will be deleted in the database
     */
    @Override
    public Optional<GrpcProject> delete(final String grpcProjectId) {
        Preconditions.checkNotNull(grpcProjectId, "Project id cannot be null");
        final GrpcProjectFile grpcProject = collection.get(grpcProjectId);

        if(grpcProject == null){
            throw new IllegalArgumentException("Unable to find a GRPC project with id " + grpcProjectId);
        }

        return super.delete(grpcProjectId);
    }

}
