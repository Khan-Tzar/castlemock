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

package com.castlemock.repository.mq.file.project;

import com.castlemock.model.mock.mq.domain.MqProject;
import com.castlemock.repository.Profiles;
import com.castlemock.repository.core.file.project.AbstractProjectFileRepository;
import com.castlemock.repository.mq.file.project.converter.MqProjectConverter;
import com.castlemock.repository.mq.file.project.converter.MqProjectFileConverter;
import com.castlemock.repository.mq.file.project.model.MqProjectFile;
import com.castlemock.repository.mq.project.MqProjectRepository;
import com.google.common.base.Preconditions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * The class is an implementation of the file repository and provides the functionality to interact with the file system.
 * The repository is responsible for loading and saving mq project from the file system. Each mq project is stored as
 * a separate file. The class also contains the directory and the filename extension for the mq project.
 * @author Karl Dahlgren
 * @since 1.0
 * @see MqProjectRepository
 */
@Repository
@Profile(Profiles.FILE)
public class MqProjectFileRepository extends AbstractProjectFileRepository<MqProjectFile, MqProject> implements MqProjectRepository {

    @Value(value = "${mq.project.file.directory}")
    private String mqProjectFileDirectory;
    @Value(value = "${mq.project.file.extension}")
    private String mqProjectFileExtension;

    public MqProjectFileRepository() {
        super(MqProjectFileConverter::toMqProject, MqProjectConverter::toMqProjectFile);
    }

    /**
     * The method returns the directory for the specific file repository. The directory will be used to indicate
     * where files should be saved and loaded from.
     * @return The file directory where the files for the specific file repository could be saved and loaded from.
     */
    @Override
    protected String getFileDirectory() {
        return mqProjectFileDirectory;
    }

    /**
     * The method returns the postfix for the file that the file repository is responsible for managing.
     * @return The file extension for the file type that the repository is responsible for managing .
     */
    @Override
    protected String getFileExtension() {
        return mqProjectFileExtension;
    }

    /**
     * Finds a project by a given name
     * @param name The name of the project that should be retrieved
     * @return Returns a project with the provided name
     */
    @Override
    public Optional<MqProject> findMqProjectWithName(final String name) {
        Preconditions.checkNotNull(name, "Project name cannot be null");
        Preconditions.checkArgument(!name.isEmpty(), "Project name cannot be empty");
        return this.collection.values()
                .stream()
                .filter(project -> project.getName().equals(name))
                .findFirst()
                .map(MqProjectFileConverter::toMqProject);
    }

    /**
     * The method is responsible for controller that the type that is about the be saved to the file system is valid.
     * The method should check if the type contains all the necessary values and that the values are valid. This method
     * will always be called before a type is about to be saved. The main reason for why this is vital and done before
     * saving is to make sure that the type can be correctly saved to the file system, but also loaded from the
     * file system upon application startup. The method will throw an exception in case of the type not being acceptable.
     * @param mqProject The instance of the type that will be checked and controlled before it is allowed to be saved on
     *             the file system.
     * @see #save
     */
    @Override
    protected void checkType(final MqProjectFile mqProject) {

    }

    /**
     * Delete an instance that match the provided id
     * @param mqProjectId The instance that matches the provided id will be deleted in the database
     */
    @Override
    public Optional<MqProject> delete(final String mqProjectId) {
        Preconditions.checkNotNull(mqProjectId, "Project id cannot be null");
        final MqProjectFile mqProject = collection.get(mqProjectId);

        if(mqProject == null){
            throw new IllegalArgumentException("Unable to find a message queue project with id " + mqProjectId);
        }

        return super.delete(mqProjectId);
    }

}
