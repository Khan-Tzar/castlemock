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

import HistoryPanel from "../../utility/HistoryPanel";
import DefinitionProblems from "../../utility/DefinitionProblems";
import React, {PureComponent} from 'react';
import {Link} from "react-router-dom";
import {ScenarioLine} from "../../utility/ScenarioHeader";
import {responsesSwitchedOff} from "../../utility/MyTestResponse";
import axios from "axios";
import { withRouter } from "react-router";
import Tabs from 'react-bootstrap/Tabs'
import Tab from 'react-bootstrap/Tab'
import validateErrorResponse from "../../../../utility/HttpResponseValidator";
import DeleteMockResponseModal from "./modal/DeleteMockResponseModal";
import ValidateExpressionModal from "../../utility/modal/ValidateExpressionModal"
import {AdvancedTemplateLine, TryTemplateModal, templateRefused} from "../../utility/AdvancedTemplate";
import HeaderComponent from "../../utility/HeaderComponent";
import CallbackComponent, {callbackRefused} from "../../utility/CallbackComponent";
import JsonPathComponent from "../../utility/JsonPathComponent";
import HeaderQueryComponent from "../../utility/HeaderQueryComponent";
import {mockResponseStatusFormatter, grpcStatusCodes, grpcStatusCodeFormatter} from "../utility/GrpcFormatter";
import {faTrash, faEdit, faCheckCircle} from "@fortawesome/free-solid-svg-icons";
import {FontAwesomeIcon} from "@fortawesome/react-fontawesome";

class GrpcMockResponse extends PureComponent {

    constructor(props) {
        super(props);
        this.getMockResponse = this.getMockResponse.bind(this);
        this.onUpdateMockResponseClick = this.onUpdateMockResponseClick.bind(this);
        this.updateMockResponse = this.updateMockResponse.bind(this);
        this.onDefinitionChecked = this.onDefinitionChecked.bind(this);
        this.onDiscardChangesClick = this.onDiscardChangesClick.bind(this);
        this.setName = this.setName.bind(this);
        this.setStatusCode = this.setStatusCode.bind(this);
        this.setStatusMessage = this.setStatusMessage.bind(this);
        this.onFormatBodyClick = this.onFormatBodyClick.bind(this);
        this.setStatus = this.setStatus.bind(this);
        this.setUsingExpression = this.setUsingExpression.bind(this);
        this.setUsingAdvancedTemplate = this.setUsingAdvancedTemplate.bind(this);
        this.setBody = this.setBody.bind(this);
        this.onHeaderAdded = this.onHeaderAdded.bind(this);
        this.onHeaderRemoved = this.onHeaderRemoved.bind(this);
        this.onJsonPathAdded = this.onJsonPathAdded.bind(this);
        this.onJsonPathRemoved = this.onJsonPathRemoved.bind(this);
        this.onMetadataQueryAdded = this.onMetadataQueryAdded.bind(this);
        this.onMetadataQueryRemoved = this.onMetadataQueryRemoved.bind(this);

        this.state = {
            projectId: this.props.match.params.projectId,
            protoServiceId: this.props.match.params.protoServiceId,
            methodId: this.props.match.params.methodId,
            mockResponseId: this.props.match.params.mockResponseId,
            mockResponse: {
                httpHeaders: [],
                callbacks: [],
                jsonPathExpressions: [],
                metadataQueries: []
            },
            updateMockResponse: {
                httpHeaders: [],
                callbacks: [],
                jsonPathExpressions: [],
                metadataQueries: []
            },
            method: {}
        };

        this.getMockResponse();
        this.getMethod();
    }

    onHeaderAdded(header){
        let httpHeaders = this.state.updateMockResponse.httpHeaders.slice();
        httpHeaders.push(header)
        this.setState({
            updateMockResponse: {
                ...this.state.updateMockResponse,
                httpHeaders: httpHeaders
            }
        })
    }

    onHeaderRemoved(header){
        let httpHeaders = this.state.updateMockResponse.httpHeaders.slice();
        let index = httpHeaders.indexOf(header);
        httpHeaders.splice(index, 1);
        this.setState({
            updateMockResponse: {
                ...this.state.updateMockResponse,
                httpHeaders: httpHeaders
            }
        })
    }

    onJsonPathAdded(jsonPath){
        let jsonPathExpressions = this.state.updateMockResponse.jsonPathExpressions.slice();
        jsonPathExpressions.push(jsonPath)
        this.setState({
            updateMockResponse: {
                ...this.state.updateMockResponse,
                jsonPathExpressions: jsonPathExpressions
            }
        })
    }

    onJsonPathRemoved(jsonPath){
        let jsonPathExpressions = this.state.updateMockResponse.jsonPathExpressions.slice();
        let index = jsonPathExpressions.indexOf(jsonPath);
        jsonPathExpressions.splice(index, 1);
        this.setState({
            updateMockResponse: {
                ...this.state.updateMockResponse,
                jsonPathExpressions: jsonPathExpressions
            }
        })
    }

    onMetadataQueryAdded(metadataQuery){
        let metadataQueries = this.state.updateMockResponse.metadataQueries.slice();
        metadataQueries.push(metadataQuery)
        this.setState({
            updateMockResponse: {
                ...this.state.updateMockResponse,
                metadataQueries: metadataQueries
            }
        })
    }

    onMetadataQueryRemoved(metadataQuery){
        let metadataQueries = this.state.updateMockResponse.metadataQueries.slice();
        let index = metadataQueries.indexOf(metadataQuery);
        metadataQueries.splice(index, 1);
        this.setState({
            updateMockResponse: {
                ...this.state.updateMockResponse,
                metadataQueries: metadataQueries
            }
        })
    }

    setName(source) {
        this.setState({
            updateMockResponse: {
                ...this.state.updateMockResponse,
                name: source.target.value
            }
        });
    }

    setStatusCode(source) {
        this.setState({
            updateMockResponse: {
                ...this.state.updateMockResponse,
                statusCode: Number(source.target.value)
            }
        });
    }

    setStatusMessage(source) {
        this.setState({
            updateMockResponse: {
                ...this.state.updateMockResponse,
                statusMessage: source.target.value
            }
        });
    }

    setStatus(source) {
        this.setState({
            updateMockResponse: {
                ...this.state.updateMockResponse,
                status: source.target.value
            }
        });
    }

    setUsingExpression(source) {
        this.setState({
            updateMockResponse: {
                ...this.state.updateMockResponse,
                usingExpressions: source.target.checked
            }
        });
    }

    setUsingAdvancedTemplate(source) {
        this.setState({
            templateError: null,
            updateMockResponse: {
                ...this.state.updateMockResponse,
                usingAdvancedTemplate: source.target.checked
            }
        });
    }

    setBody(source) {
        this.setState({
            updateMockResponse: {
                ...this.state.updateMockResponse,
                body: source.target.value
            }
        });
    }

    /** Why the body is not JSON, or null when it is (or when it cannot be told here) */
    bodyProblem() {
        const response = this.state.updateMockResponse;
        const body = response.body || "";
        // A body with expressions or a template becomes JSON only when it is filled for a request
        if(response.usingExpressions || response.usingAdvancedTemplate || body.trim() === ""){
            return null;
        }
        try {
            JSON.parse(body);
            return null;
        } catch (error) {
            return error.message;
        }
    }

    onFormatBodyClick() {
        try {
            const formatted = JSON.stringify(JSON.parse(this.state.updateMockResponse.body || ""), null, 2);
            this.setState({
                updateMockResponse: {
                    ...this.state.updateMockResponse,
                    body: formatted
                }
            });
        } catch (error) {
            // The body is not JSON: the line under the body says why
        }
    }

    onDiscardChangesClick(){
        this.props.history.push("/web/grpc/project/" + this.state.projectId + "/service/" + this.state.protoServiceId +
            "/method/" + this.state.methodId);
    }

    getMockResponse() {
        axios
            .get(process.env.PUBLIC_URL + "/api/rest/grpc/project/" + this.state.projectId + "/service/" + this.state.protoServiceId + "/method/" + this.state.methodId + "/mockresponse/" + this.state.mockResponseId)
            .then(response => {
                // What the server leaves out is filled in, so that the form and the update have every field
                const mockResponse = {
                    ...response.data,
                    body: response.data.body || "",
                    statusCode: response.data.statusCode || 0,
                    statusMessage: response.data.statusMessage || "",
                    httpHeaders: response.data.httpHeaders || [],
                    callbacks: response.data.callbacks || [],
                    jsonPathExpressions: response.data.jsonPathExpressions || [],
                    metadataQueries: response.data.metadataQueries || []
                };
                this.setState({
                    mockResponse: mockResponse,
                    updateMockResponse: mockResponse,
                });
            })
            .catch(error => {
                validateErrorResponse(error)
            });
    }

    /** The method tells the type of the answer and whether the answer is a stream */
    getMethod() {
        axios
            .get(process.env.PUBLIC_URL + "/api/rest/grpc/project/" + this.state.projectId + "/service/" + this.state.protoServiceId + "/method/" + this.state.methodId)
            .then(response => {
                this.setState({
                    method: response.data
                });
            })
            .catch(error => {
                validateErrorResponse(error)
            });
    }

    onUpdateMockResponseClick() {
        if(this.state.updateMockResponse.status !== "DISABLED" || this.state.mockResponse.status !== "ENABLED"){
            this.updateMockResponse();
            return;
        }
        // The response is being switched off: ask when it is the last enabled one of a mocked method
        const methodUrl = process.env.PUBLIC_URL + "/api/rest/grpc/project/" + this.state.projectId + "/service/" + this.state.protoServiceId + "/method/" + this.state.methodId;
        axios
            .get(methodUrl)
            .then(response => {
                const method = response.data;
                const otherEnabled = (method.mockResponses || []).some(mockResponse =>
                    mockResponse.status === "ENABLED" && mockResponse.id !== this.state.mockResponseId);
                if(method.status !== "MOCKED" || otherEnabled ||
                    window.confirm("This is the last enabled mock response of the method. Without it every call of the method is answered with the status UNIMPLEMENTED. Disable it?")){
                    this.updateMockResponse();
                }
            })
            .catch(error => {
                validateErrorResponse(error)
            });
    }

    updateMockResponse() {
        if(this.state.updateMockResponse.status === "DISABLED" && this.state.mockResponse.status === "ENABLED"){
            // Counted next to the response for one test, and the note tells about the other way
            axios.post(process.env.PUBLIC_URL + "/api/rest/core/mock/usage/switched-off").catch(() => {});
            responsesSwitchedOff();
        }
        axios
            .put(process.env.PUBLIC_URL + "/api/rest/grpc/project/" + this.state.projectId + "/service/" + this.state.protoServiceId + "/method/" + this.state.methodId + "/mockresponse/" + this.state.mockResponseId, this.state.updateMockResponse)
            .then(__ => {
                // The saved response is checked against the .proto files: with a problem the page stays and shows it
                this.setState({saved: (this.state.saved || 0) + 1, leaveAfterCheck: true, templateError: null, callbackError: null});
            })
            .catch(error => {
                // An advanced template that cannot be read is not saved: the page stays and says why
                const refused = templateRefused(error);
                if (refused) {
                    this.setState({templateError: refused});
                    return;
                }
                // Neither is a response with a callback that cannot be called
                const callback = callbackRefused(error);
                if (callback) {
                    this.setState({callbackError: callback});
                    return;
                }
                validateErrorResponse(error)
            });
    }

    definitionUrl() {
        return process.env.PUBLIC_URL + "/api/rest/grpc/project/" + this.state.projectId + "/service/" + this.state.protoServiceId
            + "/method/" + this.state.methodId + "/mockresponse/" + this.state.mockResponseId + "/definition";
    }

    onDefinitionChecked(check) {
        if (!this.state.leaveAfterCheck) {
            return;
        }
        this.setState({leaveAfterCheck: false});
        if (!check || !check.checked || check.problems.length === 0) {
            this.props.history.push("/web/grpc/project/" + this.state.projectId + "/service/" + this.state.protoServiceId + "/method/" + this.state.methodId);
        }
    }

    render() {
        const failed = Number(this.state.updateMockResponse.statusCode || 0) !== 0;
        const bodyProblem = this.bodyProblem();
        const headerCount = (this.state.updateMockResponse.httpHeaders || []).length;
        const jsonPathCount = (this.state.updateMockResponse.jsonPathExpressions || []).length;
        const metadataQueryCount = (this.state.updateMockResponse.metadataQueries || []).length;
        return (
            <div>
                <section>
                    <div className="navigation">
                        <nav aria-label="breadcrumb">
                            <ol className="breadcrumb breadcrumb-custom">
                                <li className="breadcrumb-item"><Link to={"/web"}>Home</Link></li>
                                <li className="breadcrumb-item"><Link to={"/web/grpc/project/" + this.state.projectId}>Project</Link></li>
                                <li className="breadcrumb-item"><Link to={"/web/grpc/project/" + this.state.projectId + "/service/" + this.state.protoServiceId}>Service</Link></li>
                                <li className="breadcrumb-item"><Link to={"/web/grpc/project/" + this.state.projectId + "/service/" + this.state.protoServiceId + "/method/" + this.state.methodId}>Method</Link></li>
                                <li className="breadcrumb-item">{this.state.mockResponse.name}</li>
                            </ol>
                        </nav>
                    </div>
                    <div className="content-top">
                        <div className="title">
                            <h1>Mock response: {this.state.mockResponse.name}</h1>
                        </div>
                        <div className="menu" align="right">
                            {this.state.updateMockResponse.usingAdvancedTemplate && <button className="btn btn-success menu-button" id="tryTemplateOpen" data-toggle="modal" data-target="#tryTemplateModal"><FontAwesomeIcon icon={faCheckCircle} className="button-icon"/><span>Try the template</span></button>}
                            <button className="btn btn-success demo-button-disabled menu-button" data-toggle="modal" data-target="#validateExpressionModal"><FontAwesomeIcon icon={faCheckCircle} className="button-icon"/><span>Validate expression</span></button>
                            <button className="btn btn-danger demo-button-disabled menu-button" data-toggle="modal" data-target="#deleteMockResponseModal"><FontAwesomeIcon icon={faTrash} className="button-icon"/><span>Delete mock response</span></button>
                        </div>
                    </div>
                    <div className="content-summary">
                        <dl className="row">
                            <dt className="col-sm-3 content-title">Name</dt>
                            <dd className="col-sm-9"><input id="mockResponseName" value={this.state.updateMockResponse.name || ""} onChange={this.setName}/></dd>
                        </dl>
                        <ScenarioLine kind="grpc" name={this.state.mockResponse.name} target="method"/>
                        <dl className="row">
                            <dt className="col-sm-3 content-title">Status code</dt>
                            <dd className="col-sm-4">
                                <select id="statusCode" className="form-control" value={this.state.updateMockResponse.statusCode || 0} onChange={this.setStatusCode}>
                                    {grpcStatusCodes.map(status => <option key={status.code} value={status.code}>{grpcStatusCodeFormatter(status.code)}</option>)}
                                </select>
                                {failed &&
                                    <small className="form-text text-muted" id="statusCodeHint">Only the status and its message are sent. The body is not sent with a status other than OK.</small>}
                            </dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-3 content-title">Status message</dt>
                            <dd className="col-sm-9">
                                <input className="form-control" type="text" id="statusMessage" placeholder="Optional: a text that is sent with the status"
                                       value={this.state.updateMockResponse.statusMessage || ""} onChange={this.setStatusMessage}/>
                            </dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-3 content-title">Status</dt>
                            <dd className="col-sm-2">
                                <select id="inputState" className="form-control" value={this.state.updateMockResponse.status} onChange={this.setStatus}>
                                    <option value={"ENABLED"}>{mockResponseStatusFormatter("ENABLED")}</option>
                                    <option value={"DISABLED"}>{mockResponseStatusFormatter("DISABLED")}</option>
                                </select>
                            </dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-3 content-title">Use Expression</dt>
                            <dd className="col-sm-9"><input type="checkbox" id="usingExpressions" checked={!!this.state.updateMockResponse.usingExpressions} onChange={this.setUsingExpression}/></dd>
                        </dl>
                        <AdvancedTemplateLine kind="grpc" checked={this.state.updateMockResponse.usingAdvancedTemplate} onChange={this.setUsingAdvancedTemplate} error={this.state.templateError}/>
                    </div>
                    {this.state.callbackError &&
                        <div className="alert alert-danger" role="alert" id="callbackError">{this.state.callbackError}</div>}
                    <DefinitionProblems url={this.definitionUrl()} version={this.state.saved || 0} name="type of the answer in the .proto files" onChecked={this.onDefinitionChecked}/>
                    <div>
                        <Tabs defaultActiveKey="body">
                            <Tab eventKey="body" title="Body">
                                <div className="response-section">
                                    <p className="text-muted" id="bodyHint">
                                        The answer as JSON{this.state.method.outputType ? <span>, a message of the type <code>{this.state.method.outputType}</code></span> : ""}.
                                        {this.state.method.serverStreaming === true && " The method answers with a stream: a JSON list sends one message for each of its elements."}
                                        {failed && " It is not sent now: the status code is not OK."}
                                    </p>
                                    <textarea className="form-control" id="body" rows="20" spellCheck={false} value={this.state.updateMockResponse.body || ""} onChange={this.setBody}/>
                                    {bodyProblem !== null &&
                                        <small className="form-text text-danger" id="bodyProblem">The body is not JSON: {bodyProblem}</small>}
                                    <button className="btn btn-outline-secondary btn-sm mt-2" type="button" id="formatBody" disabled={bodyProblem !== null} onClick={this.onFormatBodyClick}>Format the JSON</button>
                                </div>
                            </Tab>
                            <Tab eventKey="headers" title={"Metadata" + (headerCount > 0 ? " (" + headerCount + ")" : "")}>
                                <div className="response-section">
                                    <p className="text-muted">The metadata entries that are sent with the answer.</p>
                                    <HeaderComponent noun="metadata entry" nouns="metadata entries" onHeaderAdded={this.onHeaderAdded} onHeaderRemoved={this.onHeaderRemoved} httpHeaders={this.state.updateMockResponse.httpHeaders}/>
                                </div>
                            </Tab>
                            <Tab eventKey="jsonPath" title={"JSON path" + (jsonPathCount > 0 ? " (" + jsonPathCount + ")" : "")}>
                                <div className="response-section">
                                    <p className="text-muted">Used by the response strategy <em>JSON path</em> of the method: a request that one of these paths matches gets this response.
                                        The request is read as JSON, for example <code>{"$.order[?(@.id == '42')]"}</code>.</p>
                                    <JsonPathComponent onJsonPathAdded={this.onJsonPathAdded} onJsonPathRemoved={this.onJsonPathRemoved} jsonPathExpressions={this.state.updateMockResponse.jsonPathExpressions}/>
                                </div>
                            </Tab>
                            <Tab eventKey="metadataQuery" title={"Metadata queries" + (metadataQueryCount > 0 ? " (" + metadataQueryCount + ")" : "")}>
                                <div className="response-section">
                                    <p className="text-muted">Used by the response strategy <em>Metadata</em> of the method: a call with a metadata entry that one of these queries describes gets this response.</p>
                                    <HeaderQueryComponent name="Metadata" onHeaderQueryAdded={this.onMetadataQueryAdded} onHeaderQueryRemoved={this.onMetadataQueryRemoved} headerQueries={this.state.updateMockResponse.metadataQueries}/>
                                </div>
                            </Tab>
                            <Tab eventKey="callbacks" title={"Callbacks" + ((this.state.updateMockResponse.callbacks || []).length > 0 ? " (" + this.state.updateMockResponse.callbacks.length + ")" : "")}>
                                <div className="response-section">
                                    <CallbackComponent callbacks={this.state.updateMockResponse.callbacks}
                                                       onChange={callbacks => this.setState({callbackError: null, updateMockResponse: {...this.state.updateMockResponse, callbacks: callbacks}})}/>
                                </div>
                            </Tab>
                        </Tabs>
                    </div>
                    <div className="panel-buttons">
                        <button className="btn btn-primary demo-button-disabled menu-button" data-toggle="modal" data-target="#updateProjectModal" onClick={this.onUpdateMockResponseClick}><FontAwesomeIcon icon={faEdit} className="button-icon"/><span>Update response</span></button>
                        <button className="btn btn-danger demo-button-disabled menu-button" data-toggle="modal" data-target="#updateProjectModal" onClick={this.onDiscardChangesClick}><FontAwesomeIcon icon={faTrash} className="button-icon"/><span>Discard changes</span></button>
                    </div>
                    <HistoryPanel scope="object" kind="grpc" level="mockresponse" objectId={this.props.match.params.mockResponseId} onRestored={() => window.location.reload()}/>
                </section>

                <DeleteMockResponseModal projectId={this.state.projectId} protoServiceId={this.state.protoServiceId} methodId={this.state.methodId} mockResponseId={this.state.mockResponseId}/>
                <ValidateExpressionModal />
                <TryTemplateModal kind="grpc" template={this.state.updateMockResponse.body} usingExpressions={this.state.updateMockResponse.usingExpressions}/>
            </div>
        )
    }

}

export default withRouter(GrpcMockResponse);