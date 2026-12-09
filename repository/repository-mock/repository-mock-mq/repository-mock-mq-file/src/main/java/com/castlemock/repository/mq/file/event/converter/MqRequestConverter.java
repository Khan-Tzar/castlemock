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

import com.castlemock.model.mock.mq.domain.MqRequest;
import com.castlemock.repository.core.file.http.converter.HttpHeaderConverter;
import com.castlemock.repository.mq.file.event.model.MqRequestFile;

import java.util.stream.Collectors;

public final class MqRequestConverter {

    private MqRequestConverter() {

    }

    public static MqRequestFile toMqRequestFile(final MqRequest mqRequest) {
        return MqRequestFile.builder()
                .body(mqRequest.getBody())
                .contentType(mqRequest.getContentType())
                .uri(mqRequest.getUri())
                .channelName(mqRequest.getChannelName())
                .httpHeaders(mqRequest.getHttpHeaders()
                        .stream()
                        .map(HttpHeaderConverter::toHttpHeaderFile)
                        .collect(Collectors.toList()))
                .build();
    }

}
