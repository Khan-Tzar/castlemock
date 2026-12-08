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

import com.castlemock.model.core.ServiceTask;
import com.castlemock.model.mock.grpc.domain.GrpcProject;
import com.castlemock.model.mock.grpc.domain.GrpcProjectTestBuilder;
import com.castlemock.model.mock.grpc.domain.GrpcProtoFile;
import com.castlemock.model.mock.grpc.domain.GrpcProtoFileTestBuilder;
import com.castlemock.repository.grpc.project.GrpcMockResponseRepository;
import com.castlemock.repository.grpc.project.GrpcMethodRepository;
import com.castlemock.repository.grpc.project.GrpcProtoServiceRepository;
import com.castlemock.repository.grpc.project.GrpcProjectRepository;
import com.castlemock.repository.grpc.project.GrpcProtoFileRepository;
import com.castlemock.service.mock.grpc.project.input.ExportGrpcProjectInput;
import com.castlemock.service.mock.grpc.project.output.ExportGrpcProjectOutput;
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

class ExportGrpcProjectServiceTest {

    @Mock
    private GrpcProjectRepository repository;
    @Mock
    private GrpcProtoServiceRepository protoServiceRepository;
    @Mock
    private GrpcMethodRepository methodRepository;
    @Mock
    private GrpcMockResponseRepository mockResponseRepository;
    @Mock
    private GrpcProtoFileRepository resourceRepository;
    @InjectMocks
    private ExportGrpcProjectService service;

    private GrpcProject project;

    @BeforeEach
    void setup() {
        MockitoAnnotations.openMocks(this);
        project = GrpcProjectTestBuilder.builder().build();
        final GrpcProtoFile present = GrpcProtoFileTestBuilder.builder().id("present").name("present.wsdl").build();
        final GrpcProtoFile missing = GrpcProtoFileTestBuilder.builder().id("missing").name("missing.wsdl").build();
        Mockito.when(repository.findOne(project.getId())).thenReturn(Optional.of(project));
        Mockito.when(protoServiceRepository.findWithProjectId(project.getId())).thenReturn(List.of());
        Mockito.when(resourceRepository.findWithProjectId(project.getId())).thenReturn(List.of(present, missing));
        Mockito.when(resourceRepository.loadGrpcProtoFile("present")).thenReturn("<definitions/>");
        Mockito.when(resourceRepository.loadGrpcProtoFile("missing"))
                .thenThrow(new IllegalStateException("the file of its content is missing (grpc/resource/wsdl/missing.rsc)"));
    }

    private ExportGrpcProjectOutput export(final boolean leaveOutMissing) {
        return service.process(ServiceTask.of(ExportGrpcProjectInput.builder()
                .projectId(project.getId())
                .leaveOutMissing(leaveOutMissing)
                .build(), "user")).getOutput();
    }

    @Test
    @DisplayName("For a backup a resource whose file is missing is left out and named, the rest is exported")
    void testLeaveOutMissing() {
        final ExportGrpcProjectOutput output = export(true);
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
