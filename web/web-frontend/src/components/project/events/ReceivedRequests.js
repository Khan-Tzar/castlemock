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
import {Link} from "react-router-dom";
import axios from "axios";
import {helpAddress} from "../../help/HelpMarkdown";
import validateErrorResponse from "../../../utility/HttpResponseValidator";
import {grpcStatusCodes, grpcStatusCodeFormatter} from "../grpc/utility/GrpcFormatter";
import {mqWhatHappened} from "../mq/utility/MqFormatter";

/**
 * The requests that the mocks of one project received: a search by operation or method, time,
 * status, caller and content, and how many events the project keeps. The type is rest, soap or
 * grpc; a gRPC project has methods, its status is a gRPC status code and its bodies are JSON.
 */
class ReceivedRequests extends PureComponent {

    constructor(props) {
        super(props);
        this.state = {
            type: this.props.match.params.type,
            projectId: this.props.match.params.projectId,
            filter: {target: "", from: "", to: "", status: "", text: "", path: "", value: "", caller: ""},
            targets: [],
            count: null,
            events: [],
            error: "",
            retention: {own: false, max: "", days: ""},
            retentionSaved: false,
            retentionError: ""
        };
        this.search = this.search.bind(this);
        this.onSaveRetentionClick = this.onSaveRetentionClick.bind(this);
        this.search(true);
        this.getRetention();
    }

    targetParameter() {
        return this.state.type === "soap" ? "operationId" : this.state.type === "mq" ? "channelId" : "methodId";
    }

    targetId(event) {
        return this.state.type === "soap" ? event.operationId : this.state.type === "mq" ? event.channelId : event.methodId;
    }

    setFilter(name, value) {
        this.setState({filter: {...this.state.filter, [name]: value}});
    }

    search(first) {
        const filter = this.state.filter;
        const params = {limit: 200};
        if (filter.target) { params[this.targetParameter()] = filter.target; }
        if (filter.from) { params.from = new Date(filter.from).getTime(); }
        if (filter.to) { params.to = new Date(filter.to).getTime(); }
        if (filter.status) { params.status = filter.status; }
        if (filter.text) { params.text = filter.text; }
        if (filter.caller) { params.caller = filter.caller; }
        if (filter.path) {
            // A JSON path starts with $, everything else is read as an XPath. A gRPC request is kept as JSON
            params[this.state.type === "grpc" || filter.path.trim().startsWith("$") ? "jsonPath" : "xpath"] = filter.path;
            if (filter.value) { params.value = filter.value; }
        }
        axios
            // The query is built here: a path has brackets, and they have to be encoded for the server
            .get(process.env.PUBLIC_URL + "/api/rest/" + this.state.type + "/project/" + this.state.projectId + "/event?" + new URLSearchParams(params).toString())
            .then(response => {
                const update = {count: response.data.count, events: response.data.events, error: ""};
                if (first === true) {
                    // The list of operations or methods comes from what was received
                    const targets = {};
                    response.data.events.forEach(event => { targets[this.targetId(event)] = event.resourceName; });
                    update.targets = Object.keys(targets).map(id => ({id: id, name: targets[id]}))
                        .sort((a, b) => a.name.localeCompare(b.name));
                }
                this.setState(update);
            })
            .catch(error => {
                if (error.response && error.response.status === 400 && error.response.data && error.response.data.message) {
                    this.setState({error: error.response.data.message});
                    return;
                }
                validateErrorResponse(error);
            });
    }

    getRetention() {
        axios
            .get(process.env.PUBLIC_URL + "/api/rest/core/event/retention/" + this.state.type + "/" + this.state.projectId)
            .then(response => {
                this.setState({retention: {own: response.data.own, max: response.data.max || "", days: response.data.days || ""}});
            })
            .catch(() => {});
    }

    onSaveRetentionClick() {
        axios
            .put(process.env.PUBLIC_URL + "/api/rest/core/event/retention/" + this.state.type + "/" + this.state.projectId, {
                max: this.state.retention.max === "" ? null : Number(this.state.retention.max),
                days: this.state.retention.days === "" ? null : Number(this.state.retention.days)
            })
            .then(response => {
                this.setState({
                    retention: {own: response.data.own, max: response.data.max || "", days: response.data.days || ""},
                    retentionSaved: true,
                    retentionError: ""
                });
            })
            .catch(error => {
                if (error.response && error.response.status === 400 && error.response.data && error.response.data.message) {
                    this.setState({retentionSaved: false, retentionError: error.response.data.message});
                    return;
                }
                validateErrorResponse(error);
            });
    }

    render() {
        const filter = this.state.filter;
        const soap = this.state.type === "soap";
        const grpc = this.state.type === "grpc";
        // A message queue project has channels; its events are the messages that were read and the ones that were sent
        const mq = this.state.type === "mq";
        const targetWord = soap ? "Operation" : mq ? "Channel" : "Method";
        return (
            <div>
                <section>
                    <div className="navigation">
                        <nav aria-label="breadcrumb">
                            <ol className="breadcrumb breadcrumb-custom">
                                <li className="breadcrumb-item"><Link to={"/web"}>Home</Link></li>
                                <li className="breadcrumb-item"><Link to={"/web/" + this.state.type + "/project/" + this.state.projectId}>Project</Link></li>
                                <li className="breadcrumb-item">Received requests</li>
                            </ol>
                        </nav>
                    </div>
                    <div className="content-top">
                        <div className="title">
                            <h1>{mq ? "Messages" : "Received requests"}</h1>
                        </div>
                    </div>
                    <div className="content-summary" id="receivedFilter">
                        <p>{mq ? "The messages that the channels of this project read, with their answers, and the messages that were sent without a request." : "The requests that the mocks of this project received."} A test can ask the same through the REST API, see <a href={helpAddress("received-requests")} target="_blank" rel="noopener noreferrer">the Help</a>.</p>
                        {this.state.error !== "" &&
                            <div className="alert alert-danger" id="receivedError">{this.state.error}</div>
                        }
                        <div className="form-row">
                            <div className="form-group col-md-3">
                                <label htmlFor="receivedTarget">{targetWord}</label>
                                <select id="receivedTarget" className="form-control" value={filter.target} onChange={event => this.setFilter("target", event.target.value)}>
                                    <option value="">All</option>
                                    {this.state.targets.map(target => <option key={target.id} value={target.id}>{target.name}</option>)}
                                </select>
                            </div>
                            <div className="form-group col-md-3">
                                <label htmlFor="receivedFrom">From</label>
                                <input type="datetime-local" id="receivedFrom" className="form-control" value={filter.from} onChange={event => this.setFilter("from", event.target.value)}/>
                            </div>
                            <div className="form-group col-md-3">
                                <label htmlFor="receivedTo">To</label>
                                <input type="datetime-local" id="receivedTo" className="form-control" value={filter.to} onChange={event => this.setFilter("to", event.target.value)}/>
                            </div>
                            {!mq && <div className={"form-group " + (grpc ? "col-md-2" : "col-md-1")}>
                                <label htmlFor="receivedStatus">Status</label>
                                {grpc
                                    ? <select id="receivedStatus" className="form-control" value={filter.status} onChange={event => this.setFilter("status", event.target.value)}>
                                        <option value="">All</option>
                                        {grpcStatusCodes.map(status => <option key={status.code} value={status.code}>{grpcStatusCodeFormatter(status.code)}</option>)}
                                    </select>
                                    : <input type="number" id="receivedStatus" className="form-control" placeholder="200" value={filter.status} onChange={event => this.setFilter("status", event.target.value)}/>}
                            </div>}
                            {!mq && <div className={"form-group " + (grpc ? "col-md-1" : "col-md-2")}>
                                <label htmlFor="receivedCaller">Caller</label>
                                <input type="text" id="receivedCaller" className="form-control" value={filter.caller} onChange={event => this.setFilter("caller", event.target.value)}/>
                            </div>}
                        </div>
                        <div className="form-row">
                            <div className="form-group col-md-4">
                                <label htmlFor="receivedText">Text in the body</label>
                                <input type="text" id="receivedText" className="form-control" value={filter.text} onChange={event => this.setFilter("text", event.target.value)}/>
                            </div>
                            <div className="form-group col-md-5">
                                <label htmlFor="receivedPath">{grpc ? "JSON path" : "XPath or JSON path"}</label>
                                <input type="text" id="receivedPath" className="form-control" placeholder={soap ? "//ksvnumber" : grpc ? "$.order.id" : "$.company.id"} value={filter.path} onChange={event => this.setFilter("path", event.target.value)}/>
                            </div>
                            <div className="form-group col-md-3">
                                <label htmlFor="receivedValue">Its value</label>
                                <input type="text" id="receivedValue" className="form-control" value={filter.value} onChange={event => this.setFilter("value", event.target.value)}/>
                            </div>
                        </div>
                        <button className="btn btn-primary" id="receivedSearchButton" onClick={() => this.search(false)}>Search</button>
                        {this.state.count !== null &&
                            <span className="ml-3" id="receivedCount">{this.state.count} {mq ? "messages" : "requests"}{this.state.count > this.state.events.length ? ", the latest " + this.state.events.length + " are shown" : ""}</span>
                        }
                    </div>
                    <table className="table table-striped table-hover" id="receivedTable">
                        <thead>
                        <tr><th>Time</th><th>{targetWord}</th><th>{mq ? "What happened" : "Status"}</th>{!mq && <th>Caller</th>}<th>{mq ? "Mock response" : "Given response"}</th><th/></tr>
                        </thead>
                        <tbody>
                        {this.state.events.map(event => (
                            <tr key={event.id}>
                                <td>{new Date(event.startDate).toLocaleString()}</td>
                                <td>{event.resourceName}</td>
                                <td>{mq ? mqWhatHappened(event) : event.response ? (grpc ? grpcStatusCodeFormatter(event.response.statusCode) : event.response.httpStatusCode) : ""}</td>
                                {!mq && <td>{event.caller}</td>}
                                <td>{event.response ? event.response.mockResponseName : ""}</td>
                                <td><Link to={"/web/" + this.state.type + "/event/" + event.id}>Open</Link></td>
                            </tr>
                        ))}
                        </tbody>
                    </table>
                    <div className="content-top">
                        <div className="title">
                            <h2>Events kept by this project</h2>
                        </div>
                    </div>
                    <div className="content-summary" id="receivedRetention">
                        <p>{this.state.retention.own
                            ? "This project keeps its events apart from the others."
                            : "This project shares the store of the latest events with the other projects. A project whose tests check the received requests can keep its own: a number of events and a number of days."}
                            {" "}Leave both fields empty to use the shared store.</p>
                        {this.state.retentionError !== "" &&
                            <div className="alert alert-danger" id="retentionError">{this.state.retentionError}</div>
                        }
                        {this.state.retentionSaved &&
                            <div className="alert alert-success" id="retentionSaved">Saved. It counts from the next request on.</div>
                        }
                        <div className="form-inline">
                            <label className="mr-2" htmlFor="retentionMax">Events</label>
                            <input type="number" id="retentionMax" className="form-control mr-3" min="1" max="10000" value={this.state.retention.max}
                                   onChange={event => this.setState({retention: {...this.state.retention, max: event.target.value}, retentionSaved: false})}/>
                            <label className="mr-2" htmlFor="retentionDays">Days</label>
                            <input type="number" id="retentionDays" className="form-control mr-3" min="1" max="365" value={this.state.retention.days}
                                   onChange={event => this.setState({retention: {...this.state.retention, days: event.target.value}, retentionSaved: false})}/>
                            <button className="btn btn-success" id="retentionSaveButton" onClick={this.onSaveRetentionClick}>Save</button>
                        </div>
                    </div>
                </section>
            </div>
        );
    }
}

export default ReceivedRequests;
