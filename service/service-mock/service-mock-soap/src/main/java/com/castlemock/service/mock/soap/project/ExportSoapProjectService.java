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

package com.castlemock.service.mock.soap.project;

import com.castlemock.model.core.Service;
import com.castlemock.model.core.ServiceResult;
import com.castlemock.model.core.ServiceTask;
import com.castlemock.model.core.utility.serializer.ExportContainerSerializer;
import com.castlemock.model.mock.soap.SoapExportContainer;
import com.castlemock.model.mock.soap.domain.SoapMockResponse;
import com.castlemock.model.mock.soap.domain.SoapOperation;
import com.castlemock.model.mock.soap.domain.SoapPort;
import com.castlemock.model.mock.soap.domain.SoapProject;
import com.castlemock.model.mock.soap.domain.SoapResource;
import com.castlemock.service.mock.soap.project.input.ExportSoapProjectInput;
import com.castlemock.service.mock.soap.project.output.ExportSoapProjectOutput;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
@org.springframework.stereotype.Service
public class ExportSoapProjectService extends AbstractSoapProjectService implements Service<ExportSoapProjectInput, ExportSoapProjectOutput> {

    private static final Logger LOGGER = LoggerFactory.getLogger(ExportSoapProjectService.class);

    /**
     * The process message is responsible for processing an incoming serviceTask and generate
     * a response based on the incoming serviceTask input
     * @param serviceTask The serviceTask that will be processed by the service
     * @return A result based on the processed incoming serviceTask
     * @see ServiceTask
     * @see ServiceResult
     */
    @Override
    public ServiceResult<ExportSoapProjectOutput> process(final ServiceTask<ExportSoapProjectInput> serviceTask) {
        final ExportSoapProjectInput input = serviceTask.getInput();
        final List<String> leftOut = new ArrayList<>();
        final Optional<String> serialized = repository.findOne(input.getProjectId())
                .map(project -> exportProject(project, input.isLeaveOutMissing() ? leftOut : null));

        return createServiceResult(ExportSoapProjectOutput.builder()
                .project(serialized.orElse(null))
                .leftOut(leftOut)
                .build());
    }

    /**
     * @param leftOut where a resource whose file cannot be read is named and left out; null when
     *                such a resource stops the export
     */
    private String exportProject(final SoapProject soapProject, final List<String> leftOut) {
        final List<SoapPort> ports = this.portRepository.findWithProjectId(soapProject.getId());
        final List<SoapResource> resources = new ArrayList<>();
        for (final SoapResource resource : this.resourceRepository.findWithProjectId(soapProject.getId())) {
            final String content;
            try {
                content = this.resourceRepository.loadSoapResource(resource.getId());
            } catch (RuntimeException exception) {
                if (leftOut == null) {
                    throw exception;
                }
                final String reason = "The " + resource.getType() + " resource " + resource.getName() + " (" + resource.getId()
                        + ") of the SOAP project " + soapProject.getName() + " (" + soapProject.getId()
                        + ") is left out: " + exception.getMessage();
                LOGGER.warn(reason);
                leftOut.add(reason);
                continue;
            }
            resources.add(resource.toBuilder().content(content).build());
        }
        final List<SoapOperation> operations = new ArrayList<>();
        final List<SoapMockResponse> mockResponses = new ArrayList<>();

        for(SoapPort port : ports){
            List<SoapOperation> tempOperations = this.operationRepository.findWithPortId(port.getId());
            operations.addAll(tempOperations);

            for(SoapOperation tempOperation : tempOperations){
                List<SoapMockResponse> tempMockResponses = this.mockResponseRepository.findWithOperationId(tempOperation.getId());
                mockResponses.addAll(tempMockResponses);
            }
        }

        final SoapExportContainer exportContainer = SoapExportContainer.builder()
                .project(soapProject)
                .ports(ports)
                .resources(resources)
                .operations(operations)
                .mockResponses(mockResponses)
                .build();

        return ExportContainerSerializer.serialize(exportContainer);
    }

}
