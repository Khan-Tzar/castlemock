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

package com.castlemock.web.mock.grpc.model;


import com.castlemock.web.mock.grpc.controller.mock.GrpcServiceController;

import java.io.Serial;

/**
 * The GrpcException is the main exception for the all GRPC related issues. All GRPC related exceptions
 * should inherit from the class.
 * @author Karl Dahlgren
 * @since 1.0
 * @see GrpcServiceController
 */

public class GrpcException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 381683485628067054L;

    /**
     * The default constructor for the GrpcException class
     * @param exception The exception name
     */
    public GrpcException(final String exception) {
        super(exception);
    }

    /**
     * The default constructor for the GrpcException class
     * @param exception The exception
     */
    public GrpcException(final Exception exception) {
        super(exception);
    }

}
