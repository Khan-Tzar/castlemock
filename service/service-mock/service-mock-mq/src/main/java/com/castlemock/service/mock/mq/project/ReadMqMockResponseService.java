package com.castlemock.service.mock.mq.project;

import com.castlemock.model.core.Service;
import com.castlemock.model.core.ServiceResult;
import com.castlemock.model.core.ServiceTask;
import com.castlemock.service.mock.mq.project.input.ReadMqMockResponseInput;
import com.castlemock.service.mock.mq.project.output.ReadMqMockResponseOutput;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
@org.springframework.stereotype.Service
public class ReadMqMockResponseService extends AbstractMqProjectService implements Service<ReadMqMockResponseInput, ReadMqMockResponseOutput> {

    /**
     * The process message is responsible for processing an incoming serviceTask and generate
     * a response based on the incoming serviceTask input
     * @param serviceTask The serviceTask that will be processed by the service
     * @return A result based on the processed incoming serviceTask
     * @see ServiceTask
     * @see ServiceResult
     */
    @Override
    public ServiceResult<ReadMqMockResponseOutput> process(ServiceTask<ReadMqMockResponseInput> serviceTask) {
        final ReadMqMockResponseInput input = serviceTask.getInput();
        return createServiceResult(ReadMqMockResponseOutput.builder()
                .mockResponse(this.mockResponseRepository.findOne(input.getMqMockResponseId())
                        .orElse(null))
                .build());
    }
}
