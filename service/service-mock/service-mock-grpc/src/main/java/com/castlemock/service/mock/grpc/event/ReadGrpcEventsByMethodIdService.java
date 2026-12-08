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
import com.castlemock.model.core.event.EventStartDateComparator;
import com.castlemock.model.mock.grpc.domain.GrpcEvent;
import com.castlemock.model.mock.grpc.domain.GrpcMethod;
import com.castlemock.service.mock.grpc.event.input.ReadGrpcEventsByMethodIdInput;
import com.castlemock.service.mock.grpc.event.output.ReadGrpcEventsByMethodIdOutput;

import java.util.List;

/**
 * The service provides the functionality to retrieve all GRPC events for a specific GRPC method.
 * @author Karl Dahlgren
 * @since 1.0
 * @see GrpcMethod
 */
@org.springframework.stereotype.Service
public class ReadGrpcEventsByMethodIdService extends AbstractGrpcEventService implements Service<ReadGrpcEventsByMethodIdInput, ReadGrpcEventsByMethodIdOutput> {

    /**
     * The process message is responsible for processing an incoming serviceTask and generate
     * a response based on the incoming serviceTask input
     * @param serviceTask The serviceTask that will be processed by the service
     * @return A result based on the processed incoming serviceTask
     * @see ServiceTask
     * @see ServiceResult
     */
    @Override
    public ServiceResult<ReadGrpcEventsByMethodIdOutput> process(ServiceTask<ReadGrpcEventsByMethodIdInput> serviceTask) {
        final ReadGrpcEventsByMethodIdInput input = serviceTask.getInput();
        final List<GrpcEvent> events = repository.findEventsByMethodId(input.getMethodId());
        events.sort(new EventStartDateComparator());
        return createServiceResult(ReadGrpcEventsByMethodIdOutput.builder()
                .grpcEvents(events)
                .build());
    }
}
