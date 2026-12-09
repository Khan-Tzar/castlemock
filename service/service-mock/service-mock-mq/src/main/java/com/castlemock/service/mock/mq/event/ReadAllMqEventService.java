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

package com.castlemock.service.mock.mq.event;

import com.castlemock.model.core.Service;
import com.castlemock.model.core.ServiceResult;
import com.castlemock.model.core.ServiceTask;
import com.castlemock.model.mock.mq.domain.MqEvent;
import com.castlemock.service.mock.mq.event.input.ReadAllMqEventInput;
import com.castlemock.service.mock.mq.event.output.ReadAllMqEventOutput;

import java.util.List;

/**
 * The service provides the functionality to retrieve all stored MQ events in the MQ event repository.
 * @author Karl Dahlgren
 * @since 1.0
 */
@org.springframework.stereotype.Service
public class ReadAllMqEventService extends AbstractMqEventService implements Service<ReadAllMqEventInput, ReadAllMqEventOutput> {

    @Override
    public ServiceResult<ReadAllMqEventOutput> process(final ServiceTask<ReadAllMqEventInput> serviceTask) {
        final List<MqEvent> mqEvents = findAll();
        return createServiceResult(ReadAllMqEventOutput.builder()
                .mqEvents(mqEvents)
                .build());
    }
}
