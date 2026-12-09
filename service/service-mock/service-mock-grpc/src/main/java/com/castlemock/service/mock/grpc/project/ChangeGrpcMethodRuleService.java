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

package com.castlemock.service.mock.grpc.project;

import com.castlemock.model.core.Service;
import com.castlemock.model.core.ServiceResult;
import com.castlemock.model.core.ServiceTask;
import com.castlemock.model.core.rule.ResponseRule;
import com.castlemock.model.core.rule.ResponseRuleSource;
import com.castlemock.model.core.rule.ResponseRules;
import com.castlemock.model.mock.grpc.domain.GrpcMockResponse;
import com.castlemock.model.mock.grpc.domain.GrpcMethod;
import com.castlemock.service.mock.grpc.project.input.ChangeGrpcMethodRuleInput;
import com.castlemock.service.mock.grpc.project.output.UpdateGrpcMethodOutput;

import java.util.List;
import java.util.Optional;

/**
 * Adds or removes a response rule of a method. The rules are stored with the method, so
 * the change is in the history, the export and the copy in git like every other change of it.
 */
@org.springframework.stereotype.Service
public class ChangeGrpcMethodRuleService extends AbstractGrpcProjectService
        implements Service<ChangeGrpcMethodRuleInput, UpdateGrpcMethodOutput> {

    @Override
    public ServiceResult<UpdateGrpcMethodOutput> process(final ServiceTask<ChangeGrpcMethodRuleInput> serviceTask) {
        final ChangeGrpcMethodRuleInput input = serviceTask.getInput();
        // The request of a gRPC call is kept as JSON: only a JSON path can read a value of it
        if (input.removeRuleId() == null && input.rule() != null && input.rule().source() != null
                && input.rule().source() != ResponseRuleSource.JSON_PATH) {
            throw new ResponseRules.RuleException("A rule of a gRPC method reads the value by a JSON path (JSON_PATH)");
        }
        final Optional<GrpcMethod> updated = this.methodRepository.findOne(input.methodId())
                .filter(method -> input.protoServiceId().equals(method.getProtoServiceId()))
                .map(method -> {
                    final List<ResponseRule> rules = input.removeRuleId() != null
                            ? ResponseRules.remove(method.getResponseRules(), input.removeRuleId())
                            : ResponseRules.add(method.getResponseRules(), input.rule(),
                                this.mockResponseRepository.findWithMethodId(method.getId()).stream()
                                        .map(GrpcMockResponse::getId).toList(),
                                serviceTask.getServiceConsumer());
                    return this.methodRepository.update(method.getId(), method.toBuilder().responseRules(rules).build());
                });
        return createServiceResult(UpdateGrpcMethodOutput.builder()
                .method(updated.orElse(null))
                .build());
    }
}
