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

package com.castlemock.service.mock.grpc.event;


import com.castlemock.model.mock.grpc.domain.GrpcEvent;
import com.castlemock.repository.grpc.event.GrpcEventRepository;
import com.castlemock.service.core.event.AbstractEventService;

/**
 * The GRPC event service is responsible for all the functionality related to the GRPC events.
 * @author Karl Dahlgren
 * @since 1.0
 */
public class AbstractGrpcEventService extends AbstractEventService<GrpcEvent, GrpcEventRepository> {

}

