/*
 * Copyright 2024 Karl Dahlgren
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

package com.castlemock.repository.mq.file.event.converter;

import com.castlemock.model.mock.mq.domain.MqEvent;
import com.castlemock.repository.core.file.event.converter.EventFileConverter;
import com.castlemock.repository.mq.file.event.model.MqEventFile;

import java.util.Optional;

public final class MqEventFileConverter {

    private MqEventFileConverter() {

    }

    public static MqEvent toMqEvent(final MqEventFile mqEventFile) {
        return EventFileConverter.toEvent(mqEventFile, MqEvent.builder())
                .projectId(mqEventFile.getProjectId())
                .channelId(mqEventFile.getChannelId())
                .request(MqRequestFileConverter.toMqRequest(mqEventFile.getRequest()))
                .response(Optional.ofNullable(mqEventFile.getResponse())
                        .map(MqResponseFileConverter::toMqResponse)
                        .orElse(null))
                .build();
    }
}
