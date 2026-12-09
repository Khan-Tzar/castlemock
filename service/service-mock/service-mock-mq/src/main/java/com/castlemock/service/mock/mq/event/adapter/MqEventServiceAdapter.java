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

package com.castlemock.service.mock.mq.event.adapter;

import com.castlemock.model.core.ServiceProcessor;
import com.castlemock.model.core.service.event.EventServiceAdapter;
import com.castlemock.model.core.service.event.EventServiceFacade;
import com.castlemock.model.mock.mq.domain.MqEvent;
import com.castlemock.service.mock.mq.event.input.ClearAllMqEventInput;
import com.castlemock.service.mock.mq.event.input.ReadAllMqEventInput;
import com.castlemock.service.mock.mq.event.output.ReadAllMqEventOutput;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * The MQ event service adapter is an adapter class that provides functionality to
 * translate incoming requests and transform them to the correct service input messages
 * @author Karl Dahlgren
 * @since 1.0
 * @see EventServiceFacade
 */
@Service
public class MqEventServiceAdapter implements EventServiceAdapter<MqEvent> {

    private static final String SLASH = "/";
    private static final String WEB = "web";
    private static final String PROJECT = "project";
    private static final String MQ = "mq";
    private static final String PORT = "protoService";
    private static final String OPERATION = "channel";


    @Autowired
    private ServiceProcessor serviceProcessor;

    /**
     * The method is responsible for retrieving all instances from all the various service types.
     * @return A list containing all the instance independent from type
     */
    @Override
    public List<MqEvent> readAll() {
        final ReadAllMqEventOutput output = serviceProcessor.process(ReadAllMqEventInput.builder().build());
        return new ArrayList<>(output.getMqEvents());
    }

    @Override
    public String getType() {
        return "mq";
    }

    /**
     * The method will clear and remove all previous events.
     * @since 1.7
     */
    @Override
    public void clearAll() {
        serviceProcessor.process(ClearAllMqEventInput.builder().build());
    }
}
