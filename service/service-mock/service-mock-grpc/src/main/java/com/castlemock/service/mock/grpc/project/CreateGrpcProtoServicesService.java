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

package com.castlemock.service.mock.grpc.project;

import com.castlemock.model.core.Service;
import com.castlemock.model.core.ServiceResult;
import com.castlemock.model.core.ServiceTask;
import com.castlemock.model.core.utility.IdUtility;
import com.castlemock.model.mock.grpc.domain.GrpcMockResponse;
import com.castlemock.model.mock.grpc.domain.GrpcMethod;
import com.castlemock.model.mock.grpc.domain.GrpcProtoService;
import com.castlemock.model.mock.grpc.domain.GrpcProtoFile;
import com.castlemock.model.mock.grpc.domain.GrpcProtoFileType;
import com.castlemock.service.mock.grpc.project.converter.GrpcProtoServiceConverter;
import com.castlemock.service.mock.grpc.project.converter.GrpcProtoServiceConverterResult;
import com.castlemock.service.mock.grpc.project.input.CreateGrpcProtoServicesInput;
import com.castlemock.service.mock.grpc.project.output.CreateGrpcProtoServicesOutput;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Collection;
import java.util.Map;
import java.util.Set;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
@org.springframework.stereotype.Service
public class CreateGrpcProtoServicesService extends AbstractGrpcProjectService implements Service<CreateGrpcProtoServicesInput, CreateGrpcProtoServicesOutput> {

    @Autowired
    private GrpcProtoServiceConverter grpcProtoServiceConverter;

    /**
     *
     * The process message is responsible for processing an incoming serviceTask and generate
     * a response based on the incoming serviceTask input
     * @param serviceTask The serviceTask that will be processed by the service
     * @return A result based on the processed incoming serviceTask
     * @see ServiceTask
     * @see ServiceResult
     */
    @Override
    public ServiceResult<CreateGrpcProtoServicesOutput> process(final ServiceTask<CreateGrpcProtoServicesInput> serviceTask) {
        final CreateGrpcProtoServicesInput input = serviceTask.getInput();
        final String grpcProjectId = input.getProjectId();

        Set<GrpcProtoServiceConverterResult> results;
        try {
            if(input.getFiles() != null){
                results = grpcProtoServiceConverter.getGrpcProtoServices(input.getFiles(), grpcProjectId, input.getGenerateResponse()
                        .orElse(false));
            } else if(input.getLocation().isPresent()){
                results = grpcProtoServiceConverter.getGrpcProtoServices(input.getLocation().get(), grpcProjectId,
                        input.getGenerateResponse().orElse(false), input.getIncludeImports().orElse(false));
            } else {
                throw new IllegalArgumentException("Neither files or links were provided when importing GRPC protoServices");
            }
        } catch (Exception e) {
            throw new IllegalStateException("Unable to parse the WSDL file", e);
        }

        for(GrpcProtoServiceConverterResult result : results){
            for(GrpcProtoService newGrpcProtoService : result.getProtoServices()){
                final GrpcProtoService existingGrpcProtoService = this.protoServiceRepository.findWithName(grpcProjectId, newGrpcProtoService.getName())
                        .orElse(null);

                if(existingGrpcProtoService == null){
                    final GrpcProtoService savedGrpcProtoService = this.protoServiceRepository.save(newGrpcProtoService.toBuilder()
                            .projectId(grpcProjectId)
                            .build());

                    for(GrpcMethod grpcMethod : newGrpcProtoService.getMethods()){
                        final GrpcMethod savedGrpcMethod = this.methodRepository.save(grpcMethod.toBuilder()
                                .protoServiceId(savedGrpcProtoService.getId())
                                .build());
                        for(GrpcMockResponse grpcMockResponse : grpcMethod.getMockResponses()){
                            this.mockResponseRepository.save(grpcMockResponse.toBuilder()
                                    .methodId(savedGrpcMethod.getId())
                                    .build());
                        }
                    }

                    continue;
                }

                for(GrpcMethod newGrpcMethod : newGrpcProtoService.getMethods()){
                    final GrpcMethod existingGrpcMethod =
                            this.methodRepository.findWithName(existingGrpcProtoService.getId(), newGrpcMethod.getName())
                                    .orElse(null);

                    if(existingGrpcMethod != null){
                        this.methodRepository.update(existingGrpcMethod.getId(), existingGrpcMethod
                                .toBuilder()
                                .originalEndpoint(newGrpcMethod.getOriginalEndpoint()
                                        .orElse(null))
                                .grpcVersion(newGrpcMethod.getGrpcVersion())
                                .build());
                    } else {
                        final GrpcMethod savedGrpcMethod = this.methodRepository.save(newGrpcMethod.toBuilder()
                                .protoServiceId(existingGrpcProtoService.getId())
                                .build());
                        for(GrpcMockResponse grpcMockResponse : newGrpcMethod.getMockResponses()){
                            this.mockResponseRepository.save(grpcMockResponse.toBuilder()
                                    .methodId(savedGrpcMethod.getId())
                                    .build());
                        }
                    }
                }
            }
        }

        final Collection<GrpcProtoFile> wsdlGrpcProtoFiles =
                this.resourceRepository.findGrpcProtoFiles(grpcProjectId, GrpcProtoFileType.WSDL, GrpcProtoFileType.WSDL_IMPORT);

        for(GrpcProtoFile wsdlGrpcProtoFile : wsdlGrpcProtoFiles){
            this.resourceRepository.delete(wsdlGrpcProtoFile.getId());
        }

        if(input.getSchemas().isPresent()){
            // The upload brought its own schema files: they replace the ones of the project
            for(GrpcProtoFile schema : this.resourceRepository.findGrpcProtoFiles(grpcProjectId, GrpcProtoFileType.SCHEMA)){
                this.resourceRepository.delete(schema.getId());
            }
            for(Map.Entry<String, String> schema : input.getSchemas().get().entrySet()){
                this.resourceRepository.saveGrpcProtoFile(GrpcProtoFile.builder()
                        .id(IdUtility.generateId())
                        .projectId(grpcProjectId)
                        .name(schema.getKey())
                        .type(GrpcProtoFileType.SCHEMA)
                        .build(), schema.getValue());
            }
        }

        for(GrpcProtoServiceConverterResult result : results){
            final GrpcProtoFile grpcProtoFile = GrpcProtoFile.builder()
                    .id(IdUtility.generateId())
                    .projectId(grpcProjectId)
                    .name(result.getName())
                    .type(result.getResourceType())
                    .build();
            this.resourceRepository.saveGrpcProtoFile(grpcProtoFile, result.getDefinition());
        }

        return createServiceResult(CreateGrpcProtoServicesOutput.builder().build());
    }

}
