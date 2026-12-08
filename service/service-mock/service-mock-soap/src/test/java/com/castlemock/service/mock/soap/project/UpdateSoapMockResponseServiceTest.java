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

package com.castlemock.service.mock.soap.project;

import com.castlemock.model.core.ServiceResult;
import com.castlemock.model.core.ServiceTask;
import com.castlemock.model.mock.soap.domain.SoapMockResponse;
import com.castlemock.model.mock.soap.domain.SoapMockResponseTestBuilder;
import com.castlemock.repository.soap.project.SoapMockResponseRepository;
import com.castlemock.service.mock.soap.project.input.UpdateSoapMockResponseInput;
import com.castlemock.service.mock.soap.project.output.UpdateSoapMockResponseOutput;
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
public class UpdateSoapMockResponseServiceTest {

    @Mock
    private SoapMockResponseRepository mockResponseRepository;

    @InjectMocks
    private UpdateSoapMockResponseService service;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    public void testProcess(){
        final String projectId = "ProjectId";
        final String portId = "PortId";
        final String operation = "OperationId";
        final SoapMockResponse mockResponse = SoapMockResponseTestBuilder.builder().build();

        final UpdateSoapMockResponseInput input = UpdateSoapMockResponseInput.builder()
                .projectId(projectId)
                .portId(portId)
                .operationId(operation)
                .mockResponseId(mockResponse.getId())
                .body(mockResponse.getBody())
                .httpHeaders(mockResponse.getHttpHeaders())
                .httpStatusCode(mockResponse.getHttpStatusCode())
                .name(mockResponse.getName())
                .status(mockResponse.getStatus())
                .usingExpressions(mockResponse.getUsingExpressions()
                        .orElse(null))
                .xpathExpressions(mockResponse.getXpathExpressions())
                .build();
        final ServiceTask<UpdateSoapMockResponseInput> serviceTask = ServiceTask.of(input, "user");


        Mockito.when(mockResponseRepository.findOne(mockResponse.getId())).thenReturn(Optional.of(mockResponse));
        Mockito.when(mockResponseRepository.update(Mockito.anyString(), Mockito.any(SoapMockResponse.class))).thenReturn(mockResponse);

        final ServiceResult<UpdateSoapMockResponseOutput> result = service.process(serviceTask);
        final UpdateSoapMockResponseOutput output = result.getOutput();
        final SoapMockResponse returnedSoapMockResponse = output.getMockResponse()
                        .orElse(null);

        Assertions.assertNotNull(returnedSoapMockResponse);
        Assertions.assertEquals(mockResponse.getId(), returnedSoapMockResponse.getId());
        Assertions.assertEquals(mockResponse.getName(), returnedSoapMockResponse.getName());
        Assertions.assertEquals(mockResponse.getStatus(), returnedSoapMockResponse.getStatus());
        Assertions.assertEquals(mockResponse.getBody(), returnedSoapMockResponse.getBody());
        Assertions.assertEquals(mockResponse.getHttpStatusCode(), returnedSoapMockResponse.getHttpStatusCode());
        Assertions.assertEquals(mockResponse.getStatus(), returnedSoapMockResponse.getStatus());
        Assertions.assertEquals(mockResponse.getUsingExpressions(), returnedSoapMockResponse.getUsingExpressions());
        Assertions.assertEquals(mockResponse.getXpathExpressions(), returnedSoapMockResponse.getXpathExpressions());

        Mockito.verify(mockResponseRepository, Mockito.times(1)).findOne(mockResponse.getId());
        Mockito.verify(mockResponseRepository, Mockito.times(1)).update(mockResponse.getId(), mockResponse);
    }

    private UpdateSoapMockResponseInput.Builder input(final SoapMockResponse mockResponse) {
        return UpdateSoapMockResponseInput.builder()
                .projectId("ProjectId")
                .portId("PortId")
                .operationId("OperationId")
                .mockResponseId(mockResponse.getId())
                .httpHeaders(mockResponse.getHttpHeaders())
                .httpStatusCode(mockResponse.getHttpStatusCode())
                .name(mockResponse.getName())
                .status(mockResponse.getStatus())
                .xpathExpressions(mockResponse.getXpathExpressions());
    }

    @Test
    @org.junit.jupiter.api.DisplayName("An advanced template that cannot be read is refused with the line and the reason, and nothing is saved")
    public void testAdvancedTemplateRefused() {
        final SoapMockResponse mockResponse = SoapMockResponseTestBuilder.builder().build();
        Mockito.when(mockResponseRepository.findOne(mockResponse.getId())).thenReturn(Optional.of(mockResponse));

        final com.castlemock.model.core.template.TemplateException refused = Assertions.assertThrows(
                com.castlemock.model.core.template.TemplateException.class,
                () -> service.process(ServiceTask.of(input(mockResponse).body("<a>\n{{if true}}\n</a>").usingAdvancedTemplate(true).build(), "user")));
        Assertions.assertEquals("The advanced template cannot be read: line 2: the if of this line has no {{end}}", refused.getMessage());
        Mockito.verify(mockResponseRepository, Mockito.never()).update(Mockito.anyString(), Mockito.any(SoapMockResponse.class));
    }

    @Test
    @org.junit.jupiter.api.DisplayName("The switch is saved, a client that does not send it leaves it, and the same text is saved as it is with the switch off")
    public void testAdvancedTemplateSwitch() {
        final SoapMockResponse on = SoapMockResponseTestBuilder.builder().usingAdvancedTemplate(true).build();
        Mockito.when(mockResponseRepository.findOne(on.getId())).thenReturn(Optional.of(on));
        Mockito.when(mockResponseRepository.update(Mockito.anyString(), Mockito.any(SoapMockResponse.class)))
                .thenAnswer(call -> call.getArgument(1));

        final SoapMockResponse kept = service.process(ServiceTask.of(input(on).body("{{if true}}a{{end}}").build(), "user"))
                .getOutput().getMockResponse().orElseThrow();
        Assertions.assertEquals(Optional.of(true), kept.getUsingAdvancedTemplate());

        final SoapMockResponse off = service.process(ServiceTask.of(input(on).body("{{if true}}").usingAdvancedTemplate(false).build(), "user"))
                .getOutput().getMockResponse().orElseThrow();
        Assertions.assertEquals(Optional.of(false), off.getUsingAdvancedTemplate());
        Assertions.assertEquals("{{if true}}", off.getBody());
    }
}
