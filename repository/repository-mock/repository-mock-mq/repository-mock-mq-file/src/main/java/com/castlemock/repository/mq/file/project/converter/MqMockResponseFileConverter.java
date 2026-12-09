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
import com.castlemock.repository.core.file.http.converter.HttpHeaderFileConverter;
import com.castlemock.repository.mq.file.project.model.MqMockResponseFile;

import java.util.stream.Collectors;

public final class MqMockResponseFileConverter {

    private MqMockResponseFileConverter() {

    }

    public static MqMockResponse toMqMockResponse(final MqMockResponseFile mqMockResponseFile) {
        return MqMockResponse.builder()
                .id(mqMockResponseFile.getId())
                .body(mqMockResponseFile.getBody())
                .usingExpressions(mqMockResponseFile.getUsingExpressions())
                .usingAdvancedTemplate(mqMockResponseFile.getUsingAdvancedTemplate())
                .messageKey(mqMockResponseFile.getMessageKey())
                .status(mqMockResponseFile.getStatus())
                .channelId(mqMockResponseFile.getChannelId())
                .publishInterval(mqMockResponseFile.getPublishInterval())
                .name(mqMockResponseFile.getName())
                .httpHeaders(mqMockResponseFile.getHttpHeaders()
                        .stream()
                        .map(HttpHeaderFileConverter::toHttpHeader)
                        .collect(Collectors.toList()))
                .jsonPathExpressions(mqMockResponseFile.getJsonPathExpressions()
                        .stream()
                        .map(MqJsonPathExpressionFileConverter::toMqJsonPathExpression)
                        .collect(Collectors.toList()))
                .metadataQueries(mqMockResponseFile.getMetadataQueries()
                        .stream()
                        .map(MqMetadataQueryFileConverter::toMqMetadataQuery)
                        .collect(Collectors.toList()))
                .build();
    }
}
