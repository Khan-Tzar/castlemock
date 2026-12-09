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

package com.castlemock.web.mock.mq.model;

import com.castlemock.model.mock.mq.domain.MqMockResponseStatus;
import com.castlemock.model.mock.mq.domain.MqJsonPathExpression;
import com.castlemock.model.mock.mq.domain.MqMetadataQuery;

import java.util.List;

public final class CreateMqMockResponseRequestTestBuilder {

    private CreateMqMockResponseRequestTestBuilder() {

    }

    public static CreateMqMockResponseRequest.Builder builder() {
        return CreateMqMockResponseRequest.builder()
                .body("Mq mock response body")
                .httpHeaders(List.of())
                .publishInterval(200)
                .name("Mq mock response name")
                .status(MqMockResponseStatus.ENABLED)
                .usingExpressions(Boolean.TRUE)
                .jsonPathExpressions(List.of(MqJsonPathExpression.builder()
                        .expression("//Request/Name[text()='Input1']")
                        .build(), MqJsonPathExpression.builder()
                        .expression("//Request/Name[text()='Input2']")
                        .build()))
                .metadataQueries(List.of(MqMetadataQuery.builder()
                        .header("x-tenant")
                        .query("acme")
                        .matchAny(false)
                        .matchCase(false)
                        .matchRegex(false)
                        .build()));
    }

    public static CreateMqMockResponseRequest build() {
        return builder().build();
    }

}
