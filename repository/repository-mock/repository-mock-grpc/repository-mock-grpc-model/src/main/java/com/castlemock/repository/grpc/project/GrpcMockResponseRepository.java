/*
 * Copyright 2018 Karl Dahlgren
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

package com.castlemock.repository.grpc.project;

import com.castlemock.model.mock.grpc.domain.GrpcMockResponse;
import com.castlemock.repository.Repository;

import java.util.List;

public interface GrpcMockResponseRepository extends Repository<GrpcMockResponse, String> {

    void deleteWithMethodId(String methodId);

    List<GrpcMockResponse> findWithMethodId(String methodId);

    /**
     * Retrieve the {@link com.castlemock.model.mock.grpc.domain.GrpcMethod} id
     * for the {@link GrpcMockResponse} with the provided id.
     * @param mockResponseId The id of the {@link GrpcMockResponse}.
     * @return The id of the method.
     * @since 1.20
     */
    String getMethodId(String mockResponseId);

}
