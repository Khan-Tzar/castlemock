package com.castlemock.service.mock.grpc.project;

import com.castlemock.model.core.Service;
import com.castlemock.model.core.ServiceResult;
import com.castlemock.model.core.ServiceTask;
import com.castlemock.service.mock.grpc.project.input.ReadGrpcMockResponseInput;
import com.castlemock.service.mock.grpc.project.output.ReadGrpcMockResponseOutput;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
@org.springframework.stereotype.Service
public class ReadGrpcMockResponseService extends AbstractGrpcProjectService implements Service<ReadGrpcMockResponseInput, ReadGrpcMockResponseOutput> {

    /**
     * The process message is responsible for processing an incoming serviceTask and generate
     * a response based on the incoming serviceTask input
     * @param serviceTask The serviceTask that will be processed by the service
     * @return A result based on the processed incoming serviceTask
     * @see ServiceTask
     * @see ServiceResult
     */
    @Override
    public ServiceResult<ReadGrpcMockResponseOutput> process(ServiceTask<ReadGrpcMockResponseInput> serviceTask) {
        final ReadGrpcMockResponseInput input = serviceTask.getInput();
        return createServiceResult(ReadGrpcMockResponseOutput.builder()
                .mockResponse(this.mockResponseRepository.findOne(input.getGrpcMockResponseId())
                        .orElse(null))
                .build());
    }
}
