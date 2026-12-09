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

package com.castlemock.service.mock.grpc.project.input;

import com.castlemock.model.core.Input;
import com.castlemock.model.core.rule.ResponseRules;

import java.util.Objects;

/**
 * Adds a response rule to an method (rule set) or removes one (removeRuleId set).
 */
public record ChangeGrpcMethodRuleInput(String projectId, String protoServiceId, String methodId,
                                           ResponseRules.Request rule, String removeRuleId) implements Input {

    public ChangeGrpcMethodRuleInput {
        Objects.requireNonNull(projectId, "projectId");
        Objects.requireNonNull(protoServiceId, "protoServiceId");
        Objects.requireNonNull(methodId, "methodId");
    }
}
