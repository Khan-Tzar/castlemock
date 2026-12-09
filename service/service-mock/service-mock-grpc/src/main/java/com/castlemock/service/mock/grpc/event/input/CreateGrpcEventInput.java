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

package com.castlemock.service.mock.grpc.event.input;

import com.castlemock.model.core.Input;
import com.castlemock.model.mock.grpc.domain.GrpcEvent;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
public final class CreateGrpcEventInput implements Input {

    private final GrpcEvent grpcEvent;

    private CreateGrpcEventInput(GrpcEvent grpcEvent) {
        this.grpcEvent = grpcEvent;
    }

    public GrpcEvent getGrpcEvent() {
        return grpcEvent;
    }

    public static Builder builder(){
        return new Builder();
    }

    public static final class Builder {

        private GrpcEvent grpcEvent;

        public Builder grpcEvent(final GrpcEvent grpcEvent){
            this.grpcEvent = grpcEvent;
            return this;
        }

        public CreateGrpcEventInput build(){
            return new CreateGrpcEventInput(this.grpcEvent);
        }

    }

}
