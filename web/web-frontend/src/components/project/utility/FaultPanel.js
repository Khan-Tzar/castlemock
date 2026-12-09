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
import validateErrorResponse from "../../../utility/HttpResponseValidator";

const describe = (fault) => {
    if (fault.type === "DELAY") {
        return fault.millisMax > fault.millisMin
            ? "every answer is delayed by a random time between " + fault.millisMin + " and " + fault.millisMax + " ms"
            : "every answer is delayed by " + fault.millisMin + " ms";
    } else if (fault.type === "NO_ANSWER") {
        return "no call is answered: the connection stays open for " + fault.seconds + " s and is closed then";
    } else if (fault.type === "DROP") {
        return "the connection of every call is closed without an answer";
    } else if (fault.type === "EMPTY") {
        return "every answer has an empty body";
    } else if (fault.type === "CUT") {
        return "every answer is cut in the middle";
    } else if (fault.type === "ERROR_SHARE") {
        return fault.percent + " % of the calls get the response \"" + fault.mockResponseName + "\"";
    }
    return fault.type;
};

/**
 * The fault of an operation or method: a clear line while one is on, with who set it and until
 * when, and the dialog that sets one. A fault changes the answers for everybody who calls the
 * operation or method, so it is shown to everybody.
 */
class FaultPanel extends PureComponent {

    constructor(props) {
        super(props);
        this.state = {
            fault: null,
            header: "X-Mock-Fault",
            open: false,
            type: "DELAY",
            millisMin: "1000",
            millisMax: "",
            seconds: "30",
            percent: "20",
            mockResponseId: "",
            minutes: "60",
            error: ""
        };
        this.load = this.load.bind(this);
        this.onSetClick = this.onSetClick.bind(this);
        this.onStopClick = this.onStopClick.bind(this);
    }

    componentDidMount() {
        axios.get(process.env.PUBLIC_URL + "/api/rest/core/mock/settings")
            .then(response => this.setState({header: response.data.faultHeader || "X-Mock-Fault"}))
            .catch(() => {});
        this.load();
        this.timer = window.setInterval(this.load, 60000);
    }

    componentWillUnmount() {
        window.clearInterval(this.timer);
    }

    load() {
        if (!this.props.targetId) {
            return;
        }
        axios.get(process.env.PUBLIC_URL + "/api/rest/core/mock/fault", {params: {kind: this.props.kind, targetId: this.props.targetId}})
            .then(response => this.setState({fault: response.status === 200 ? response.data : null}))
            .catch(() => {});
    }

    onSetClick() {
        const number = (value) => value === "" ? null : Number(value);
        const response = (this.props.mockResponses || []).find(candidate => candidate.id === this.state.mockResponseId);
        axios.put(process.env.PUBLIC_URL + "/api/rest/core/mock/fault", {
            kind: this.props.kind,
            projectId: this.props.projectId,
            targetId: this.props.targetId,
            type: this.state.type,
            millisMin: number(this.state.millisMin),
            millisMax: number(this.state.millisMax),
            seconds: number(this.state.seconds),
            percent: number(this.state.percent),
            mockResponseId: this.state.mockResponseId === "" ? null : this.state.mockResponseId,
            mockResponseName: response ? response.name : null,
            minutes: number(this.state.minutes)
        })
            .then(() => {
                this.setState({open: false, error: ""});
                this.load();
            })
            .catch(error => {
                if (error.response && error.response.status === 400 && error.response.data && error.response.data.message) {
                    this.setState({error: error.response.data.message});
                    return;
                }
                validateErrorResponse(error);
            });
    }

    onStopClick() {
        axios.delete(process.env.PUBLIC_URL + "/api/rest/core/mock/fault", {params: {kind: this.props.kind, targetId: this.props.targetId}})
            .then(this.load)
            .catch(error => {
                if (error.response && error.response.status === 404) {
                    this.load();
                    return;
                }
                validateErrorResponse(error);
            });
    }

    render() {
        const fault = this.state.fault;
        const type = this.state.type;
        const header = this.state.header;
        // A gRPC call carries metadata where an HTTP request carries headers
        const grpc = this.props.kind === "GRPC";
        return (
            <div>
                {fault !== null &&
                    <div className="alert alert-danger" role="alert" id="faultOn">
                        <strong>A fault is on:</strong> {describe(fault)}. Set by {fault.username}{" "}
                        {fault.until ? "until " + new Date(fault.until).toLocaleString() : "with no end, until it is switched off"}.
                        {" "}<button type="button" className="btn btn-danger btn-sm ml-2" id="faultStopButton" onClick={this.onStopClick}>Switch the fault off</button>
                    </div>
                }
                {this.props.networkDelay &&
                    <p className="text-muted small" id="faultFixedDelay">The {this.props.target} has a fixed delay of {this.props.networkDelay} ms in its own settings (<em>Simulate network delay</em>). It is added to every answer, also next to a fault.</p>
                }
                <button type="button" className="btn btn-outline-danger btn-sm mb-3" id="faultOpenButton" onClick={() => this.setState({open: true, error: ""})}>Simulate a fault...</button>
                {this.state.open &&
                    <div>
                        <div className="modal fade show d-block" id="faultModal" tabIndex="-1" role="dialog">
                            <div className="modal-dialog modal-dialog-centered modal-lg" role="document">
                                <div className="modal-content">
                                    <div className="modal-header">
                                        <h5 className="modal-title">Simulate a fault</h5>
                                        <button type="button" className="close" aria-label="Close" onClick={() => this.setState({open: false})}>
                                            <span aria-hidden="true">&times;</span>
                                        </button>
                                    </div>
                                    <div className="modal-body">
                                        <div className="alert alert-warning">The fault is played for <strong>everybody</strong> who calls this {this.props.target}, until it is switched off or its time is over.
                                            For one request only, do not set it here: send the {grpc ? "metadata entry" : "header"} shown below.</div>
                                        {this.state.error !== "" &&
                                            <div className="alert alert-danger" id="faultError">{this.state.error}</div>
                                        }
                                        <div className="form-group row">
                                            <label className="col-sm-3 col-form-label">Fault</label>
                                            <div className="col-sm-9">
                                                <select id="faultType" className="form-control" value={type} onChange={event => this.setState({type: event.target.value})}>
                                                    <option value="DELAY">Delay: the answer comes later</option>
                                                    <option value="NO_ANSWER">No answer: the connection stays open, then it is closed</option>
                                                    <option value="DROP">{grpc ? "Dropped connection: the status UNAVAILABLE at once, without an answer" : "Dropped connection: closed at once, without an answer"}</option>
                                                    <option value="EMPTY">{grpc ? "Broken answer: an empty message" : "Broken answer: an empty body"}</option>
                                                    <option value="CUT">{grpc ? "Broken answer: cut in the middle, then the status UNAVAILABLE" : "Broken answer: cut in the middle"}</option>
                                                    <option value="ERROR_SHARE">Share of errors: some calls get a chosen response</option>
                                                </select>
                                            </div>
                                        </div>
                                        {type === "DELAY" &&
                                            <div className="form-group row">
                                                <label className="col-sm-3 col-form-label">Milliseconds</label>
                                                <div className="col-sm-4"><input type="number" id="faultMillisMin" className="form-control" value={this.state.millisMin} onChange={event => this.setState({millisMin: event.target.value})}/></div>
                                                <label className="col-sm-1 col-form-label">to</label>
                                                <div className="col-sm-4"><input type="number" id="faultMillisMax" className="form-control" placeholder="empty: a fixed time" value={this.state.millisMax} onChange={event => this.setState({millisMax: event.target.value})}/></div>
                                            </div>
                                        }
                                        {type === "NO_ANSWER" &&
                                            <div className="form-group row">
                                                <label className="col-sm-3 col-form-label">Seconds</label>
                                                <div className="col-sm-4"><input type="number" id="faultSeconds" className="form-control" value={this.state.seconds} onChange={event => this.setState({seconds: event.target.value})}/></div>
                                                <div className="col-sm-5 text-muted small">At most 300. Choose more than the timeout of the caller.</div>
                                            </div>
                                        }
                                        {type === "ERROR_SHARE" &&
                                            <div>
                                                <div className="form-group row">
                                                    <label className="col-sm-3 col-form-label">Percent of the calls</label>
                                                    <div className="col-sm-4"><input type="number" id="faultPercent" className="form-control" value={this.state.percent} onChange={event => this.setState({percent: event.target.value})}/></div>
                                                </div>
                                                <div className="form-group row">
                                                    <label className="col-sm-3 col-form-label">Get the response</label>
                                                    <div className="col-sm-9">
                                                        <select id="faultResponse" className="form-control" value={this.state.mockResponseId} onChange={event => this.setState({mockResponseId: event.target.value})}>
                                                            <option value="">Choose a mock response</option>
                                                            {(this.props.mockResponses || []).map(response => <option key={response.id} value={response.id}>{response.name}</option>)}
                                                        </select>
                                                        <div className="text-muted small mt-1">It can be a disabled one. The other calls are answered as usual.</div>
                                                    </div>
                                                </div>
                                            </div>
                                        }
                                        <div className="form-group row">
                                            <label className="col-sm-3 col-form-label">Switch off after</label>
                                            <div className="col-sm-9">
                                                <select id="faultMinutes" className="form-control" value={this.state.minutes} onChange={event => this.setState({minutes: event.target.value})}>
                                                    <option value="15">15 minutes</option>
                                                    <option value="60">1 hour</option>
                                                    <option value="240">4 hours</option>
                                                    <option value="1440">1 day</option>
                                                    <option value="">No end: until somebody switches it off</option>
                                                </select>
                                            </div>
                                        </div>
                                        <hr/>
                                        <p className="mb-1">For one request only, nothing is set here. The request carries one of these {grpc ? "metadata entries" : "headers"}:</p>
                                        <code id="faultHeaderLines" style={{whiteSpace: "pre-line"}}>{header + ": delay=500\n" + header + ": delay=200-800\n" + header + ": no-answer=30\n" + header + ": drop\n" + header + ": empty\n" + header + ": cut"}</code>
                                    </div>
                                    <div className="modal-footer">
                                        <button type="button" className="btn btn-secondary" onClick={() => this.setState({open: false})}>Cancel</button>
                                        <button type="button" className="btn btn-danger" id="faultSetButton" onClick={this.onSetClick}>Switch the fault on for everybody</button>
                                    </div>
                                </div>
                            </div>
                        </div>
                        <div className="modal-backdrop fade show"/>
                    </div>
                }
            </div>
        );
    }
}

export default FaultPanel;
