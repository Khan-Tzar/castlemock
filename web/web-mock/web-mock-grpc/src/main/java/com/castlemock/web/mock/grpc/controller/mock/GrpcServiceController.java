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

package com.castlemock.web.mock.grpc.controller.mock;

import com.castlemock.model.core.ServiceProcessor;
import com.castlemock.model.mock.grpc.domain.GrpcMockResponse;
import com.castlemock.model.mock.grpc.domain.GrpcMethod;
import com.castlemock.model.mock.grpc.domain.GrpcProject;
import com.castlemock.web.mock.grpc.factory.GrpcStrategyFactory;
import jakarta.servlet.ServletContext;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.ResponseBody;

/**
 * The GrpcServiceController handles all the incoming GRPC request.
 * The GRPC requests will be processed and the correct mocked response
 * will be retrieved from the database. If no response is found, an error
 * response will be returned instead.
 * @author Karl Dahlgren
 * @since 1.0
 */
@Controller
@RequestMapping("/mock/grpc/project")
public class GrpcServiceController extends AbstractGrpcServiceController {

    @Autowired
    public GrpcServiceController(final ServiceProcessor serviceProcessor,
                                 final ServletContext servletContext,
                                 final GrpcStrategyFactory strategyFactory){
        super(serviceProcessor, servletContext, strategyFactory);
    }

    /**
     * The service is responsible for handling all the incoming GRPC requests. The GRPC requests will be processed
     * and a response will be generated and returned to the service consumer.
     * @param projectId The id of the project that the request belongs to
     * @param request The incoming request that will be processed
¨     * @return Returns a mocked response
     * @see GrpcProject
     * @see GrpcMethod
     * @see GrpcMockResponse
     */
    @ResponseBody
    @RequestMapping(method = RequestMethod.POST, value = "/{projectId}/**")
    public ResponseEntity<?> postMethod(@PathVariable final String projectId, final HttpServletRequest request) {
        return process(projectId, request);
    }

    @ResponseBody
    @RequestMapping(method = RequestMethod.GET, value = "/{projectId}", produces = {MediaType.TEXT_XML_VALUE})
    public ResponseEntity<?> getMethod(@PathVariable final String projectId, final HttpServletRequest request) {
        return processGet(projectId, request);
    }

    @ResponseBody
    @RequestMapping(method = RequestMethod.GET, value = "/{projectId}/**", produces = {MediaType.TEXT_XML_VALUE})
    public ResponseEntity<?> getWildcardMethod(@PathVariable final String projectId, final HttpServletRequest request) {
        return processGet(projectId, request);
    }
}
