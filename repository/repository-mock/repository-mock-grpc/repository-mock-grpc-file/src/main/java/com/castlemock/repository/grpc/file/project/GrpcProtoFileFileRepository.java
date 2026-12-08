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

import com.castlemock.model.mock.grpc.domain.GrpcProject;
import com.castlemock.model.mock.grpc.domain.GrpcProtoFile;
import com.castlemock.model.mock.grpc.domain.GrpcProtoFileType;
import com.castlemock.repository.Profiles;
import com.castlemock.repository.core.file.FileRepository;
import com.castlemock.repository.core.file.FileRepositorySupport;
import com.castlemock.repository.grpc.file.project.converter.GrpcProtoFileConverter;
import com.castlemock.repository.grpc.file.project.converter.GrpcProtoFileFileConverter;
import com.castlemock.repository.grpc.file.project.model.GrpcProtoFileFile;
import com.castlemock.repository.grpc.project.GrpcProtoFileRepository;
import com.google.common.base.Preconditions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import java.io.File;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Repository
@Profile(Profiles.FILE)
public class GrpcProtoFileFileRepository extends FileRepository<GrpcProtoFileFile, GrpcProtoFile, String> implements GrpcProtoFileRepository {

    private static final String WSDL_DIRECTORY = "wsdl";
    private static final String SCHEMA_DIRECTORY = "schema";

    @Value(value = "${grpc.protofile.file.directory}")
    private String fileDirectory;
    @Value(value = "${grpc.protofile.file.extension}")
    private String fileExtension;

    private static final Logger LOGGER = LoggerFactory.getLogger(GrpcProtoFileFileRepository.class);

    @Autowired
    private FileRepositorySupport fileRepositorySupport;

    public GrpcProtoFileFileRepository() {
        super(GrpcProtoFileFileConverter::toGrpcProtoFile, GrpcProtoFileConverter::toGrpcProtoFileFile);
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
    protected void checkType(final GrpcProtoFileFile type) {

    }

    @Override
    public void deleteWithProjectId(final String projectId) {
        this.collection.values()
                .stream()
                .filter(resource -> resource.getProjectId().equals(projectId))
                .map(GrpcProtoFileFile::getId)
                .toList()
                .forEach(this::delete);
    }

    @Override
    public List<GrpcProtoFile> findWithProjectId(final String projectId) {
        return this.collection.values()
                .stream()
                .filter(resource -> resource.getProjectId().equals(projectId))
                .map(GrpcProtoFileFileConverter::toGrpcProtoFile)
                .collect(Collectors.toList());
    }

    /**
     * The method loads a resource that matching the search criteria and returns the result
     *
     * @param grpcProtoFileId The id of the resource that will be loaded
     * @return Returns the loaded resource and returns it as a String.
     * @throws IllegalArgumentException IllegalArgumentException will be thrown jf no matching GRPC method was found
     * @see GrpcProtoFile
     * @since 1.16
     */
    @Override
    public String loadGrpcProtoFile(final String grpcProtoFileId) {
        Preconditions.checkNotNull(grpcProtoFileId, "Resource id cannot be null");
        final GrpcProtoFileFile grpcProtoFile = this.collection.get(grpcProtoFileId);
        String path = this.fileDirectory + File.separator;

        if(GrpcProtoFileType.WSDL.equals(grpcProtoFile.getType())){
            path += WSDL_DIRECTORY;
        } else if(GrpcProtoFileType.SCHEMA.equals(grpcProtoFile.getType())){
            path += SCHEMA_DIRECTORY;
        }

        final File file = new File(path, grpcProtoFile.getId() + this.fileExtension);
        if(!file.isFile()){
            // A record whose file is gone: said once by the caller, not as an error with a stack trace here
            throw new IllegalStateException("the file of its content is missing (" + file.getPath() + ")");
        }
        return fileRepositorySupport.load(path, grpcProtoFile.getId() +
                this.fileExtension);
    }

    /**
     * The method adds a new {@link GrpcProtoFile}.
     *
     * @param grpcProtoFile The  instance of {@link GrpcProtoFile} that will be saved.
     * @param resource        The raw resource
     * @return The saved {@link GrpcProtoFile}
     * @see GrpcProtoFile
     */
    @Override
    public GrpcProtoFile saveGrpcProtoFile(final GrpcProtoFile grpcProtoFile, final String resource) {
        final GrpcProtoFileFile resourceFile = GrpcProtoFileConverter.toGrpcProtoFileFile(grpcProtoFile);
        // The content is written as a part of the same save, so that the history gets one change
        // with the content in it
        return save(resourceFile, () -> {
            if(resource != null) {
                try {
                    this.fileRepositorySupport.save(contentDirectory(resourceFile), resourceFile.getId() + this.fileExtension, resource);
                } catch (Exception e){
                    LOGGER.error("Unable to upload GRPC resource", e);
                }
            }
        });
    }

    /**
     * Delete an instance that match the provided id
     * @param id The instance that matches the provided id will be deleted in the database
     */
    private String contentDirectory(final GrpcProtoFileFile grpcProtoFile){
        String path = this.fileDirectory + File.separator;
        if(GrpcProtoFileType.WSDL.equals(grpcProtoFile.getType())){
            path += WSDL_DIRECTORY;
        } else if(GrpcProtoFileType.SCHEMA.equals(grpcProtoFile.getType())){
            path += SCHEMA_DIRECTORY;
        }
        return path;
    }

    /** The content of the WSDL or schema, kept in the history next to the resource itself */
    @Override
    protected String attachment(final String id) {
        final GrpcProtoFileFile grpcProtoFile = this.collection.get(id);
        if(grpcProtoFile == null){
            return null;
        }
        return this.fileRepositorySupport.read(contentDirectory(grpcProtoFile) + File.separator + id + this.fileExtension);
    }

    @Override
    protected void restoreAttachment(final String id, final String attachment) {
        final GrpcProtoFileFile grpcProtoFile = this.collection.get(id);
        if(grpcProtoFile != null){
            this.fileRepositorySupport.save(contentDirectory(grpcProtoFile), id + this.fileExtension, attachment);
        }
    }

    @Override
    public Optional<GrpcProtoFile> delete(final String id) {
        Preconditions.checkNotNull(id, "Resource id cannot be null");

        final com.castlemock.repository.history.RepositoryChangeListener.State before = stateBefore(id);
        GrpcProtoFileFile grpcProtoFile = this.collection.remove(id);

        if(grpcProtoFile != null){
            String path = this.fileDirectory + File.separator;

            if(GrpcProtoFileType.WSDL.equals(grpcProtoFile.getType())){
                path += WSDL_DIRECTORY;
            } else if(GrpcProtoFileType.SCHEMA.equals(grpcProtoFile.getType())){
                path += SCHEMA_DIRECTORY;
            }

            try {
                // Try to delete a GRPC resource.
                // This method can fail and that is expected.
                // The reason for this is if you import a project,
                // it might not have all the resource included.
                // If that is the case, we should only log
                // that we weren't able to delete the resource file.
                this.fileRepositorySupport.delete(path, grpcProtoFile.getId() + this.fileExtension);
            } catch (IllegalStateException e){
                LOGGER.warn("Unable to delete the following GRPC resource: " + id);
            }
            try {
                // The entry of the resource itself. Without this the deleted resource is read again at
                // the next start, as a resource without content
                this.fileRepositorySupport.delete(this.fileDirectory, id + this.fileExtension);
            } catch (IllegalStateException e){
                LOGGER.warn("Unable to delete the entry of the following GRPC resource: " + id);
            }
            recordChange(id, before, true);
        }
        return Optional.ofNullable(grpcProtoFile)
                .map(GrpcProtoFileFileConverter::toGrpcProtoFile);
    }


    /**
     * The method returns a list of {@link GrpcProtoFile} that matches the
     * search criteria.
     *
     * @param grpcProjectId The id of the project.
     * @param types          The types of {@link GrpcProtoFile} that should be returned.
     * @return A list of {@link GrpcProtoFile} of the specific provided type.
     * All resources will be returned if the type is null.
     * @since 1.16
     */
    @Override
    public Collection<GrpcProtoFile> findGrpcProtoFiles(final String grpcProjectId, final GrpcProtoFileType... types) {
        Preconditions.checkNotNull(grpcProjectId, "Project id cannot be null");
        return this.collection.values()
                .stream()
                .filter(resource -> resource.getProjectId().equals(grpcProjectId))
                .filter(resource -> Arrays.stream(types)
                        .anyMatch(type -> resource.getType().equals(type)))
                .map(GrpcProtoFileFileConverter::toGrpcProtoFile)
                .collect(Collectors.toList());
    }

    /**
     * Retrieve the {@link GrpcProject} id
     * for the {@link GrpcProtoFile} with the provided id.
     *
     * @param protoServiceId The id of the {@link GrpcProtoFile}.
     * @return The id of the project.
     * @since 1.20
     */
    @Override
    public String getProjectId(final String protoServiceId) {
        final GrpcProtoFileFile resourceFile = this.collection.get(protoServiceId);

        if(resourceFile == null){
            throw new IllegalArgumentException("Unable to find a resource with the following id: " + protoServiceId);
        }
        return resourceFile.getProjectId();
    }



}
