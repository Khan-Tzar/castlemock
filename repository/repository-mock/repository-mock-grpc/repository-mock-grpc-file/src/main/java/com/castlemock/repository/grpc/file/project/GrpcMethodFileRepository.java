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

import com.castlemock.model.core.http.HttpMethod;
import com.castlemock.model.mock.grpc.domain.GrpcMethod;
import com.castlemock.model.mock.grpc.domain.GrpcMethodIdentifier;
import com.castlemock.model.mock.grpc.domain.GrpcMethodIdentifyStrategy;
import com.castlemock.model.mock.grpc.domain.GrpcProtoService;
import com.castlemock.model.mock.grpc.domain.GrpcVersion;
import com.castlemock.repository.Profiles;
import com.castlemock.repository.core.file.FileRepository;
import com.castlemock.repository.grpc.file.project.converter.GrpcMethodConverter;
import com.castlemock.repository.grpc.file.project.converter.GrpcMethodFileConverter;
import com.castlemock.repository.grpc.file.project.model.GrpcMethodFile;
import com.castlemock.repository.grpc.file.project.model.GrpcMethodIdentifierFile;
import com.castlemock.repository.grpc.project.GrpcMethodRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@Profile(Profiles.FILE)
public class GrpcMethodFileRepository extends FileRepository<GrpcMethodFile, GrpcMethod, String> implements GrpcMethodRepository {

    @Value(value = "${grpc.method.file.directory}")
    private String fileDirectory;
    @Value(value = "${grpc.method.file.extension}")
    private String fileExtension;


    public GrpcMethodFileRepository() {
        super(GrpcMethodFileConverter::toGrpcMethod, GrpcMethodConverter::toGrpcMethodFile);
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
    protected void checkType(final GrpcMethodFile type) {

    }

    /**
     * The post initialize method can be used to run functionality for a specific service. The method is called when
     * the method {@link #initialize} has finished successful. The method does not contain any functionality and the
     * whole idea is the it should be overridden by subclasses, but only if certain functionality is required to
     * run after the {@link #initialize} method has completed.
     * @see #initialize
     */
    @Override
    public void postInitiate(){

    }

    @Override
    public void deleteWithProtoServiceId(final String protoServiceId) {
        this.collection.values()
                .stream()
                .filter(method -> method.getProtoServiceId().equals(protoServiceId))
                .map(GrpcMethodFile::getId)
                .toList()
                .forEach(this::delete);
    }


    @Override
    public List<GrpcMethod> findWithProtoServiceId(final String protoServiceId) {
        return this.collection.values()
                .stream()
                .filter(method -> method.getProtoServiceId().equals(protoServiceId))
                .map(GrpcMethodFileConverter::toGrpcMethod)
                .toList();
    }

    /**
     * The method provides the functionality to find a GRPC method with a specific name
     * @param grpcMethodName The name of the GRPC method that should be retrieved
     * @return A GRPC method that matches the search criteria. If no GRPC method matches the provided
     * name then null will be returned.
     */
    @Override
    public Optional<GrpcMethod> findWithName(final String grpcProtoServiceId,
                                               final String grpcMethodName){
        return this.collection.values()
                .stream()
                .filter(method -> method.getProtoServiceId().equals(grpcProtoServiceId))
                .filter(method -> method.getName().equals(grpcMethodName))
                .findFirst()
                .map(GrpcMethodFileConverter::toGrpcMethod);
    }

    /**
     * Find a {@link GrpcMethod} with a provided {@link HttpMethod}, {@link GrpcVersion}
     * and an identifier.
     *
     * @param method     The HTTP method
     * @param version    The GRPC version
     * @param methodIdentifier The identifier
     * @return A {@link GrpcMethod} that matches the provided search criteria.
     */
    @Override
    public Optional<GrpcMethod> findWithMethodAndVersionAndIdentifier(final String protoServiceId, final HttpMethod method,
                                                               final GrpcVersion version,
                                                               final GrpcMethodIdentifier methodIdentifier) {
        for(GrpcMethodFile grpcMethod : this.collection.values()){
            if(grpcMethod.getProtoServiceId().equals(protoServiceId) &&
                    grpcMethod.getHttpMethod().equals(method) &&
                    grpcMethod.getGrpcVersion().equals(version)){

                final GrpcMethodIdentifierFile methodIdentifierFile =
                        grpcMethod.getMethodIdentifier();

                if(methodIdentifier.getName().equalsIgnoreCase(methodIdentifierFile.getName())){

                    // Three ways to identify GRPC method:
                    // 1. Namespace is missing from the stored files (Legacy)
                    // 2. The identify strategy is ELEMENT (Ignore namespace)
                    // 3. Both the name and namespace is matching
                    if(methodIdentifierFile.getNamespace() == null ||
                            grpcMethod.getIdentifyStrategy() == GrpcMethodIdentifyStrategy.ELEMENT ||
                            methodIdentifierFile.getNamespace().equalsIgnoreCase(methodIdentifier.getNamespace().orElse(null))) {
                        return Optional.of(GrpcMethodFileConverter.toGrpcMethod(grpcMethod));
                    }
                }
            }
        }
        return Optional.empty();
    }

    /**
     * Retrieve the {@link GrpcProtoService} id
     * for the {@link GrpcMethod} with the provided id.
     *
     * @param methodId The id of the {@link GrpcMethod}.
     * @return The id of the protoService.
     * @since 1.20
     */
    @Override
    public String getProtoServiceId(String methodId) {
        final GrpcMethodFile methodFile = this.collection.get(methodId);

        if(methodFile == null){
            throw new IllegalArgumentException("Unable to find an method with the following id: " + methodId);
        }
        return methodFile.getProtoServiceId();
    }






}


