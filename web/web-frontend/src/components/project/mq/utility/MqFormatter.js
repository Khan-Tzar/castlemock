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

const channelResponseStrategy = (responseStrategy) => {
    if(responseStrategy === "RANDOM"){
        return "Random";
    } else if(responseStrategy === "SEQUENCE"){
        return "Sequence"
    } else if(responseStrategy === "JSON_PATH"){
        return "JSON path"
    } else if(responseStrategy === "XPATH"){
        return "XPath"
    } else if(responseStrategy === "HEADER_MATCH"){
        return "Header"
    }
    return responseStrategy;
};

const channelStatusFormatter = (status) => {
    if(status === "MOCKED"){
        return "Mocked";
    } else if(status === "DISABLED"){
        return "Disabled"
    } else if(status === "ECHO"){
        return "Echo"
    }

    return status;
};

const brokerTypeFormatter = (type) => {
    if(type === "ARTEMIS"){
        return "JMS: Apache ActiveMQ Artemis";
    } else if(type === "ACTIVEMQ"){
        return "JMS: Apache ActiveMQ Classic"
    } else if(type === "KAFKA"){
        return "Apache Kafka"
    }
    return type;
};

// What a channel does with its two destinations, in a few words
const channelDirectionFormatter = (channel) => {
    if(channel == null){
        return "";
    }
    if(channel.requestDestination && channel.replyDestination){
        return "Reads and answers";
    } else if(channel.requestDestination){
        return "Only reads";
    }
    return "Only sends";
};

// What an event of a message queue project is: a message that was read, with or without an answer, or one that was sent by itself
const mqWhatHappened = (event) => {
    if(event == null || event.request == null){
        return "";
    }
    const sent = event.response ? "sent to " + (event.response.destination || "") : null;
    if(!event.request.uri){
        return sent ? "Sent without a request, " + sent : "";
    }
    return "Read from " + event.request.uri + (sent ? ", answer " + sent : ", not answered");
};

// A mocked channel that has no enabled mock response reads its messages and answers none
const channelNoResponseText = "No enabled response: the messages are read and not answered";

export {
    channelNoResponseText,
    mockResponseStatusFormatter,
    channelResponseStrategy,
    channelStatusFormatter,
    channelDirectionFormatter,
    brokerTypeFormatter,
    mqWhatHappened
};
