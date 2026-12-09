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

import React, {PureComponent} from 'react';
import axios from "axios";

// The name of the request header that names the mock response of one request. It is a setting
// of the installation and is asked for once
let scenarioHeader = null;
const getScenarioHeader = () => {
    if (scenarioHeader === null) {
        scenarioHeader = axios
            .get(process.env.PUBLIC_URL + "/api/rest/core/mock/settings")
            .then(response => response.data.scenarioHeader || "X-Mock-Scenario")
            .catch(() => "X-Mock-Scenario");
    }
    return scenarioHeader;
};

// A header holds plain characters only: a name with other letters is sent percent-encoded
const headerValue = (name) => {
    // eslint-disable-next-line no-control-regex
    return /^[\x20-\x7E]*$/.test(name) ? name : encodeURIComponent(name);
};

/**
 * On the page of a mock response: the header line that gives this response to one request,
 * ready to copy. With kind "grpc" the line is a metadata entry of the call.
 */
class ScenarioLine extends PureComponent {

    constructor(props) {
        super(props);
        this.state = {header: ""};
    }

    componentDidMount() {
        getScenarioHeader().then(header => this.setState({header: header}));
    }

    render() {
        if (this.state.header === "" || !this.props.name) {
            return null;
        }
        return (
            <dl className="row">
                <dt className="col-sm-3 content-title">Only for one request</dt>
                <dd className="col-sm-9">
                    <code id="scenarioHeaderLine" style={{userSelect: "all"}}>{this.state.header}: {headerValue(this.props.name)}</code>
                    <div className="text-muted small">{this.props.kind === "grpc" ? "A call with this metadata entry" : "A request with this header"} gets this response, enabled or not.
                        Nothing changes for the other requests of the {this.props.target}.</div>
                </dd>
            </dl>
        );
    }
}

/**
 * On the page of an event: which response was given, and which one the request asked for.
 * With kind "grpc" the request asked with a metadata entry.
 */
class EventScenario extends PureComponent {

    constructor(props) {
        super(props);
        this.state = {header: ""};
    }

    componentDidMount() {
        getScenarioHeader().then(header => this.setState({header: header}));
    }

    render() {
        const event = this.props.event || {};
        const headers = (event.request && event.request.httpHeaders) || [];
        // A header without a value asks for nothing
        const asked = headers.find(header => this.state.header !== "" && header.name &&
            header.name.toLowerCase() === this.state.header.toLowerCase() && header.value && header.value.trim() !== "");
        const given = event.response && event.response.mockResponseName;
        return (
            <>
                {asked &&
                    <dl className="row">
                        <dt className="col-sm-3 content-title">Asked for the response</dt>
                        <dd className="col-sm-9" id="eventScenario">{asked.value} <span className="text-muted small">({this.props.kind === "grpc" ? "metadata entry" : "header"} {this.state.header})</span></dd>
                    </dl>
                }
                {event.caller &&
                    <dl className="row">
                        <dt className="col-sm-3 content-title">Caller</dt>
                        <dd className="col-sm-9" id="eventCaller">{event.caller}</dd>
                    </dl>
                }
                {event.chosenBy &&
                    <dl className="row">
                        <dt className="col-sm-3 content-title">Response chosen by</dt>
                        <dd className="col-sm-9" id="eventChosenBy">{event.chosenBy}</dd>
                    </dl>
                }
                {event.fault &&
                    <dl className="row">
                        <dt className="col-sm-3 content-title">Fault played</dt>
                        <dd className="col-sm-9" id="eventFault">{event.fault}</dd>
                    </dl>
                }
                {event.definition &&
                    <dl className="row">
                        <dt className="col-sm-3 content-title">Does not match the definition</dt>
                        <dd className="col-sm-9 definition-event" id="eventDefinition">{event.definition}</dd>
                    </dl>
                }
                {event.callbacks &&
                    <dl className="row">
                        <dt className="col-sm-3 content-title">Callbacks</dt>
                        <dd className="col-sm-9 definition-event" id="eventCallbacks">{event.callbacks}</dd>
                    </dl>
                }
                {(given || asked) &&
                    <dl className="row">
                        <dt className="col-sm-3 content-title">Given response</dt>
                        <dd className="col-sm-9" id="eventMockResponse">{given ? given : "none"}</dd>
                    </dl>
                }
            </>
        );
    }
}

export {ScenarioLine, EventScenario};
