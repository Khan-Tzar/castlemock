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

package com.castlemock.repository.mq.file.project.converter;

import com.castlemock.model.mock.mq.domain.MqMockResponse;
import com.castlemock.repository.core.file.http.converter.HttpHeaderConverter;
import com.castlemock.repository.mq.file.project.model.MqMockResponseFile;

import java.util.stream.Collectors;

public final class MqMockResponseConverter {

    private MqMockResponseConverter() {

    }

    public static MqMockResponseFile toMqMockResponseFile(final MqMockResponse mqMockResponse) {
        return MqMockResponseFile.builder()
                .id(mqMockResponse.getId())
                .body(mqMockResponse.getBody())
                .usingExpressions(mqMockResponse.getUsingExpressions()
                        .orElse(null))
                .usingAdvancedTemplate(mqMockResponse.getUsingAdvancedTemplate()
                        .orElse(null))
                .messageKey(mqMockResponse.getMessageKey()
                        .orElse(null))
                .status(mqMockResponse.getStatus())
                .channelId(mqMockResponse.getChannelId())
                .publishInterval(mqMockResponse.getPublishInterval())
                .name(mqMockResponse.getName())
                .httpHeaders(mqMockResponse.getHttpHeaders()
                        .stream()
                        .map(HttpHeaderConverter::toHttpHeaderFile)
                        .collect(Collectors.toList()))
                .jsonPathExpressions(mqMockResponse.getJsonPathExpressions()
                        .stream()
                        .map(MqJsonPathExpressionConverter::toMqJsonPathExpressionFile)
                        .collect(Collectors.toList()))
                .metadataQueries(mqMockResponse.getMetadataQueries()
                        .stream()
                        .map(MqMetadataQueryConverter::toMqMetadataQueryFile)
                        .collect(Collectors.toList()))
                .build();
    }
}
