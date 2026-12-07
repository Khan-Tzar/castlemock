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

package com.castlemock.service.mock.soap.project;

import com.castlemock.model.core.Service;
import com.castlemock.model.core.ServiceResult;
import com.castlemock.model.core.ServiceTask;
import com.castlemock.model.core.rule.ResponseRule;
import com.castlemock.model.core.rule.ResponseRules;
import com.castlemock.model.mock.soap.domain.SoapMockResponse;
import com.castlemock.model.mock.soap.domain.SoapOperation;
import com.castlemock.service.mock.soap.project.input.ChangeSoapOperationRuleInput;
import com.castlemock.service.mock.soap.project.output.UpdateSoapOperationOutput;

import java.util.List;
import java.util.Optional;

/**
 * Adds or removes a response rule of an operation. The rules are stored with the operation, so
 * the change is in the history, the export and the copy in git like every other change of it.
 */
@org.springframework.stereotype.Service
public class ChangeSoapOperationRuleService extends AbstractSoapProjectService
        implements Service<ChangeSoapOperationRuleInput, UpdateSoapOperationOutput> {

    @Override
    public ServiceResult<UpdateSoapOperationOutput> process(final ServiceTask<ChangeSoapOperationRuleInput> serviceTask) {
        final ChangeSoapOperationRuleInput input = serviceTask.getInput();
        final Optional<SoapOperation> updated = this.operationRepository.findOne(input.operationId())
                .filter(operation -> input.portId().equals(operation.getPortId()))
                .map(operation -> {
                    final List<ResponseRule> rules = input.removeRuleId() != null
                            ? ResponseRules.remove(operation.getResponseRules(), input.removeRuleId())
                            : ResponseRules.add(operation.getResponseRules(), input.rule(),
                                this.mockResponseRepository.findWithOperationId(operation.getId()).stream()
                                        .map(SoapMockResponse::getId).toList(),
                                serviceTask.getServiceConsumer());
                    return this.operationRepository.update(operation.getId(), operation.toBuilder().responseRules(rules).build());
                });
        return createServiceResult(UpdateSoapOperationOutput.builder()
                .operation(updated.orElse(null))
                .build());
    }
}
