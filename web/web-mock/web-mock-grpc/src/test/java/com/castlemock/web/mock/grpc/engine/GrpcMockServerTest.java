/*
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

package com.castlemock.web.mock.grpc.engine;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.net.ServerSocket;

class GrpcMockServerTest {

    @Test
    void stopLeavesNoThreadOfGrpcBehind() throws Exception {
        final int port;
        try (ServerSocket socket = new ServerSocket(0)) {
            port = socket.getLocalPort();
        }
        final GrpcMockServer server = new GrpcMockServer(port, Mockito.mock(GrpcMockHandler.class));
        server.start();
        Assertions.assertEquals(port, server.getPort());
        Assertions.assertTrue(GrpcMockServer.sharedThreadAlive(), "the server runs on threads of gRPC");

        server.stop();

        Assertions.assertEquals(0, server.getPort());
        Assertions.assertFalse(GrpcMockServer.sharedThreadAlive());
    }

    @Test
    void stopDoesNothingWhenThePortIsOff() {
        final GrpcMockServer server = new GrpcMockServer(0, Mockito.mock(GrpcMockHandler.class));
        server.start();
        server.stop();
        Assertions.assertEquals(0, server.getPort());
    }
}
