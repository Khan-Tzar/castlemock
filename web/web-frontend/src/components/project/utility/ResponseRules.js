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
import validateErrorResponse from "../../../utility/HttpResponseValidator";
import AuthenticationContext from "../../../context/AuthenticationContext";
import {isOnlyReader} from "../../../utility/AuthorizeUtility";

const MAX_FIELDS = 300;

function quoted(text) {
    return "'" + text.replace(/'/g, "") + "'";
}

/** The fields of an XML body: every element with a text and every attribute, with an XPath that ignores the prefixes */
export function xmlFields(text) {
    if (!text || !text.trim().startsWith("<")) {
        return [];
    }
    const document = new DOMParser().parseFromString(text, "application/xml");
    if (document.getElementsByTagName("parsererror").length > 0) {
        return [];
    }
    const fields = [];
    const walk = (element, path, label) => {
        if (fields.length >= MAX_FIELDS) {
            return;
        }
        const name = element.localName;
        const parent = element.parentNode;
        let step = "*[local-name()=" + quoted(name) + "]";
        let shown = name;
        if (parent && parent.children) {
            const same = Array.from(parent.children).filter(child => child.localName === name);
            if (same.length > 1) {
                const position = same.indexOf(element) + 1;
                step += "[" + position + "]";
                shown += "[" + position + "]";
            }
        }
        const elementPath = path + "/" + step;
        const elementLabel = label ? label + "/" + shown : shown;
        Array.from(element.attributes).forEach(attribute => {
            if (attribute.name !== "xmlns" && !attribute.name.startsWith("xmlns:") && attribute.value.trim() !== "") {
                fields.push({source: "XPATH", path: elementPath + "/@*[local-name()=" + quoted(attribute.localName) + "]",
                    label: elementLabel + "/@" + attribute.localName, value: attribute.value.trim()});
            }
        });
        const children = Array.from(element.children);
        if (children.length === 0) {
            const value = element.textContent.trim();
            if (value !== "") {
                fields.push({source: "XPATH", path: elementPath, label: elementLabel, value: value});
            }
            return;
        }
        children.forEach(child => walk(child, elementPath, elementLabel));
    };
    walk(document.documentElement, "", "");
    return fields;
}

/** The fields of a JSON body: every value that is not an object or a list */
export function jsonFields(text) {
    if (!text) {
        return [];
    }
    const trimmed = text.trim();
    if (!trimmed.startsWith("{") && !trimmed.startsWith("[")) {
        return [];
    }
    let body;
    try {
        body = JSON.parse(trimmed);
    } catch (error) {
        return [];
    }
    const fields = [];
    const walk = (value, path, label) => {
        if (fields.length >= MAX_FIELDS) {
            return;
        }
        if (Array.isArray(value)) {
            value.forEach((item, index) => walk(item, path + "[" + index + "]", label + "[" + index + "]"));
        } else if (value !== null && typeof value === "object") {
            Object.keys(value).forEach(key => walk(value[key], path + "[" + quoted(key) + "]", label ? label + "." + key : key));
        } else if (value !== null && value !== undefined && String(value) !== "") {
            fields.push({source: "JSON_PATH", path: path, label: label || "$", value: String(value)});
        }
    };
    walk(body, "$", "");
    return fields;
}

export function requestFields(request) {
    if (!request) {
        return [];
    }
    const fields = [];
    (request.httpParameters || []).forEach(parameter => {
        if (parameter.value !== null && parameter.value !== undefined && String(parameter.value).trim() !== "") {
            fields.push({source: "QUERY_PARAMETER", path: parameter.name, label: "?" + parameter.name, value: String(parameter.value).trim()});
        }
    });
    return fields.concat(xmlFields(request.body), jsonFields(request.body));
}

/**
 * The responses by test data of an operation or method: the list, and a new one made from a
 * received request by choosing a field of it and a mock response.
 */
class ResponseRules extends PureComponent {

    constructor(props) {
        super(props);
        this.state = {making: false, events: [], eventId: "", fields: [], field: null, mockResponseId: "", error: null, done: null};
        this.onNew = this.onNew.bind(this);
        this.onEvent = this.onEvent.bind(this);
        this.onSave = this.onSave.bind(this);
        this.onRemove = this.onRemove.bind(this);
    }

    responseName(id) {
        const response = (this.props.mockResponses || []).find(candidate => candidate.id === id);
        if (!response) {
            return "(deleted)";
        }
        return response.name + (response.status === "DISABLED" ? " (switched off)" : "");
    }

    onNew() {
        this.setState({making: true, events: [], eventId: "", fields: [], field: null, mockResponseId: "", error: null, done: null});
        const params = new URLSearchParams({limit: 20});
        params.set(this.props.targetParameter, this.props.targetId);
        axios
            .get(process.env.PUBLIC_URL + "/api/rest/" + this.props.kind + "/project/" + this.props.projectId + "/event?" + params.toString())
            .then(response => this.setState({events: response.data.events || []}))
            .catch(error => validateErrorResponse(error));
    }

    onEvent(eventId) {
        const event = this.state.events.find(candidate => candidate.id === eventId);
        this.setState({eventId: eventId, fields: event ? requestFields(event.request) : [], field: null});
    }

    onSave() {
        const field = this.state.fields[this.state.field];
        this.setState({error: null, done: null});
        axios
            .post(this.props.url + "/rule", {source: field.source, path: field.path, label: field.label, value: field.value,
                mockResponseId: this.state.mockResponseId})
            .then(() => {
                this.setState({making: false, done: "A request with " + field.label + " = " + field.value + " gets " + this.responseName(this.state.mockResponseId) + " from now on"});
                this.props.onChanged();
            })
            .catch(error => {
                const data = error.response && error.response.data;
                if (error.response && error.response.status === 400 && data && data.message) {
                    this.setState({error: data.message});
                    return;
                }
                validateErrorResponse(error);
            });
    }

    onRemove(rule) {
        this.setState({error: null, done: null});
        axios
            .delete(this.props.url + "/rule/" + rule.id)
            .then(() => {
                this.setState({done: "The rule " + rule.label + " = " + rule.value + " is removed"});
                this.props.onChanged();
            })
            .catch(error => {
                const data = error.response && error.response.data;
                if (error.response && error.response.status === 400 && data && data.message) {
                    this.setState({error: data.message});
                    this.props.onChanged();
                    return;
                }
                validateErrorResponse(error);
            });
    }

    renderNew() {
        const ready = this.state.field !== null && this.state.mockResponseId !== "";
        return (
            <div className="rule-new" id="ruleNew">
                {this.state.events.length === 0
                    ? <p id="ruleNoRequests">No request of this {this.props.target} was received yet, or the received requests are not kept any more. Send one, then make the rule from it.</p>
                    : <div className="form-group">
                        <label htmlFor="ruleEvent">A received request</label>
                        <select className="form-control" id="ruleEvent" value={this.state.eventId} onChange={event => this.onEvent(event.target.value)}>
                            <option value="">Choose a request</option>
                            {this.state.events.map(event => (
                                <option key={event.id} value={event.id}>{new Date(event.startDate).toLocaleString()}{event.caller ? " · " + event.caller : ""}
                                    {event.response && event.response.mockResponseName ? " · answered with " + event.response.mockResponseName : ""}</option>
                            ))}
                        </select>
                    </div>}
                {this.state.eventId !== "" && this.state.fields.length === 0 &&
                    <p id="ruleNoFields">{this.props.kind === "grpc"
                        ? "This request has no field with a value: its body is empty."
                        : "This request has no field with a value: its body is not XML or JSON, and it has no query parameters."}</p>}
                {this.state.fields.length > 0 &&
                    <div>
                        <p className="mb-1">Click the field that tells the test data apart:</p>
                        <div className="rule-fields">
                            <table className="table table-sm table-hover" id="ruleFields">
                                <thead><tr><th/><th>Field</th><th>Value</th></tr></thead>
                                <tbody>
                                {this.state.fields.map((field, index) => (
                                    <tr key={index} className={this.state.field === index ? "table-active" : ""} onClick={() => this.setState({field: index})} style={{cursor: "pointer"}}>
                                        <td><input type="radio" name="ruleField" checked={this.state.field === index} onChange={() => this.setState({field: index})}
                                                   aria-label={"Field " + field.label}/></td>
                                        <td title={field.path}><code>{field.label}</code></td>
                                        <td>{field.value}</td>
                                    </tr>
                                ))}
                                </tbody>
                            </table>
                        </div>
                        <div className="form-group">
                            <label htmlFor="ruleResponse">The mock response for this value</label>
                            <select className="form-control" id="ruleResponse" value={this.state.mockResponseId} onChange={event => this.setState({mockResponseId: event.target.value})}>
                                <option value="">Choose a mock response</option>
                                {(this.props.mockResponses || []).map(response => (
                                    <option key={response.id} value={response.id}>{this.responseName(response.id)}</option>
                                ))}
                            </select>
                        </div>
                        {this.state.field !== null && this.state.mockResponseId !== "" &&
                            <p id="rulePreview">Every request with <code>{this.state.fields[this.state.field].label}</code> = <strong>{this.state.fields[this.state.field].value}</strong> will
                                get <strong>{this.responseName(this.state.mockResponseId)}</strong>. Every other request is answered as before.</p>}
                    </div>}
                <button className="btn btn-success menu-button" id="ruleSave" disabled={!ready} onClick={this.onSave}>Save the rule</button>
                <button className="btn btn-secondary menu-button" id="ruleCancel" onClick={() => this.setState({making: false, error: null})}>Cancel</button>
            </div>
        );
    }

    render() {
        const rules = this.props.rules || [];
        return (
            <div className="panel panel-primary table-panel" id="responseRules">
                <div className="panel-heading table-panel-heading">
                    <h3 className="panel-title">Responses by test data</h3>
                </div>
                <div className="table-result">
                    <p>A request whose field has the value of a rule gets the mock response of the rule, also when that response is switched off.
                        Every other request is answered as before. A rule is made from a received request: choose the request, click the field and choose the response.</p>
                    {this.state.error && <div className="alert alert-danger" id="ruleError">{this.state.error}</div>}
                    {this.state.done && <div className="alert alert-success" id="ruleDone">{this.state.done}</div>}
                    {rules.length > 0 &&
                        <table className="table table-striped table-sm" id="ruleTable">
                            <thead><tr><th>Field</th><th>Value</th><th>Response</th><th>Made by</th><th>When</th><th/></tr></thead>
                            <tbody>
                            {rules.map(rule => (
                                <tr key={rule.id} id={"rule-" + rule.id}>
                                    <td title={rule.path}><code>{rule.label}</code></td>
                                    <td>{rule.value}</td>
                                    <td>{this.responseName(rule.mockResponseId)}</td>
                                    <td>{rule.createdBy}</td>
                                    <td>{rule.created ? new Date(rule.created).toLocaleString() : ""}</td>
                                    <td>
                                        <AuthenticationContext.Consumer>
                                            {context => !isOnlyReader(context.authentication.role) &&
                                                <button className="btn btn-sm btn-outline-danger rule-remove" onClick={() => this.onRemove(rule)}>Remove</button>}
                                        </AuthenticationContext.Consumer>
                                    </td>
                                </tr>
                            ))}
                            </tbody>
                        </table>}
                    {this.state.making ? this.renderNew() :
                        <AuthenticationContext.Consumer>
                            {context => !isOnlyReader(context.authentication.role) &&
                                <div className="panel-buttons">
                                    <button className="btn btn-primary menu-button" id="ruleNewButton" onClick={this.onNew}>New rule from a received request</button>
                                </div>}
                        </AuthenticationContext.Consumer>}
                </div>
            </div>
        );
    }
}

export default ResponseRules;
