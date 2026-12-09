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

package com.castlemock.service.mock.mq.project.output;

import com.castlemock.model.core.Output;
import com.castlemock.model.mock.mq.domain.MqChannel;

import java.util.Objects;
import java.util.Optional;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
public final class UpdateMqChannelOutput implements Output {

    private final MqChannel channel;

    private UpdateMqChannelOutput(final Builder builder) {
        this.channel = builder.channel;
    }

    public Optional<MqChannel> getChannel() {
        return Optional.ofNullable(channel);
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        final UpdateMqChannelOutput that = (UpdateMqChannelOutput) o;
        return Objects.equals(channel, that.channel);
    }

    @Override
    public int hashCode() {
        return Objects.hash(channel);
    }

    @Override
    public String toString() {
        return "UpdateMqChannelOutput{"
                + "channel=" + channel
                + '}';
    }

    public static Builder builder(){
        return new Builder();
    }

    public static class Builder {
        private MqChannel channel;

        private Builder(){

        }

        public Builder channel(final MqChannel channel){
            this.channel = channel;
            return this;
        }

        public UpdateMqChannelOutput build(){
            return new UpdateMqChannelOutput(this);
        }
    }
}
