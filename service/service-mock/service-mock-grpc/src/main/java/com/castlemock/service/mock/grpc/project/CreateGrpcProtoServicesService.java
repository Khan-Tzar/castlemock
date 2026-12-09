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

import java.util.Map;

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

        // Read first: files that cannot be read change nothing in the project
        final GrpcProtoServiceConverterResult result = grpcProtoServiceConverter.getGrpcProtoServices(
                input.getProtoFiles(), grpcProjectId, input.getGenerateResponse().orElse(false));

        for(GrpcProtoService newGrpcProtoService : result.protoServices()){
            final GrpcProtoService existingGrpcProtoService = this.protoServiceRepository.findWithName(grpcProjectId, newGrpcProtoService.getName())
                    .orElse(null);

            if(existingGrpcProtoService == null){
                final GrpcProtoService savedGrpcProtoService = this.protoServiceRepository.save(newGrpcProtoService.toBuilder()
                        .projectId(grpcProjectId)
                        .build());
                for(GrpcMethod grpcMethod : newGrpcProtoService.getMethods()){
                    saveNew(grpcMethod, savedGrpcProtoService.getId());
                }
                continue;
            }

            for(GrpcMethod newGrpcMethod : newGrpcProtoService.getMethods()){
                final GrpcMethod existingGrpcMethod =
                        this.methodRepository.findWithName(existingGrpcProtoService.getId(), newGrpcMethod.getName())
                                .orElse(null);
                if(existingGrpcMethod == null){
                    saveNew(newGrpcMethod, existingGrpcProtoService.getId());
                    continue;
                }
                // A method that is known keeps its mock responses and settings, its types follow the new files
                this.methodRepository.update(existingGrpcMethod.getId(), existingGrpcMethod.toBuilder()
                        .inputType(newGrpcMethod.getInputType().orElse(null))
                        .outputType(newGrpcMethod.getOutputType().orElse(null))
                        .clientStreaming(newGrpcMethod.getClientStreaming().orElse(null))
                        .serverStreaming(newGrpcMethod.getServerStreaming().orElse(null))
                        .build());
            }
        }

        // The uploaded files replace the files of the project
        for(GrpcProtoFile grpcProtoFile : this.resourceRepository.findWithProjectId(grpcProjectId)){
            this.resourceRepository.delete(grpcProtoFile.getId());
        }
        for(Map.Entry<String, String> file : result.files().entrySet()){
            this.resourceRepository.saveGrpcProtoFile(GrpcProtoFile.builder()
                    .id(IdUtility.generateId())
                    .projectId(grpcProjectId)
                    .name(file.getKey())
                    .type(GrpcProtoFileType.PROTO)
                    .build(), file.getValue());
        }

        return createServiceResult(CreateGrpcProtoServicesOutput.builder().build());
    }

    private void saveNew(final GrpcMethod grpcMethod, final String protoServiceId){
        final GrpcMethod savedGrpcMethod = this.methodRepository.save(grpcMethod.toBuilder()
                .protoServiceId(protoServiceId)
                .build());
        for(GrpcMockResponse grpcMockResponse : grpcMethod.getMockResponses()){
            this.mockResponseRepository.save(grpcMockResponse.toBuilder()
                    .methodId(savedGrpcMethod.getId())
                    .build());
        }
    }

}
