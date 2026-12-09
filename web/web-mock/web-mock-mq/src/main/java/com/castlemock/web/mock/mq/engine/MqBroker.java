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

import java.util.function.Consumer;

/**
 * The connection of one project to its broker.
 * @since 2.2
 */
public interface MqBroker extends AutoCloseable {

    /** What stops a reading */
    interface Reading {
        void stop();
    }

    /**
     * Reads a queue or a topic until the reading is stopped.
     *
     * @param topic  for JMS: the destination is a topic and not a queue. Kafka has topics only
     * @param broken called once when the reading ends by itself, with the reason
     */
    Reading read(String destination, boolean topic, Consumer<MqMessage> handler, Consumer<String> broken) throws Exception;

    /**
     * @param replyHandle where the sender of a request wants its answer, as the broker gave it; when it
     *                    is not null the message goes there and the destination is not used
     */
    void send(String destination, boolean topic, MqMessage message, Object replyHandle) throws Exception;

    /** @return The reason when the connection is lost; null while it holds */
    String failure();

    @Override
    void close();
}
