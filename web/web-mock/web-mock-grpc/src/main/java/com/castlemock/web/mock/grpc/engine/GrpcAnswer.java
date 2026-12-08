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

import com.castlemock.model.core.http.HttpHeader;

import java.util.List;

/**
 * What a gRPC call is answered with.
 *
 * @param messages      The messages, in the order they are sent: one, or several for a stream
 * @param statusCode    The gRPC status code the call ends with; 0 is OK
 * @param statusMessage The text that goes with the status; can be null
 * @param metadata      The metadata sent before the messages
 * @since 2.1
 */
public record GrpcAnswer(List<byte[]> messages, int statusCode, String statusMessage, List<HttpHeader> metadata) {

    public static final int OK = 0;
    public static final int INVALID_ARGUMENT = 3;
    public static final int NOT_FOUND = 5;
    public static final int FAILED_PRECONDITION = 9;
    public static final int UNIMPLEMENTED = 12;
    public static final int INTERNAL = 13;
    public static final int UNAVAILABLE = 14;
    /** The highest code gRPC knows */
    public static final int MAX = 16;

    public static GrpcAnswer status(final int statusCode, final String statusMessage) {
        return new GrpcAnswer(List.of(), statusCode, statusMessage, List.of());
    }
}
