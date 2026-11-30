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

package com.castlemock.service.mock.rest.project.exception;

import java.io.Serial;

/**
 * Thrown when an incoming request does not match any REST method of the application.
 * It is a gap in the mock configuration and not a failure of the server.
 */
public class RestMethodNotFoundException extends IllegalArgumentException {

    @Serial
    private static final long serialVersionUID = 4270683162540218773L;

    public RestMethodNotFoundException(final String message) {
        super(message);
    }

}
