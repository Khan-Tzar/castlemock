/*
 * Copyright 2018 Karl Dahlgren
 *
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

import com.castlemock.model.core.ServiceResult;
import com.castlemock.model.core.ServiceTask;
import com.castlemock.model.mock.grpc.domain.GrpcMockResponse;
import com.castlemock.model.mock.grpc.domain.GrpcMockResponseTestBuilder;
import com.castlemock.repository.grpc.project.GrpcMockResponseRepository;
import com.castlemock.service.mock.grpc.project.input.UpdateGrpcMockResponseInput;
import com.castlemock.service.mock.grpc.project.output.UpdateGrpcMockResponseOutput;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;

import java.util.Optional;

/**
 * @author Karl Dahlgren
 */
public class UpdateGrpcMockResponseServiceTest {

    @Mock
    private GrpcMockResponseRepository mockResponseRepository;

    @InjectMocks
    private UpdateGrpcMockResponseService service;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    public void testProcess(){
        final String projectId = "ProjectId";
        final String protoServiceId = "ProtoServiceId";
        final String method = "MethodId";
        final GrpcMockResponse mockResponse = GrpcMockResponseTestBuilder.builder().build();

        final UpdateGrpcMockResponseInput input = UpdateGrpcMockResponseInput.builder()
                .projectId(projectId)
                .protoServiceId(protoServiceId)
                .methodId(method)
                .mockResponseId(mockResponse.getId())
                .body(mockResponse.getBody())
                .httpHeaders(mockResponse.getHttpHeaders())
                .statusCode(mockResponse.getStatusCode())
                .name(mockResponse.getName())
                .status(mockResponse.getStatus())
                .usingExpressions(mockResponse.getUsingExpressions()
                        .orElse(null))
                .jsonPathExpressions(mockResponse.getJsonPathExpressions())
                .metadataQueries(mockResponse.getMetadataQueries())
                .build();
        final ServiceTask<UpdateGrpcMockResponseInput> serviceTask = ServiceTask.of(input, "user");


        Mockito.when(mockResponseRepository.findOne(mockResponse.getId())).thenReturn(Optional.of(mockResponse));
        Mockito.when(mockResponseRepository.update(Mockito.anyString(), Mockito.any(GrpcMockResponse.class))).thenReturn(mockResponse);

        final ServiceResult<UpdateGrpcMockResponseOutput> result = service.process(serviceTask);
        final UpdateGrpcMockResponseOutput output = result.getOutput();
        final GrpcMockResponse returnedGrpcMockResponse = output.getMockResponse()
                        .orElse(null);

        Assertions.assertNotNull(returnedGrpcMockResponse);
        Assertions.assertEquals(mockResponse.getId(), returnedGrpcMockResponse.getId());
        Assertions.assertEquals(mockResponse.getName(), returnedGrpcMockResponse.getName());
        Assertions.assertEquals(mockResponse.getStatus(), returnedGrpcMockResponse.getStatus());
        Assertions.assertEquals(mockResponse.getBody(), returnedGrpcMockResponse.getBody());
        Assertions.assertEquals(mockResponse.getStatusCode(), returnedGrpcMockResponse.getStatusCode());
        Assertions.assertEquals(mockResponse.getStatus(), returnedGrpcMockResponse.getStatus());
        Assertions.assertEquals(mockResponse.getUsingExpressions(), returnedGrpcMockResponse.getUsingExpressions());
        Assertions.assertEquals(mockResponse.getJsonPathExpressions(), returnedGrpcMockResponse.getJsonPathExpressions());

        Mockito.verify(mockResponseRepository, Mockito.times(1)).findOne(mockResponse.getId());
        Mockito.verify(mockResponseRepository, Mockito.times(1)).update(mockResponse.getId(), mockResponse);
    }

    private UpdateGrpcMockResponseInput.Builder input(final GrpcMockResponse mockResponse) {
        return UpdateGrpcMockResponseInput.builder()
                .projectId("ProjectId")
                .protoServiceId("ProtoServiceId")
                .methodId("MethodId")
                .mockResponseId(mockResponse.getId())
                .httpHeaders(mockResponse.getHttpHeaders())
                .statusCode(mockResponse.getStatusCode())
                .name(mockResponse.getName())
                .status(mockResponse.getStatus())
                .jsonPathExpressions(mockResponse.getJsonPathExpressions())
                .metadataQueries(mockResponse.getMetadataQueries());
    }

    @Test
    @org.junit.jupiter.api.DisplayName("An advanced template that cannot be read is refused with the line and the reason, and nothing is saved")
    public void testAdvancedTemplateRefused() {
        final GrpcMockResponse mockResponse = GrpcMockResponseTestBuilder.builder().build();
        Mockito.when(mockResponseRepository.findOne(mockResponse.getId())).thenReturn(Optional.of(mockResponse));

        final com.castlemock.model.core.template.TemplateException refused = Assertions.assertThrows(
                com.castlemock.model.core.template.TemplateException.class,
                () -> service.process(ServiceTask.of(input(mockResponse).body("<a>\n{{if true}}\n</a>").usingAdvancedTemplate(true).build(), "user")));
        Assertions.assertEquals("The advanced template cannot be read: line 2: the if of this line has no {{end}}", refused.getMessage());
        Mockito.verify(mockResponseRepository, Mockito.never()).update(Mockito.anyString(), Mockito.any(GrpcMockResponse.class));
    }

    @Test
    @org.junit.jupiter.api.DisplayName("The switch is saved, a client that does not send it leaves it, and the same text is saved as it is with the switch off")
    public void testAdvancedTemplateSwitch() {
        final GrpcMockResponse on = GrpcMockResponseTestBuilder.builder().usingAdvancedTemplate(true).build();
        Mockito.when(mockResponseRepository.findOne(on.getId())).thenReturn(Optional.of(on));
        Mockito.when(mockResponseRepository.update(Mockito.anyString(), Mockito.any(GrpcMockResponse.class)))
                .thenAnswer(call -> call.getArgument(1));

        final GrpcMockResponse kept = service.process(ServiceTask.of(input(on).body("{{if true}}a{{end}}").build(), "user"))
                .getOutput().getMockResponse().orElseThrow();
        Assertions.assertEquals(Optional.of(true), kept.getUsingAdvancedTemplate());

        final GrpcMockResponse off = service.process(ServiceTask.of(input(on).body("{{if true}}").usingAdvancedTemplate(false).build(), "user"))
                .getOutput().getMockResponse().orElseThrow();
        Assertions.assertEquals(Optional.of(false), off.getUsingAdvancedTemplate());
        Assertions.assertEquals("{{if true}}", off.getBody());
    }
}
