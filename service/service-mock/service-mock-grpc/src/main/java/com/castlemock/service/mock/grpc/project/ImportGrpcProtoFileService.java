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

package com.castlemock.service.mock.grpc.project;

import com.castlemock.model.core.Service;
import com.castlemock.model.core.ServiceResult;
import com.castlemock.model.core.ServiceTask;
import com.castlemock.model.mock.grpc.domain.GrpcProtoFile;
import com.castlemock.model.mock.grpc.domain.GrpcProtoFileType;
import com.castlemock.service.mock.grpc.project.input.ImportGrpcProtoFileInput;
import com.castlemock.service.mock.grpc.project.output.ImportGrpcProtoFileOutput;

/**
 * @author Karl Dahlgren
 * @since 1.19
 */
@org.springframework.stereotype.Service
public class ImportGrpcProtoFileService extends AbstractGrpcProjectService implements Service<ImportGrpcProtoFileInput, ImportGrpcProtoFileOutput> {

    /**
     * The process message is responsible for processing an incoming serviceTask and generate
     * a response based on the incoming serviceTask input
     * @param serviceTask The serviceTask that will be processed by the service
     * @return A result based on the processed incoming serviceTask
     * @see ServiceTask
     * @see ServiceResult
     */
    @Override
    public ServiceResult<ImportGrpcProtoFileOutput> process(final ServiceTask<ImportGrpcProtoFileInput> serviceTask) {
        final ImportGrpcProtoFileInput input = serviceTask.getInput();
        final String projectId = input.getProjectId();
        final GrpcProtoFile grpcProtoFile = input.getResource();
        final String raw = input.getRaw();

        if(GrpcProtoFileType.WSDL.equals(grpcProtoFile.getType())){
            // Remove the already existing WSDL file if a new one is being uploaded.
            this.resourceRepository.findGrpcProtoFiles(projectId, GrpcProtoFileType.WSDL)
                    .stream()
                    .map(GrpcProtoFile::getId)
                    .forEach(this.resourceRepository::deleteWithProjectId);
        }

        final GrpcProtoFile result = this.resourceRepository.saveGrpcProtoFile(grpcProtoFile, raw);

        return createServiceResult(ImportGrpcProtoFileOutput.builder()
                .resource(result)
                .build());
    }
}
