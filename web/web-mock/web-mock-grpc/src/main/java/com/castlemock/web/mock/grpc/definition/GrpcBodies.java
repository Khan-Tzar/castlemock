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

package com.castlemock.web.mock.grpc.definition;

import com.castlemock.service.mock.grpc.proto.ProtoException;
import com.castlemock.service.mock.grpc.proto.ProtoSchema;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.List;

/**
 * The body of a mock response as the messages that are sent: one for a method with one
 * answer, one per element of the JSON list for a method that answers with a stream.
 *
 * @since 2.1
 */
public final class GrpcBodies {

    private static final ObjectMapper MAPPER = JsonMapper.builderWithJackson2Defaults().build();

    private GrpcBodies() {
    }

    /**
     * @param method The full name of the method: package.Service/Method
     * @throws ProtoException When the body is not JSON or does not fit the type of the answer
     */
    public static List<byte[]> messages(final ProtoSchema schema, final String method, final String body) {
        final boolean stream = schema.getMethod(method)
                .orElseThrow(() -> new ProtoException("The .proto files have no method " + method))
                .serverStreaming();
        final String text = body == null ? "" : body.strip();
        if (!stream || !text.startsWith("[")) {
            // One answer. For a stream it is a stream of one message
            return List.of(schema.responseToMessage(method, text));
        }
        final JsonNode list;
        try {
            list = MAPPER.readTree(text);
        } catch (Exception exception) {
            throw new ProtoException("The body is not a JSON list of answers: " + exception.getMessage(), exception);
        }
        final List<byte[]> messages = new ArrayList<>();
        int number = 0;
        for (JsonNode element : list) {
            number++;
            try {
                messages.add(schema.responseToMessage(method, element.toString()));
            } catch (ProtoException exception) {
                throw new ProtoException("Answer " + number + " of the list: " + exception.getMessage(), exception);
            }
        }
        return messages;
    }
}
