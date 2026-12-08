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

package com.castlemock.repository.grpc.event;


import com.castlemock.model.mock.grpc.domain.GrpcEvent;
import com.castlemock.repository.Repository;

import java.util.List;

/**
 * The grpc event file repository provides the functionality to interact with the file system.
 * The repository is responsible for loading and grpc events to the file system. Each
 * grpc event is stored as a separate file.
 * @author Karl Dahlgren
 * @since 1.0
 * @see Repository
 */
public interface GrpcEventRepository extends Repository<GrpcEvent, String> {

    /**
     * The events for a specific method id
     * @param methodId The id of the method that the event belongs to
     * @return Returns a list of events
     */
    List<GrpcEvent> findEventsByMethodId(String methodId);

    /**
     * The service finds the oldest event
     * @return The oldest event
     */
    GrpcEvent getOldestEvent();

    /**
     * The method finds and deletes the oldest event.
     * @return The event that was deleted.
     * @since 1.5
     */
    GrpcEvent deleteOldestEvent();

    /**
     * The method clears and deletes all logs.
     * @since 1.7
     */
    void clearAll();
}
