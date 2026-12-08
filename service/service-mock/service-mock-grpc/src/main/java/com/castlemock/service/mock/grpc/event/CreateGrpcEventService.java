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

import com.castlemock.service.core.event.EventRetention;
import com.castlemock.model.core.Service;
import com.castlemock.model.core.ServiceResult;
import com.castlemock.model.core.ServiceTask;
import com.castlemock.model.mock.grpc.domain.GrpcEvent;
import com.castlemock.service.mock.grpc.event.input.CreateGrpcEventInput;
import com.castlemock.service.mock.grpc.event.output.CreateGrpcEventOutput;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

/**
 * The service provides the functionality to create new GRPC event and save it to the repository.
 * @author Karl Dahlgren
 * @since 1.0
 */
@org.springframework.stereotype.Service
public class CreateGrpcEventService extends AbstractGrpcEventService implements Service<CreateGrpcEventInput, CreateGrpcEventOutput> {

    /** Not there in tests that build the service by hand: the shared store is used then */
    @Autowired(required = false)
    private EventRetention eventRetention;

    @Value("${grpc.event.max}")
    private Integer grpcMaxEventCount;

    /**
     * The process message is responsible for processing an incoming serviceTask and generate
     * a response based on the incoming serviceTask input
     * @param serviceTask The serviceTask that will be processed by the service
     * @return A result based on the processed incoming serviceTask
     * @see ServiceTask
     * @see ServiceResult
     */
    @Override
    public ServiceResult<CreateGrpcEventOutput> process(ServiceTask<CreateGrpcEventInput> serviceTask) {
        final CreateGrpcEventInput input = serviceTask.getInput();
        final GrpcEvent grpcEvent = input.getGrpcEvent();
        if (eventRetention == null || eventRetention.isEmpty()) {
            // No project keeps its events its own way: the shared store, as it always was
            if(count() >= grpcMaxEventCount){
                repository.deleteOldestEvent();
            }
            return createServiceResult(CreateGrpcEventOutput.builder()
                    .createdGrpcEvent(save(grpcEvent))
                    .build());
        }
        final GrpcEvent createdGrpcEvent = save(grpcEvent);
        eventRetention.toDelete("GRPC", createdGrpcEvent.getProjectId(), repository.findAll(), GrpcEvent::getProjectId,
                        GrpcEvent::getStartDate, grpcMaxEventCount, System.currentTimeMillis())
                .forEach(event -> repository.delete(event.getId()));
        return createServiceResult(CreateGrpcEventOutput.builder()
                .createdGrpcEvent(createdGrpcEvent)
                .build());
    }
}
