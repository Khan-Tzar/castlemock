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

package com.castlemock.service.mock.grpc.event.adapter;

import com.castlemock.model.core.ServiceProcessor;
import com.castlemock.model.core.service.event.EventServiceAdapter;
import com.castlemock.model.core.service.event.EventServiceFacade;
import com.castlemock.model.mock.grpc.domain.GrpcEvent;
import com.castlemock.service.mock.grpc.event.input.ClearAllGrpcEventInput;
import com.castlemock.service.mock.grpc.event.input.ReadAllGrpcEventInput;
import com.castlemock.service.mock.grpc.event.output.ReadAllGrpcEventOutput;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * The GRPC event service adapter is an adapter class that provides functionality to
 * translate incoming requests and transform them to the correct service input messages
 * @author Karl Dahlgren
 * @since 1.0
 * @see EventServiceFacade
 */
@Service
public class GrpcEventServiceAdapter implements EventServiceAdapter<GrpcEvent> {

    private static final String SLASH = "/";
    private static final String WEB = "web";
    private static final String PROJECT = "project";
    private static final String GRPC = "grpc";
    private static final String PORT = "protoService";
    private static final String OPERATION = "method";


    @Autowired
    private ServiceProcessor serviceProcessor;

    /**
     * The method is responsible for retrieving all instances from all the various service types.
     * @return A list containing all the instance independent from type
     */
    @Override
    public List<GrpcEvent> readAll() {
        final ReadAllGrpcEventOutput output = serviceProcessor.process(ReadAllGrpcEventInput.builder().build());
        return new ArrayList<>(output.getGrpcEvents());
    }

    @Override
    public String getType() {
        return "grpc";
    }

    /**
     * The method will clear and remove all previous events.
     * @since 1.7
     */
    @Override
    public void clearAll() {
        serviceProcessor.process(ClearAllGrpcEventInput.builder().build());
    }
}
