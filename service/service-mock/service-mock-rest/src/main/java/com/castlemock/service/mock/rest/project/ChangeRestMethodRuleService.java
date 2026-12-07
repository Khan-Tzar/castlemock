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

package com.castlemock.service.mock.rest.project;

import com.castlemock.model.core.Service;
import com.castlemock.model.core.ServiceResult;
import com.castlemock.model.core.ServiceTask;
import com.castlemock.model.core.rule.ResponseRule;
import com.castlemock.model.core.rule.ResponseRules;
import com.castlemock.model.mock.rest.domain.RestMethod;
import com.castlemock.model.mock.rest.domain.RestMockResponse;
import com.castlemock.service.mock.rest.project.input.ChangeRestMethodRuleInput;
import com.castlemock.service.mock.rest.project.output.UpdateRestMethodOutput;

import java.util.List;
import java.util.Optional;

/**
 * Adds or removes a response rule of a method. The rules are stored with the method, so the
 * change is in the history, the export and the copy in git like every other change of it.
 */
@org.springframework.stereotype.Service
public class ChangeRestMethodRuleService extends AbstractRestProjectService
        implements Service<ChangeRestMethodRuleInput, UpdateRestMethodOutput> {

    @Override
    public ServiceResult<UpdateRestMethodOutput> process(final ServiceTask<ChangeRestMethodRuleInput> serviceTask) {
        final ChangeRestMethodRuleInput input = serviceTask.getInput();
        final Optional<RestMethod> updated = this.methodRepository.findOne(input.methodId())
                .filter(method -> input.resourceId().equals(method.getResourceId()))
                .map(method -> {
                    final List<ResponseRule> rules = input.removeRuleId() != null
                            ? ResponseRules.remove(method.getResponseRules(), input.removeRuleId())
                            : ResponseRules.add(method.getResponseRules(), input.rule(),
                                this.mockResponseRepository.findWithMethodId(method.getId()).stream()
                                        .map(RestMockResponse::getId).toList(),
                                serviceTask.getServiceConsumer());
                    return this.methodRepository.update(method.getId(), method.toBuilder().responseRules(rules).build());
                });
        return createServiceResult(UpdateRestMethodOutput.builder()
                .method(updated.orElse(null))
                .build());
    }
}
