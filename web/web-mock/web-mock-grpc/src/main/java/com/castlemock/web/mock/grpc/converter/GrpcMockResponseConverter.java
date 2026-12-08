package com.castlemock.web.mock.grpc.converter;

import com.castlemock.model.mock.grpc.domain.GrpcMockResponse;
import com.castlemock.model.mock.grpc.domain.GrpcResponse;

public final class GrpcMockResponseConverter {

    private GrpcMockResponseConverter() {

    }

    public static GrpcResponse toGrpcResponse(final GrpcMockResponse mockResponse, final String body) {
        return GrpcResponse.builder()
                .body(body)
                .mockResponseName(mockResponse.getName())
                .httpHeaders(mockResponse.getHttpHeaders())
                .httpStatusCode(mockResponse.getHttpStatusCode())
                .contentEncodings(mockResponse.getContentEncodings())
                .build();
    }

}
