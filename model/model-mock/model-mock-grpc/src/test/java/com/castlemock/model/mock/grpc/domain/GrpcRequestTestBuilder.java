/*
 * Copyright 2024 Karl Dahlgren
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

package com.castlemock.model.mock.grpc.domain;


import java.util.Set;

public final class GrpcRequestTestBuilder {

    public static GrpcRequest.Builder builder(){
        final String body = """
                <grpc:Envelope xmlns:grpc="http://www.w3.org/2003/05/grpc-envelope" xmlns:web="http://www.castlemock.com/">
                   <grpc:Header/>
                   <grpc:Body>
                      <web:ServiceName>
                         <web:value>Input</web:value>
                      </web:ServiceName>
                   </grpc:Body>
                </grpc:Envelope>""";

        return GrpcRequest.builder()
                .body(body)
                .contentType("application/json")
                .httpHeaders(Set.of())
                .methodName("ServiceName")
                .uri("uri");
    }


    public static GrpcRequest build() {
        return builder().build();
    }
}
