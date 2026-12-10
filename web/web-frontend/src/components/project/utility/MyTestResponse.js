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
import {helpAddress} from "../../help/HelpMarkdown";

// The help of the running version, opened in a new tab
const GUIDE = helpAddress("a-response-only-for-your-test");
const NOTE_OFF = "castlemock.myTest.noteOff";
const NEW_SEEN = "castlemock.myTest.newSeen";
const SWITCHED_OFF_EVENT = "castlemock-switched-off";

const stored = (key) => {
    try {
        return window.localStorage.getItem(key) === "true";
    } catch (error) {
        return false;
    }
};
const store = (key) => {
    try {
        window.localStorage.setItem(key, "true");
    } catch (error) {
        // Without the storage the line simply comes again
    }
};

// Tells the note that responses were switched off the usual way
const responsesSwitchedOff = () => window.dispatchEvent(new Event(SWITCHED_OFF_EVENT));

const until = (millis) => new Date(millis).toLocaleTimeString([], {hour: "2-digit", minute: "2-digit"});

/**
 * The column with the button "Use for my test" of a table of mock responses.
 */
const myTestColumn = (onClick) => ({
    dataField: 'myTest',
    isDummyField: true,
    text: '',
    headerStyle: {width: '170px'},
    formatter: (cell, row) => (
        <button type="button" className="btn btn-outline-secondary btn-sm my-test-button"
                title="Give this response only to the calls of one caller, for a time. Nothing changes for the others."
                onClick={() => onClick(row)}>Use for my test</button>
    )
});

/**
 * The active temporary responses of an operation or method, and the dialog that sets one up.
 * The page calls open(mockResponse) from the button of a row.
 */
class MyTestPanel extends PureComponent {

    constructor(props) {
        super(props);
        this.state = {
            settings: {scenarioHeader: "X-Mock-Scenario", callerParameter: "mockCaller", defaultMinutes: 60},
            active: [],
            callers: [],
            mockResponse: null,
            caller: "",
            otherMark: "",
            minutes: 60,
            error: ""
        };
        this.open = this.open.bind(this);
        this.close = this.close.bind(this);
        this.load = this.load.bind(this);
        this.onStartClick = this.onStartClick.bind(this);
    }

    componentDidMount() {
        axios.get(process.env.PUBLIC_URL + "/api/rest/core/mock/settings")
            .then(response => this.setState({settings: response.data, minutes: response.data.defaultMinutes || 60}))
            .catch(() => {});
        this.load();
        this.timer = window.setInterval(this.load, 60000);
    }

    componentWillUnmount() {
        window.clearInterval(this.timer);
    }

    componentDidUpdate(previous) {
        if (previous.targetId !== this.props.targetId) {
            this.load();
        }
    }

    load() {
        if (!this.props.targetId) {
            return;
        }
        axios.get(process.env.PUBLIC_URL + "/api/rest/core/mock/temporary", {params: {targetId: this.props.targetId}})
            .then(response => this.setState({active: response.data}))
            .catch(() => {});
    }

    open(mockResponse) {
        this.setState({mockResponse: mockResponse, error: "", otherMark: ""});
        axios.get(process.env.PUBLIC_URL + "/api/rest/core/mock/callers", {params: {targetId: this.props.targetId}})
            .then(response => {
                const callers = response.data;
                this.setState({callers: callers, caller: callers.length > 0 ? callers[0].kind + ":" + callers[0].value : "OTHER"});
            })
            .catch(() => this.setState({callers: [], caller: "OTHER"}));
    }

    close() {
        this.setState({mockResponse: null});
    }

    onStartClick() {
        const other = this.state.caller === "OTHER";
        const separator = this.state.caller.indexOf(":");
        axios.post(process.env.PUBLIC_URL + "/api/rest/core/mock/temporary", {
            kind: this.props.kind,
            projectId: this.props.projectId,
            targetId: this.props.targetId,
            mockResponseId: this.state.mockResponse.id,
            mockResponseName: this.state.mockResponse.name,
            callerKind: other ? "MARK" : this.state.caller.substring(0, separator),
            caller: other ? this.state.otherMark : this.state.caller.substring(separator + 1),
            minutes: Number(this.state.minutes)
        })
            .then(() => {
                this.close();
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

    onStopClick(id) {
        axios.delete(process.env.PUBLIC_URL + "/api/rest/core/mock/temporary/" + id)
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
        const response = this.state.mockResponse;
        const parameter = this.state.settings.callerParameter;
        // A gRPC call has no address with parameters and no headers: both are metadata entries
        const grpc = this.props.kind === "GRPC";
        return (
            <div>
                {this.state.active.length > 0 &&
                    <div className="alert alert-info" id="temporaryResponses">
                        <strong>Responses for one test, active now:</strong>
                        <ul className="mb-0">
                            {this.state.active.map(entry => (
                                <li key={entry.id}>
                                    {entry.username} uses <strong>{entry.mockResponseName}</strong> for
                                    {" "}{entry.callerKind === "HOST" ? "the calls from " : ""}<strong>{entry.caller}</strong> until {until(entry.until)}
                                    {" "}<button type="button" className="btn btn-link btn-sm p-0 align-baseline temporary-stop"
                                                 onClick={() => this.onStopClick(entry.id)}>Stop</button>
                                </li>
                            ))}
                        </ul>
                        <div className="small">Only these callers get these responses. Everybody else is answered as usual.</div>
                    </div>
                }
                {response !== null &&
                    <div>
                        <div className="modal fade show d-block" id="myTestModal" tabIndex="-1" role="dialog">
                            <div className="modal-dialog modal-dialog-centered modal-lg" role="document">
                                <div className="modal-content">
                                    <div className="modal-header">
                                        <h5 className="modal-title">Use "{response.name}" for my test</h5>
                                        <button type="button" className="close" aria-label="Close" onClick={this.close}>
                                            <span aria-hidden="true">&times;</span>
                                        </button>
                                    </div>
                                    <div className="modal-body">
                                        <p>Only the calls of the caller that you choose get this response, until the time is over.
                                            Nothing is switched on or off, and everybody else is answered as usual.</p>
                                        {this.state.error !== "" &&
                                            <div className="alert alert-danger" id="myTestError">{this.state.error}</div>
                                        }
                                        <div className="form-group row">
                                            <label className="col-sm-3 col-form-label">Caller</label>
                                            <div className="col-sm-9">
                                                <select id="myTestCaller" className="form-control" value={this.state.caller}
                                                        onChange={event => this.setState({caller: event.target.value})}>
                                                    {this.state.callers.map(caller => (
                                                        <option key={caller.kind + ":" + caller.value} value={caller.kind + ":" + caller.value}>
                                                            {caller.kind === "MARK" ? caller.value : "Calls without a mark from " + caller.value}
                                                        </option>
                                                    ))}
                                                    <option value="OTHER">Another caller...</option>
                                                </select>
                                                {this.state.caller === "OTHER" &&
                                                    <input type="text" id="myTestOtherMark" className="form-control mt-2" maxLength="100"
                                                           placeholder={"The mark of the caller, what it sends as " + (grpc ? "the metadata entry " : "") + parameter}
                                                           value={this.state.otherMark} onChange={event => this.setState({otherMark: event.target.value})}/>
                                                }
                                                <div className="text-muted small mt-1">The list holds the callers of this {this.props.target} since the start of Castle Mock.
                                                    {grpc
                                                        ? <span> A calling system gets a mark when it sends the metadata entry <code>{parameter}: name</code> with its calls.</span>
                                                        : <span> A calling system gets a mark when its configuration has <code>?{parameter}=name</code> at the end of the mock address.</span>}</div>
                                            </div>
                                        </div>
                                        <div className="form-group row">
                                            <label className="col-sm-3 col-form-label">For</label>
                                            <div className="col-sm-9">
                                                <select id="myTestMinutes" className="form-control" value={this.state.minutes}
                                                        onChange={event => this.setState({minutes: event.target.value})}>
                                                    <option value="15">15 minutes</option>
                                                    <option value="60">1 hour</option>
                                                    <option value="240">4 hours</option>
                                                    <option value="1440">1 day</option>
                                                </select>
                                                <div className="text-muted small mt-1">It ends by itself, and you can stop it earlier on this page.</div>
                                            </div>
                                        </div>
                                        <hr/>
                                        <p className="mb-1">Do you send the request yourself? Then you need none of this, add one {grpc ? "metadata entry to the call" : "header to the request"}:</p>
                                        <code id="myTestHeaderLine" style={{userSelect: "all"}}>{this.state.settings.scenarioHeader}: {response.name}</code>
                                        <p className="small mt-2 mb-0"><a href={GUIDE} target="_blank" rel="noopener noreferrer">How it works</a></p>
                                    </div>
                                    <div className="modal-footer">
                                        <button type="button" className="btn btn-secondary" onClick={this.close}>Cancel</button>
                                        <button type="button" className="btn btn-primary" id="myTestStartButton" onClick={this.onStartClick}
                                                disabled={this.state.caller === "OTHER" && this.state.otherMark.trim() === ""}>Use for my test</button>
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

/**
 * A short note after responses were switched off the usual way. It is no dialog: it stops
 * nothing and goes away by itself. The user can turn it off for good.
 */
class SwitchedOffNote extends PureComponent {

    constructor(props) {
        super(props);
        this.state = {shown: false};
        this.show = this.show.bind(this);
    }

    componentDidMount() {
        window.addEventListener(SWITCHED_OFF_EVENT, this.show);
    }

    componentWillUnmount() {
        window.removeEventListener(SWITCHED_OFF_EVENT, this.show);
        window.clearTimeout(this.timer);
    }

    show() {
        if (stored(NOTE_OFF)) {
            return;
        }
        this.setState({shown: true});
        window.clearTimeout(this.timer);
        this.timer = window.setTimeout(() => this.setState({shown: false}), 12000);
    }

    render() {
        if (!this.state.shown) {
            return null;
        }
        return (
            <div id="switchedOffNote" className="alert alert-info shadow"
                 style={{position: "fixed", right: "20px", bottom: "45px", maxWidth: "420px", zIndex: 1040}}>
                Next time you can use a response only for your own test, without changing it for the others:
                the button <strong>Use for my test</strong>. <a href={GUIDE} target="_blank" rel="noopener noreferrer">How it works</a>
                <div className="mt-1">
                    <button type="button" className="btn btn-link btn-sm p-0" id="switchedOffNoteOff"
                            onClick={() => { store(NOTE_OFF); this.setState({shown: false}); }}>Do not show this again</button>
                </div>
            </div>
        );
    }
}

/**
 * One line, once for each user after the upgrade.
 */
class NewMyTestLine extends PureComponent {

    constructor(props) {
        super(props);
        this.state = {shown: !stored(NEW_SEEN)};
    }

    render() {
        if (!this.state.shown) {
            return null;
        }
        return (
            <div id="newMyTestLine" className="alert alert-info alert-dismissible mb-0" style={{borderRadius: 0}}>
                New: a response only for your test. The button <strong>Use for my test</strong> on a mock response gives it to your calls only,
                without switching anything off for the others. <a href={GUIDE} target="_blank" rel="noopener noreferrer">How it works</a>
                <button type="button" className="close" aria-label="Close" id="newMyTestLineClose"
                        onClick={() => { store(NEW_SEEN); this.setState({shown: false}); }}>
                    <span aria-hidden="true">&times;</span>
                </button>
            </div>
        );
    }
}

export {MyTestPanel, SwitchedOffNote, NewMyTestLine, myTestColumn, responsesSwitchedOff};
