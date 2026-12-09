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
import React, {PureComponent} from 'react';
import {Link} from "react-router-dom";
import axios from "axios";
import { withRouter } from "react-router";
import Tabs from 'react-bootstrap/Tabs'
import Tab from 'react-bootstrap/Tab'
import validateErrorResponse from "../../../../utility/HttpResponseValidator";
import DeleteMockResponseModal from "./modal/DeleteMockResponseModal";
import ValidateExpressionModal from "../../utility/modal/ValidateExpressionModal"
import {AdvancedTemplateLine, TryTemplateModal, templateRefused} from "../../utility/AdvancedTemplate";
import HeaderComponent from "../../utility/HeaderComponent";
import JsonPathComponent from "../../utility/JsonPathComponent";
import HeaderQueryComponent from "../../utility/HeaderQueryComponent";
import {mockResponseStatusFormatter} from "../utility/MqFormatter";
import {faTrash, faEdit, faCheckCircle, faPaperPlane} from "@fortawesome/free-solid-svg-icons";
import {FontAwesomeIcon} from "@fortawesome/react-fontawesome";

class MqMockResponse extends PureComponent {

    constructor(props) {
        super(props);
        this.getMockResponse = this.getMockResponse.bind(this);
        this.onUpdateMockResponseClick = this.onUpdateMockResponseClick.bind(this);
        this.updateMockResponse = this.updateMockResponse.bind(this);
        this.onSendNowClick = this.onSendNowClick.bind(this);
        this.getChannel = this.getChannel.bind(this);
        this.onDiscardChangesClick = this.onDiscardChangesClick.bind(this);
        this.setName = this.setName.bind(this);
        this.setPublishInterval = this.setPublishInterval.bind(this);
        this.setMessageKey = this.setMessageKey.bind(this);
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
            channelId: this.props.match.params.channelId,
            mockResponseId: this.props.match.params.mockResponseId,
            mockResponse: {
                httpHeaders: [],
                jsonPathExpressions: [],
                metadataQueries: []
            },
            updateMockResponse: {
                httpHeaders: [],
                jsonPathExpressions: [],
                metadataQueries: []
            },
            channel: {}
        };

        this.getMockResponse();
        this.getChannel();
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

    setPublishInterval(source) {
        this.setState({
            updateMockResponse: {
                ...this.state.updateMockResponse,
                publishInterval: source.target.value === "" ? 0 : Math.max(0, Number(source.target.value))
            }
        });
    }

    setMessageKey(source) {
        this.setState({
            updateMockResponse: {
                ...this.state.updateMockResponse,
                messageKey: source.target.value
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

    /** True when the body can be read as JSON, so that it can be set out in lines */
    bodyIsJson() {
        try {
            const parsed = JSON.parse(this.state.updateMockResponse.body || "");
            return parsed !== null && typeof parsed === "object";
        } catch (error) {
            return false;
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
            // The body is not JSON: it stays as it is
        }
    }

    onDiscardChangesClick(){
        this.props.history.push("/web/mq/project/" + this.state.projectId + "/channel/" + this.state.channelId);
    }

    getMockResponse() {
        axios
            .get(process.env.PUBLIC_URL + "/api/rest/mq/project/" + this.state.projectId + "/channel/" + this.state.channelId + "/mockresponse/" + this.state.mockResponseId)
            .then(response => {
                // What the server leaves out is filled in, so that the form and the update have every field
                const mockResponse = {
                    ...response.data,
                    body: response.data.body || "",
                    publishInterval: response.data.publishInterval || 0,
                    messageKey: response.data.messageKey || "",
                    httpHeaders: response.data.httpHeaders || [],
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

    /** The channel tells where the message goes; the project tells the kind of the broker */
    getChannel() {
        axios
            .get(process.env.PUBLIC_URL + "/api/rest/mq/project/" + this.state.projectId + "/channel/" + this.state.channelId)
            .then(response => {
                this.setState({
                    channel: response.data
                });
                return axios.get(process.env.PUBLIC_URL + "/api/rest/mq/project/" + this.state.projectId);
            })
            .then(response => {
                this.setState({
                    brokerType: response.data.brokerType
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
        // The response is being switched off: ask when it is the last enabled one of a mocked channel
        const channelUrl = process.env.PUBLIC_URL + "/api/rest/mq/project/" + this.state.projectId + "/channel/" + this.state.channelId;
        axios
            .get(channelUrl)
            .then(response => {
                const channel = response.data;
                const otherEnabled = (channel.mockResponses || []).some(mockResponse =>
                    mockResponse.status === "ENABLED" && mockResponse.id !== this.state.mockResponseId);
                if(channel.status !== "MOCKED" || otherEnabled ||
                    window.confirm("This is the last enabled mock response of the channel. Without it the messages are read and not answered. Disable it?")){
                    this.updateMockResponse();
                }
            })
            .catch(error => {
                validateErrorResponse(error)
            });
    }

    updateMockResponse() {
        axios
            .put(process.env.PUBLIC_URL + "/api/rest/mq/project/" + this.state.projectId + "/channel/" + this.state.channelId + "/mockresponse/" + this.state.mockResponseId, this.state.updateMockResponse)
            .then(__ => {
                this.props.history.push("/web/mq/project/" + this.state.projectId + "/channel/" + this.state.channelId);
            })
            .catch(error => {
                // An advanced template that cannot be read is not saved: the page stays and says why
                const refused = templateRefused(error);
                if (refused) {
                    this.setState({templateError: refused});
                    return;
                }
                validateErrorResponse(error)
            });
    }

    /** Sends the saved mock response now, to the destination the channel sends to */
    onSendNowClick() {
        this.setState({sent: null, sendError: null});
        axios
            .post(process.env.PUBLIC_URL + "/api/rest/mq/project/" + this.state.projectId + "/channel/" + this.state.channelId
                + "/mockresponse/" + this.state.mockResponseId + "/publish")
            .then(response => {
                this.setState({sent: response.data});
            })
            .catch(error => {
                if (error.response && error.response.status === 400 && error.response.data && error.response.data.message) {
                    this.setState({sendError: error.response.data.message});
                } else {
                    validateErrorResponse(error);
                }
            });
    }

    render() {
        const kafka = this.state.brokerType === "KAFKA";
        const headerWord = kafka ? "Headers" : "Properties";
        const sendsTo = this.state.channel.replyDestination;
        const changed = JSON.stringify(this.state.updateMockResponse) !== JSON.stringify(this.state.mockResponse);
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
                                <li className="breadcrumb-item"><Link to={"/web/mq/project/" + this.state.projectId}>Project</Link></li>
                                <li className="breadcrumb-item"><Link to={"/web/mq/project/" + this.state.projectId + "/channel/" + this.state.channelId}>Channel</Link></li>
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
                            <button className="btn btn-primary demo-button-disabled menu-button" id="sendNow" onClick={this.onSendNowClick}
                                    disabled={!sendsTo || changed}
                                    title={!sendsTo ? "The channel has no destination to send to" : changed ? "Update the response first: what is saved is sent" : "Send this message to " + sendsTo}><FontAwesomeIcon icon={faPaperPlane} className="button-icon"/><span>Send now</span></button>
                            <button className="btn btn-success demo-button-disabled menu-button" data-toggle="modal" data-target="#validateExpressionModal"><FontAwesomeIcon icon={faCheckCircle} className="button-icon"/><span>Validate expression</span></button>
                            <button className="btn btn-danger demo-button-disabled menu-button" data-toggle="modal" data-target="#deleteMockResponseModal"><FontAwesomeIcon icon={faTrash} className="button-icon"/><span>Delete mock response</span></button>
                        </div>
                    </div>
                    {this.state.sent &&
                        <div className="alert alert-success" role="alert" id="sendNowDone">The message was sent to <code>{this.state.sent.response.destination}</code>. <Link to={"/web/mq/event/" + this.state.sent.id}>Show it</Link></div>}
                    {this.state.sendError &&
                        <div className="alert alert-danger" role="alert" id="sendNowError">{this.state.sendError}</div>}
                    <div className="content-summary">
                        <dl className="row">
                            <dt className="col-sm-3 content-title">Name</dt>
                            <dd className="col-sm-9"><input id="mockResponseName" value={this.state.updateMockResponse.name || ""} onChange={this.setName}/></dd>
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
                            <dt className="col-sm-3 content-title">Send every</dt>
                            <dd className="col-sm-9">
                                <input type="number" min="0" id="publishInterval" style={{width: "8em"}} value={this.state.updateMockResponse.publishInterval || 0} onChange={this.setPublishInterval}/> seconds
                                <small className="form-text text-muted" id="publishIntervalHint">0: the message is sent only as an answer, or by hand.
                                    {sendsTo ? <span> With a number it is also sent by itself to <code>{sendsTo}</code>, while it is enabled and the channel is mocked.</span>
                                        : " The channel has no destination to send to, so nothing is sent by itself."}</small>
                            </dd>
                        </dl>
                        {kafka &&
                            <dl className="row">
                                <dt className="col-sm-3 content-title">Key</dt>
                                <dd className="col-sm-9">
                                    <input className="form-control" type="text" id="messageKey" placeholder="Optional: the key of the record. Empty: an answer takes the key of its request"
                                           value={this.state.updateMockResponse.messageKey || ""} onChange={this.setMessageKey}/>
                                </dd>
                            </dl>}
                        <dl className="row">
                            <dt className="col-sm-3 content-title">Use Expression</dt>
                            <dd className="col-sm-9"><input type="checkbox" id="usingExpressions" checked={!!this.state.updateMockResponse.usingExpressions} onChange={this.setUsingExpression}/></dd>
                        </dl>
                        <AdvancedTemplateLine kind="mq" checked={this.state.updateMockResponse.usingAdvancedTemplate} onChange={this.setUsingAdvancedTemplate} error={this.state.templateError}/>
                    </div>
                    <div>
                        <Tabs defaultActiveKey="body">
                            <Tab eventKey="body" title="Body">
                                <div className="response-section">
                                    <p className="text-muted" id="bodyHint">The text of the message, as it is sent: XML, JSON or any other text.</p>
                                    <textarea className="form-control" id="body" rows="20" spellCheck={false} value={this.state.updateMockResponse.body || ""} onChange={this.setBody}/>
                                    {this.bodyIsJson() &&
                                        <button className="btn btn-outline-secondary btn-sm mt-2" type="button" id="formatBody" onClick={this.onFormatBodyClick}>Format the JSON</button>}
                                </div>
                            </Tab>
                            <Tab eventKey="headers" title={headerWord + (headerCount > 0 ? " (" + headerCount + ")" : "")}>
                                <div className="response-section">
                                    <p className="text-muted">{kafka ? "The headers that are sent with the record." : "The properties that are sent with the message. A name is a word without spaces or dashes; JMSType sets the type of the message."}</p>
                                    <HeaderComponent noun={kafka ? "header" : "property"} nouns={kafka ? "headers" : "properties"} onHeaderAdded={this.onHeaderAdded} onHeaderRemoved={this.onHeaderRemoved} httpHeaders={this.state.updateMockResponse.httpHeaders}/>
                                </div>
                            </Tab>
                            <Tab eventKey="jsonPath" title={"Expressions" + (jsonPathCount > 0 ? " (" + jsonPathCount + ")" : "")}>
                                <div className="response-section">
                                    <p className="text-muted">Used by the response strategies <em>XPath</em> and <em>JSON path</em> of the channel: a message that one of these expressions matches gets this response.
                                        With the strategy XPath they are read as XPath, for example <code>{"//order[id='42']"}</code>; with JSON path as JSON paths, for example <code>{"$.order[?(@.id == '42')]"}</code>.</p>
                                    <JsonPathComponent onJsonPathAdded={this.onJsonPathAdded} onJsonPathRemoved={this.onJsonPathRemoved} jsonPathExpressions={this.state.updateMockResponse.jsonPathExpressions}/>
                                </div>
                            </Tab>
                            <Tab eventKey="metadataQuery" title={headerWord.slice(0, -1).replace("ie", "y") + " queries" + (metadataQueryCount > 0 ? " (" + metadataQueryCount + ")" : "")}>
                                <div className="response-section">
                                    <p className="text-muted">Used by the response strategy <em>Header</em> of the channel: a message with a {kafka ? "header" : "property"} that one of these queries describes gets this response.</p>
                                    <HeaderQueryComponent name={kafka ? "Header" : "Property"} onHeaderQueryAdded={this.onMetadataQueryAdded} onHeaderQueryRemoved={this.onMetadataQueryRemoved} headerQueries={this.state.updateMockResponse.metadataQueries}/>
                                </div>
                            </Tab>
                        </Tabs>
                    </div>
                    <div className="panel-buttons">
                        <button className="btn btn-primary demo-button-disabled menu-button" data-toggle="modal" data-target="#updateProjectModal" onClick={this.onUpdateMockResponseClick}><FontAwesomeIcon icon={faEdit} className="button-icon"/><span>Update response</span></button>
                        <button className="btn btn-danger demo-button-disabled menu-button" data-toggle="modal" data-target="#updateProjectModal" onClick={this.onDiscardChangesClick}><FontAwesomeIcon icon={faTrash} className="button-icon"/><span>Discard changes</span></button>
                    </div>
                    <HistoryPanel scope="object" kind="mq" level="mockresponse" objectId={this.props.match.params.mockResponseId} onRestored={() => window.location.reload()}/>
                </section>

                <DeleteMockResponseModal projectId={this.state.projectId} channelId={this.state.channelId} mockResponseId={this.state.mockResponseId}/>
                <ValidateExpressionModal />
                <TryTemplateModal kind="mq" template={this.state.updateMockResponse.body} usingExpressions={this.state.updateMockResponse.usingExpressions}/>
            </div>
        )
    }

}

export default withRouter(MqMockResponse);