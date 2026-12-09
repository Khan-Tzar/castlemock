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

package com.castlemock.service.mock.grpc.event;

import com.castlemock.model.core.Service;
import com.castlemock.model.core.ServiceResult;
import com.castlemock.model.core.ServiceTask;
import com.castlemock.service.mock.grpc.event.input.ReadGrpcEventInput;
import com.castlemock.service.mock.grpc.event.output.ReadGrpcEventOutput;

/**
 * The service provides the functionality to retrieve a specific GRPC event from the repository.
 * @author Karl Dahlgren
 * @since 1.0
 */
@org.springframework.stereotype.Service
public class ReadGrpcEventService  extends AbstractGrpcEventService implements Service<ReadGrpcEventInput, ReadGrpcEventOutput> {

    @Override
    public ServiceResult<ReadGrpcEventOutput> process(ServiceTask<ReadGrpcEventInput> serviceTask) {
        final ReadGrpcEventInput input = serviceTask.getInput();
        return createServiceResult(ReadGrpcEventOutput.builder()
                .event(find(input.getGrpcEventId()).orElse(null))
                .build());
    }
}
