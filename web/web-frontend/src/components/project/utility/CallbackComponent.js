/*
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

const METHODS = ["POST", "PUT", "PATCH", "DELETE", "GET"];
const MAX_CALLBACKS = 10;

/** The reason of a save that was refused because of a callback, or null */
export function callbackRefused(error) {
    const response = error && error.response;
    if (response && response.status === 400 && response.data && typeof response.data.message === "string"
        && (response.data.message.indexOf("Callback ") === 0 || response.data.message.indexOf("callbacks") >= 0)) {
        return response.data.message;
    }
    return null;
}

/** Lines of the form "Name: value" as the headers of a callback; a line without a colon is not a header yet */
function headersOf(text) {
    const headers = [];
    (text || "").split("\n").forEach(line => {
        const at = line.indexOf(":");
        if (at > 0 && line.substring(0, at).trim() !== "") {
            headers.push({name: line.substring(0, at).trim(), value: line.substring(at + 1).trim()});
        }
    });
    return headers;
}

function textOf(headers) {
    return (headers || []).map(header => header.name + ": " + header.value).join("\n");
}

/**
 * The callbacks of a mock response: the calls that the mock makes by itself after its answer.
 * The page keeps the list; this component shows it and gives the changed list back.
 */
class CallbackComponent extends PureComponent {

    constructor(props) {
        super(props);
        this.state = {hosts: null};
        axios
            .get(process.env.PUBLIC_URL + "/api/rest/core/mock/settings")
            .then(response => this.setState({hosts: response.data.callbackHosts || []}))
            .catch(() => {});
    }

    change(index, field, value) {
        const callbacks = (this.props.callbacks || []).slice();
        const changed = {...callbacks[index], [field]: value};
        if (field === "headersText") {
            changed.headers = headersOf(value);
        }
        callbacks[index] = changed;
        this.props.onChange(callbacks);
    }

    add() {
        const callbacks = (this.props.callbacks || []).slice();
        callbacks.push({method: "POST", url: "", headers: [], body: "", delay: 1000});
        this.props.onChange(callbacks);
    }

    remove(index) {
        const callbacks = (this.props.callbacks || []).slice();
        callbacks.splice(index, 1);
        this.props.onChange(callbacks);
    }

    render() {
        const callbacks = this.props.callbacks || [];
        const hosts = this.state.hosts;
        return (
            <div id="callbacks">
                <p className="text-muted small">
                    After its answer the mock calls these URLs by itself, in the background: the second step of a
                    service that answers "accepted" at once and sends the result later. The URL, the headers and the
                    body are filled in like the body of the response: with the expressions when <em>Use Expression</em> is
                    on, and as a template when <em>Advanced template</em> is on. The result of each callback is shown in
                    the event of the request.
                </p>
                {hosts !== null && hosts.length === 0 &&
                    <div className="alert alert-warning" role="alert" id="callbackHosts">No host is allowed for callbacks, so none is sent. The administrator of the server names the hosts that callbacks may call in the setting <code>CASTLEMOCK_CALLBACK_HOSTS</code>.</div>}
                {hosts !== null && hosts.length > 0 &&
                    <p className="small" id="callbackHosts">Callbacks may call: <code>{hosts.join(", ")}</code></p>}
                {callbacks.map((callback, index) =>
                    <div className="card mb-3" key={index} id={"callback" + index}>
                        <div className="card-body">
                            <div className="form-row">
                                <div className="form-group col-md-2">
                                    <label htmlFor={"callbackMethod" + index}>Method</label>
                                    <select className="form-control" id={"callbackMethod" + index} value={callback.method || "POST"}
                                            onChange={event => this.change(index, "method", event.target.value)}>
                                        {METHODS.map(method => <option key={method} value={method}>{method}</option>)}
                                    </select>
                                </div>
                                <div className="form-group col-md-7">
                                    <label htmlFor={"callbackUrl" + index}>URL</label>
                                    <input className="form-control" id={"callbackUrl" + index} type="text" placeholder="http://partner:8080/result"
                                           value={callback.url || ""} onChange={event => this.change(index, "url", event.target.value)}/>
                                </div>
                                <div className="form-group col-md-3">
                                    <label htmlFor={"callbackDelay" + index}>Delay after the answer (ms)</label>
                                    <input className="form-control" id={"callbackDelay" + index} type="number" min="0" max="3600000"
                                           value={callback.delay === null || callback.delay === undefined ? "" : callback.delay}
                                           onChange={event => this.change(index, "delay", event.target.value === "" ? null : Number(event.target.value))}/>
                                </div>
                            </div>
                            <div className="form-group">
                                <label htmlFor={"callbackHeaders" + index}>Headers, one per line: <code>Name: value</code></label>
                                <textarea className="form-control" id={"callbackHeaders" + index} rows="3" placeholder="Content-Type: application/json"
                                          value={callback.headersText !== undefined ? callback.headersText : textOf(callback.headers)}
                                          onChange={event => this.change(index, "headersText", event.target.value)}/>
                            </div>
                            <div className="form-group">
                                <label htmlFor={"callbackBody" + index}>Body{callback.method === "GET" ? " (not sent with GET)" : ""}</label>
                                <textarea className="form-control" id={"callbackBody" + index} rows="5"
                                          value={callback.body || ""} onChange={event => this.change(index, "body", event.target.value)}/>
                            </div>
                            <button type="button" className="btn btn-outline-danger btn-sm" id={"callbackRemove" + index} onClick={() => this.remove(index)}>Remove this callback</button>
                        </div>
                    </div>
                )}
                {callbacks.length < MAX_CALLBACKS &&
                    <button type="button" className="btn btn-outline-primary btn-sm" id="callbackAdd" onClick={() => this.add()}>Add a callback</button>}
            </div>
        );
    }
}

export default CallbackComponent;
