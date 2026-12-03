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


package com.castlemock.web.mock.soap.model;

import java.io.Serial;

/**
 * Thrown when a mocked SOAP operation has no mock response for the incoming request.
 * It is a gap in the mock configuration and not a failure of the server.
 */
public class SoapMockResponseNotFoundException extends SoapException {

    @Serial
    private static final long serialVersionUID = 4406731902853390617L;

    public SoapMockResponseNotFoundException(final String message) {
        super(message);
    }

}
