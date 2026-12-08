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

package com.castlemock.web.mock.grpc.factory;

import com.castlemock.model.mock.grpc.domain.GrpcMethod;
import com.castlemock.model.mock.grpc.domain.GrpcMethodStatus;
import com.castlemock.web.mock.grpc.utility.GrpcClient;
import com.castlemock.web.mock.grpc.stategy.DisabledGrpcStrategy;
import com.castlemock.web.mock.grpc.stategy.EchoGrpcStrategy;
import com.castlemock.web.mock.grpc.stategy.ForwardGrpcStrategy;
import com.castlemock.web.mock.grpc.stategy.MockGrpcStrategy;
import com.castlemock.web.mock.grpc.stategy.RecordOnceGrpcStrategy;
import com.castlemock.web.mock.grpc.stategy.RecordingGrpcStrategy;
import com.castlemock.web.mock.grpc.stategy.GrpcStrategy;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;

@Component
public class GrpcStrategyFactory {

    private final Map<GrpcMethodStatus, GrpcStrategy> strategies;

    public GrpcStrategyFactory(final GrpcClient grpcClient,
                               final GrpcMockStrategyResultFactory grpcMockStrategyResultFactory) {
        this.strategies = Map.of(
                GrpcMethodStatus.DISABLED, new DisabledGrpcStrategy(),
                GrpcMethodStatus.MOCKED, new MockGrpcStrategy(grpcClient, grpcMockStrategyResultFactory),
                GrpcMethodStatus.RECORDING, new RecordingGrpcStrategy(grpcClient, grpcMockStrategyResultFactory),
                GrpcMethodStatus.RECORD_ONCE, new RecordOnceGrpcStrategy(grpcClient, grpcMockStrategyResultFactory),
                GrpcMethodStatus.FORWARDED, new ForwardGrpcStrategy(grpcClient, grpcMockStrategyResultFactory),
                GrpcMethodStatus.ECHO, new EchoGrpcStrategy());
    }

    public GrpcStrategy getStrategy(final GrpcMethod method) {
        return Optional.ofNullable(this.strategies.get(method.getStatus()))
                .orElseThrow(() -> new IllegalArgumentException("Unable to map the following method status to a response strategy: " + method.getStatus()));
    }

}
