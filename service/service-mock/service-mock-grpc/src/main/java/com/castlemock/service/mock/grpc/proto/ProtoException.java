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

package com.castlemock.service.mock.grpc.proto;

/**
 * A .proto file that cannot be read, or a text that is not a message of its type.
 * The message is written for the person who uploaded the file or wrote the text.
 *
 * @since 2.1
 */
public class ProtoException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public ProtoException(final String message) {
        super(message);
    }

    public ProtoException(final String message, final Throwable cause) {
        super(message, cause);
    }
}
