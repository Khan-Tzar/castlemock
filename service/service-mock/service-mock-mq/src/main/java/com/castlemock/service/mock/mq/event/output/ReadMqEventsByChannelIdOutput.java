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

package com.castlemock.service.mock.mq.event.output;

import com.castlemock.model.core.Output;
import com.castlemock.model.mock.mq.domain.MqEvent;

import java.util.List;
import java.util.Optional;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
public final class ReadMqEventsByChannelIdOutput implements Output {

    private final List<MqEvent> mqEvents;

    private ReadMqEventsByChannelIdOutput(final List<MqEvent> mqEvents) {
        this.mqEvents = Optional.ofNullable(mqEvents).orElseGet(List::of);
    }

    public List<MqEvent> getMqEvents() {
        return mqEvents;
    }

    public static Builder builder(){
        return new Builder();
    }

    public static final class Builder {

        private List<MqEvent> mqEvents;

        public Builder mqEvents(final List<MqEvent> mqEvents){
            this.mqEvents = mqEvents;
            return this;
        }

        public ReadMqEventsByChannelIdOutput build(){
            return new ReadMqEventsByChannelIdOutput(this.mqEvents);
        }

    }

}
