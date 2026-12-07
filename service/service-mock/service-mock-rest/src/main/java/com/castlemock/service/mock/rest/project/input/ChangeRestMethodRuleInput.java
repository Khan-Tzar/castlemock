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

package com.castlemock.service.mock.rest.project.input;

import com.castlemock.model.core.Input;
import com.castlemock.model.core.rule.ResponseRules;

import java.util.Objects;

/**
 * Adds a response rule to a method (rule set) or removes one (removeRuleId set).
 */
public record ChangeRestMethodRuleInput(String projectId, String applicationId, String resourceId, String methodId,
                                        ResponseRules.Request rule, String removeRuleId) implements Input {

    public ChangeRestMethodRuleInput {
        Objects.requireNonNull(projectId, "projectId");
        Objects.requireNonNull(applicationId, "applicationId");
        Objects.requireNonNull(resourceId, "resourceId");
        Objects.requireNonNull(methodId, "methodId");
    }
}
