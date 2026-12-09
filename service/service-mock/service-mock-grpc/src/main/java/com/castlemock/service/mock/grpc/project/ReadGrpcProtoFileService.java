/*
 * Copyright 2017 Karl Dahlgren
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
import com.castlemock.service.mock.grpc.project.input.ReadGrpcProtoFileInput;
import com.castlemock.service.mock.grpc.project.output.ReadGrpcProtoFileOutput;

import java.util.Optional;

/**
 * @author Karl Dahlgren
 * @since 1.16
 */
@org.springframework.stereotype.Service
public class ReadGrpcProtoFileService extends AbstractGrpcProjectService implements Service<ReadGrpcProtoFileInput, ReadGrpcProtoFileOutput> {

    /**
     * The process message is responsible for processing an incoming serviceTask and generate
     * a response based on the incoming serviceTask input
     * @param serviceTask The serviceTask that will be processed by the service
     * @return A result based on the processed incoming serviceTask
     * @see ServiceTask
     * @see ServiceResult
     */
    @Override
    public ServiceResult<ReadGrpcProtoFileOutput> process(final ServiceTask<ReadGrpcProtoFileInput> serviceTask) {
        final ReadGrpcProtoFileInput input = serviceTask.getInput();
        final Optional<GrpcProtoFile> grpcProtoFile = this.resourceRepository.findOne(input.getResourceId());
        return createServiceResult(ReadGrpcProtoFileOutput.builder()
                .resource(grpcProtoFile.orElse(null))
                .build());
    }
}
