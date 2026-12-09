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

package com.castlemock.service.mock.grpc.event.output;

import com.castlemock.model.core.Output;
import com.castlemock.model.mock.grpc.domain.GrpcEvent;

import java.util.List;
import java.util.Optional;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
public final class ReadGrpcEventsByMethodIdOutput implements Output {

    private final List<GrpcEvent> grpcEvents;

    private ReadGrpcEventsByMethodIdOutput(final List<GrpcEvent> grpcEvents) {
        this.grpcEvents = Optional.ofNullable(grpcEvents).orElseGet(List::of);
    }

    public List<GrpcEvent> getGrpcEvents() {
        return grpcEvents;
    }

    public static Builder builder(){
        return new Builder();
    }

    public static final class Builder {

        private List<GrpcEvent> grpcEvents;

        public Builder grpcEvents(final List<GrpcEvent> grpcEvents){
            this.grpcEvents = grpcEvents;
            return this;
        }

        public ReadGrpcEventsByMethodIdOutput build(){
            return new ReadGrpcEventsByMethodIdOutput(this.grpcEvents);
        }

    }

}
