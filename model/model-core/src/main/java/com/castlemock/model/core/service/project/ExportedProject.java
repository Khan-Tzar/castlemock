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

package com.castlemock.model.core.service.project;

import java.util.List;
import java.util.Objects;

/**
 * A project in the format of an exported project, and the parts of it that could not be read
 * and are not in it (a resource whose file is missing), one sentence each.
 */
public record ExportedProject(String project, List<String> leftOut) {

    public ExportedProject {
        Objects.requireNonNull(project, "project");
        leftOut = leftOut == null ? List.of() : List.copyOf(leftOut);
    }
}
