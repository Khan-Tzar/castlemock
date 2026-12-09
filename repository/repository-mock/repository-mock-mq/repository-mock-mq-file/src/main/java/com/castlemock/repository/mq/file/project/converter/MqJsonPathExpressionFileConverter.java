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

import com.castlemock.model.mock.mq.domain.MqJsonPathExpression;
import com.castlemock.repository.mq.file.project.model.MqJsonPathExpressionFile;

public final class MqJsonPathExpressionFileConverter {

    private MqJsonPathExpressionFileConverter() {

    }

    public static MqJsonPathExpression toMqJsonPathExpression(final MqJsonPathExpressionFile mqJsonPathExpressionFile) {
        return MqJsonPathExpression.builder()
                .expression(mqJsonPathExpressionFile.getExpression())
                .build();
    }

}
