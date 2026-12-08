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

package com.castlemock.repository.core.file.http.converter;

import com.castlemock.model.core.callback.MockCallback;
import com.castlemock.repository.core.file.http.model.MockCallbackFile;

import java.util.List;
import java.util.stream.Collectors;

/** The callbacks of a mock response between the project and its file */
public final class MockCallbackConverter {

    private MockCallbackConverter() {

    }

    /** Nothing for a mock response without callbacks: its file stays as it was */
    public static List<MockCallbackFile> toFiles(final List<MockCallback> callbacks) {
        if (callbacks == null || callbacks.isEmpty()) {
            return null;
        }
        return callbacks.stream()
                .map(callback -> new MockCallbackFile(callback.method(), callback.url(),
                        callback.headers().stream()
                                .map(HttpHeaderConverter::toHttpHeaderFile)
                                .collect(Collectors.toList()),
                        callback.body(), callback.delay()))
                .collect(Collectors.toList());
    }

    public static List<MockCallback> toCallbacks(final List<MockCallbackFile> files) {
        if (files == null) {
            return List.of();
        }
        return files.stream()
                .map(file -> new MockCallback(file.getMethod(), file.getUrl(),
                        file.getHeaders().stream()
                                .map(HttpHeaderFileConverter::toHttpHeader)
                                .collect(Collectors.toList()),
                        file.getBody(), file.getDelay()))
                .collect(Collectors.toList());
    }
}
