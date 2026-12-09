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

package com.castlemock.service.mock.grpc.project.converter;

import com.castlemock.model.mock.grpc.domain.GrpcProtoService;

import java.util.List;
import java.util.Map;

/**
 * What the .proto files of an upload hold: the services with their methods, and the files
 * themselves by their path.
 *
 * @since 2.1
 */
public record GrpcProtoServiceConverterResult(List<GrpcProtoService> protoServices, Map<String, String> files) {
}
