/*
 * Copyright 2020 Karl Dahlgren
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
package com.castlemock.web.mock.mq.engine;

import com.castlemock.model.core.http.HttpHeader;

import java.util.List;

/**
 * A message as Castle Mock reads it from a broker or sends it to one.
 *
 * @param body          the text of the message
 * @param headers       the properties of a JMS message, the headers of a Kafka record
 * @param key           the key of a Kafka record; null for JMS
 * @param correlationId what ties an answer to its request; can be null
 * @param replyTo       the name of the destination the sender wants the answer on; can be null
 * @param replyHandle   that destination as the broker knows it; can be null
 * @since 2.2
 */
public record MqMessage(String body, List<HttpHeader> headers, String key, String correlationId,
                        String replyTo, Object replyHandle) {

    public static MqMessage of(final String body, final List<HttpHeader> headers, final String key, final String correlationId) {
        return new MqMessage(body, headers == null ? List.of() : headers, key, correlationId, null, null);
    }
}
