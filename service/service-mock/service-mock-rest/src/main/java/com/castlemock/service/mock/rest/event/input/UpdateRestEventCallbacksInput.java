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

package com.castlemock.service.mock.rest.event.input;

import com.castlemock.model.core.Input;

import java.util.Objects;

/**
 * The results of the callbacks of one request, for its event.
 *
 * @param eventId   the event of the request
 * @param callbacks one callback per line, with its result
 */
public record UpdateRestEventCallbacksInput(String eventId, String callbacks) implements Input {

    public UpdateRestEventCallbacksInput {
        Objects.requireNonNull(eventId, "eventId");
    }
}
