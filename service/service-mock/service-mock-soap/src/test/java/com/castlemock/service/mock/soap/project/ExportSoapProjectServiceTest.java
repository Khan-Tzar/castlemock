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

import com.castlemock.model.core.ServiceTask;
import com.castlemock.model.mock.soap.domain.SoapProject;
import com.castlemock.model.mock.soap.domain.SoapProjectTestBuilder;
import com.castlemock.model.mock.soap.domain.SoapResource;
import com.castlemock.model.mock.soap.domain.SoapResourceTestBuilder;
import com.castlemock.repository.soap.project.SoapMockResponseRepository;
import com.castlemock.repository.soap.project.SoapOperationRepository;
import com.castlemock.repository.soap.project.SoapPortRepository;
import com.castlemock.repository.soap.project.SoapProjectRepository;
import com.castlemock.repository.soap.project.SoapResourceRepository;
import com.castlemock.service.mock.soap.project.input.ExportSoapProjectInput;
import com.castlemock.service.mock.soap.project.output.ExportSoapProjectOutput;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExportSoapProjectServiceTest {

    @Mock
    private SoapProjectRepository repository;
    @Mock
    private SoapPortRepository portRepository;
    @Mock
    private SoapOperationRepository operationRepository;
    @Mock
    private SoapMockResponseRepository mockResponseRepository;
    @Mock
    private SoapResourceRepository resourceRepository;
    @InjectMocks
    private ExportSoapProjectService service;

    private SoapProject project;

    @BeforeEach
    void setup() {
        MockitoAnnotations.openMocks(this);
        project = SoapProjectTestBuilder.builder().build();
        final SoapResource present = SoapResourceTestBuilder.builder().id("present").name("present.wsdl").build();
        final SoapResource missing = SoapResourceTestBuilder.builder().id("missing").name("missing.wsdl").build();
        Mockito.when(repository.findOne(project.getId())).thenReturn(Optional.of(project));
        Mockito.when(portRepository.findWithProjectId(project.getId())).thenReturn(List.of());
        Mockito.when(resourceRepository.findWithProjectId(project.getId())).thenReturn(List.of(present, missing));
        Mockito.when(resourceRepository.loadSoapResource("present")).thenReturn("<definitions/>");
        Mockito.when(resourceRepository.loadSoapResource("missing"))
                .thenThrow(new IllegalStateException("the file of its content is missing (soap/resource/wsdl/missing.rsc)"));
    }

    private ExportSoapProjectOutput export(final boolean leaveOutMissing) {
        return service.process(ServiceTask.of(ExportSoapProjectInput.builder()
                .projectId(project.getId())
                .leaveOutMissing(leaveOutMissing)
                .build(), "user")).getOutput();
    }

    @Test
    @DisplayName("For a backup a resource whose file is missing is left out and named, the rest is exported")
    void testLeaveOutMissing() {
        final ExportSoapProjectOutput output = export(true);
        final String exported = output.getProject().orElseThrow();
        assertTrue(exported.contains("present.wsdl"));
        assertFalse(exported.contains("missing.wsdl"));
        assertEquals(1, output.getLeftOut().size());
        assertTrue(output.getLeftOut().get(0).contains("missing.wsdl (missing)"));
        assertTrue(output.getLeftOut().get(0).contains("the file of its content is missing"));
    }

    @Test
    @DisplayName("An export from the page still stops at a resource whose file is missing")
    void testExportStops() {
        assertThrows(IllegalStateException.class, () -> export(false));
    }
}
