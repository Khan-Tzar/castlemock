/*
 Copyright 2020 Karl Dahlgren

 Licensed under the Apache License, Version 2.0 (the "License");
 you may not use this file except in compliance with the License.
 You may obtain a copy of the License at

   http://www.apache.org/licenses/LICENSE-2.0

 Unless required by applicable law or agreed to in writing, software
 distributed under the License is distributed on an "AS IS" BASIS,
 WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 See the License for the specific language governing permissions and
 limitations under the License.
 */

const mockResponseStatusFormatter = (status) => {
    if(status === "ENABLED"){
        return "Enabled";
    } else if(status === "DISABLED"){
        return "Disabled"
    }

    return status;
};

const methodResponseStrategy = (responseStrategy) => {
    if(responseStrategy === "RANDOM"){
        return "Random";
    } else if(responseStrategy === "SEQUENCE"){
        return "Sequence"
    } else if(responseStrategy === "JSON_PATH"){
        return "JSON path"
    }
    return responseStrategy;
};

const methodStatusFormatter = (status) => {
    if(status === "MOCKED"){
        return "Mocked";
    } else if(status === "DISABLED"){
        return "Disabled"
    } else if(status === "FORWARDED"){
        return "Forwarded"
    } else if(status === "RECORDING"){
        return "Recording"
    } else if(status === "RECORD_ONCE"){
        return "Record once"
    } else if(status === "ECHO"){
        return "Echo"
    }

    return status;
};

// The status codes of gRPC, by their number
const grpcStatusCodes = [
    {code: 0, name: "OK"},
    {code: 1, name: "CANCELLED"},
    {code: 2, name: "UNKNOWN"},
    {code: 3, name: "INVALID_ARGUMENT"},
    {code: 4, name: "DEADLINE_EXCEEDED"},
    {code: 5, name: "NOT_FOUND"},
    {code: 6, name: "ALREADY_EXISTS"},
    {code: 7, name: "PERMISSION_DENIED"},
    {code: 8, name: "RESOURCE_EXHAUSTED"},
    {code: 9, name: "FAILED_PRECONDITION"},
    {code: 10, name: "ABORTED"},
    {code: 11, name: "OUT_OF_RANGE"},
    {code: 12, name: "UNIMPLEMENTED"},
    {code: 13, name: "INTERNAL"},
    {code: 14, name: "UNAVAILABLE"},
    {code: 15, name: "DATA_LOSS"},
    {code: 16, name: "UNAUTHENTICATED"}
];

// A status code with its name: "5 NOT_FOUND". A code that is not in the table is shown as it is
const grpcStatusCodeFormatter = (code) => {
    if(code === null || code === undefined || code === ""){
        return "";
    }
    const found = grpcStatusCodes.find(candidate => candidate.code === Number(code));
    return found ? found.code + " " + found.name : String(code);
};

// How the messages of a method go: one request and one answer, or a stream of them
const methodKindFormatter = (method) => {
    const client = method != null && method.clientStreaming === true;
    const server = method != null && method.serverStreaming === true;
    if(client && server){
        return "Stream of requests, stream of answers";
    } else if(client){
        return "Stream of requests, one answer";
    } else if(server){
        return "One request, stream of answers";
    }
    return "One request, one answer";
};

// Where the mocks of all gRPC projects are called
const grpcPortText = "The gRPC port of the server (9090 unless the installation changed it), plain text.";

// A mocked method that has no enabled mock response answers every call with an error status
const methodNoResponseText = "No enabled response: every call is answered with the status UNIMPLEMENTED";

export {
    methodNoResponseText,
    mockResponseStatusFormatter,
    methodResponseStrategy,
    methodStatusFormatter,
    methodKindFormatter,
    grpcStatusCodes,
    grpcPortText,
    grpcStatusCodeFormatter
};
