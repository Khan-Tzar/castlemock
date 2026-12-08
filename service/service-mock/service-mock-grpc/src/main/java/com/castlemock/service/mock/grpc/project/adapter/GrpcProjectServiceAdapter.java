/*
 * Copyright 2015 Karl Dahlgren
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

package com.castlemock.service.mock.grpc.project.adapter;

import com.castlemock.service.mock.grpc.project.input.DeleteGrpcProjectInput;
import com.castlemock.service.mock.grpc.project.input.ExportGrpcProjectInput;
import com.castlemock.service.mock.grpc.project.input.ImportGrpcProjectInput;
import com.castlemock.service.mock.grpc.project.output.ExportGrpcProjectOutput;
import java.util.Optional;
import com.castlemock.model.core.ServiceProcessor;
import com.castlemock.model.core.service.project.ProjectServiceAdapter;
import com.castlemock.model.mock.grpc.domain.GrpcProject;
import com.castlemock.service.mock.grpc.project.input.ReadAllGrpcProjectsInput;
import com.castlemock.service.mock.grpc.project.output.ReadAllGrpcProjectsOutput;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * The GRPC project service adapter is responsible for providing the basic functionality for all the
 * project services.
 * @author Karl Dahlgren
 * @since 1.0
 * @see GrpcProject
 */
@Service
public class GrpcProjectServiceAdapter implements ProjectServiceAdapter<GrpcProject> {

    @Autowired
    private ServiceProcessor serviceProcessor;

    /**
     * The method is responsible for retrieving all instances from all the various service types.
     * @return A list containing all the instance independent from type
     */
    @Override
    public List<GrpcProject> readAll() {
        final ReadAllGrpcProjectsOutput output = serviceProcessor.process(ReadAllGrpcProjectsInput.builder().build());
        return output.getProjects();
    }

    @Override
    public String getType() {
        return "grpc";
    }

    @Override
    public Optional<String> exportProject(final String projectId) {
        final ExportGrpcProjectOutput output = serviceProcessor.process(ExportGrpcProjectInput.builder()
                .projectId(projectId)
                .build());
        return output.getProject();
    }

    @Override
    public Optional<com.castlemock.model.core.service.project.ExportedProject> exportProjectForBackup(final String projectId) {
        final ExportGrpcProjectOutput output = serviceProcessor.process(ExportGrpcProjectInput.builder()
                .projectId(projectId)
                .leaveOutMissing(true)
                .build());
        return output.getProject()
                .map(project -> new com.castlemock.model.core.service.project.ExportedProject(project, output.getLeftOut()));
    }

    @Override
    public void importProject(final String exportedProject) {
        serviceProcessor.process(ImportGrpcProjectInput.builder()
                .projectRaw(exportedProject)
                .build());
    }

    @Override
    public void deleteProject(final String projectId) {
        serviceProcessor.process(DeleteGrpcProjectInput.builder()
                .projectId(projectId)
                .build());
    }

}
