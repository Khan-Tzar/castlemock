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

package com.castlemock.web.mock.grpc.controller.rest;

import com.castlemock.model.core.ServiceProcessor;
import com.castlemock.web.core.controller.rest.AbstractRestController;
import com.castlemock.web.mock.grpc.engine.GrpcMockServer;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.Map;

/**
 * Where the gRPC mocks are called.
 *
 * @since 2.1
 */
@Controller
@RequestMapping("api/rest/grpc")
@Tag(name = "gRPC - Server", description = "The port of the gRPC mocks")
public class GrpcServerRestController extends AbstractRestController {

    private final GrpcMockServer server;

    @Autowired
    public GrpcServerRestController(final ServiceProcessor serviceProcessor, final GrpcMockServer server) {
        super(serviceProcessor);
        this.server = server;
    }

    @Operation(summary = "Get the port of the gRPC mocks",
            description = "The port that the mocks of all gRPC projects are called on, and tls: true when it takes the calls with TLS, false for plain text. 0 when the gRPC mocks are off: no port is set, or the port could not be opened.")
    @RequestMapping(method = RequestMethod.GET, value = "/server")
    @PreAuthorize("hasAuthority('READER') or hasAuthority('MODIFIER') or hasAuthority('ADMIN')")
    public @ResponseBody ResponseEntity<Map<String, Object>> getServer() {
        return ResponseEntity.ok(Map.of("port", server.getPort(), "tls", server.isTls()));
    }
}
