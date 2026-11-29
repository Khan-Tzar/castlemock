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

import com.castlemock.model.core.ServiceResult;
import com.castlemock.model.core.ServiceTask;
import com.castlemock.model.mock.rest.domain.RestMockResponse;
import com.castlemock.model.mock.rest.domain.RestMockResponseTestBuilder;
import com.castlemock.repository.rest.project.RestMockResponseRepository;
import com.castlemock.service.mock.rest.project.input.DuplicateRestMockResponsesInput;
import com.castlemock.service.mock.rest.project.output.DuplicateRestMockResponsesOutput;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;

import java.util.Optional;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;

public class DuplicateRestMockResponsesServiceTest {

    @Mock
    private RestMockResponseRepository mockResponseRepository;

    @InjectMocks
    private DuplicateRestMockResponsesService service;

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    public void testProcess() {
        final RestMockResponse mockResponse = RestMockResponseTestBuilder.builder().build();
        Mockito.when(mockResponseRepository.findOne(mockResponse.getId())).thenReturn(Optional.of(mockResponse));

        final ServiceResult<DuplicateRestMockResponsesOutput> serviceResult = service.process(ServiceTask.of(input(mockResponse.getId()), "user"));

        Assertions.assertNotNull(serviceResult.getOutput());

        final ArgumentCaptor<RestMockResponse> saved = ArgumentCaptor.forClass(RestMockResponse.class);
        Mockito.verify(mockResponseRepository, Mockito.times(1)).save(saved.capture());

        // The copy is a new mock response: its own id, everything else as in the original
        final RestMockResponse copy = saved.getValue();
        Assertions.assertNotNull(copy.getId());
        Assertions.assertNotEquals(mockResponse.getId(), copy.getId());
        Assertions.assertEquals(mockResponse, copy.toBuilder().id(mockResponse.getId()).build());
    }

    @Test
    public void testProcessUnknownMockResponse() {
        Mockito.when(mockResponseRepository.findOne("Unknown")).thenReturn(Optional.empty());

        final ServiceResult<DuplicateRestMockResponsesOutput> serviceResult = service.process(ServiceTask.of(input("Unknown"), "user"));

        Assertions.assertNotNull(serviceResult.getOutput());
        Mockito.verify(mockResponseRepository, Mockito.never()).save(any());
    }

    private static DuplicateRestMockResponsesInput input(final String mockResponseId) {
        return DuplicateRestMockResponsesInput.builder()
                .projectId("ProjectId")
                .applicationId("ApplicationId")
                .resourceId("ResourceId")
                .methodId("MethodId")
                .mockResponseIds(Set.of(mockResponseId))
                .build();
    }

}
