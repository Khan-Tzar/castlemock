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
import React, {PureComponent} from "react";
import axios from "axios";
import validateErrorResponse from "../../../../../utility/HttpResponseValidator";
import preventEnterEvent from "../../../../../utility/KeyboardUtility";
import {channelResponseStrategy, channelStatusFormatter} from "../../utility/MqFormatter";
import {DestinationFields} from "../../project/modal/ChannelModals";
import {faCheckCircle} from "@fortawesome/free-solid-svg-icons";
import {FontAwesomeIcon} from "@fortawesome/react-fontawesome";

class UpdateChannelModal extends PureComponent {

    constructor(props) {
        super(props);
        this.onUpdateChannelClick = this.onUpdateChannelClick.bind(this);
        this.getChannel = this.getChannel.bind(this);
        this.state = {
            updateChannel: {},
            mockResponses: [],
            message: null
        };

        this.getChannel(props.projectId, props.channelId)
    }

    getChannel(projectId, channelId) {
        axios
            .get(process.env.PUBLIC_URL + "/api/rest/mq/project/" + projectId + "/channel/" + channelId)
            .then(response => {
                this.setState({
                    updateChannel: {
                        name: response.data.name,
                        requestDestination: response.data.requestDestination || "",
                        replyDestination: response.data.replyDestination || "",
                        topic: !!response.data.topic,
                        status: response.data.status,
                        responseStrategy: response.data.responseStrategy,
                        simulateNetworkDelay: response.data.simulateNetworkDelay,
                        networkDelay: response.data.networkDelay,
                        defaultMockResponseId: response.data.defaultMockResponseId || ""
                    },
                    mockResponses: response.data.mockResponses
                });
            })
            .catch(error => {
                validateErrorResponse(error)
            });
    }

    change(values) {
        this.setState(state => ({updateChannel: {...state.updateChannel, ...values}}));
    }

    onUpdateChannelClick(){
        // An empty field means "none": it is sent as null, and the delay as a number
        const update = this.state.updateChannel;
        const delay = update.networkDelay === "" || update.networkDelay === null || update.networkDelay === undefined
            ? null : Number(update.networkDelay);
        axios
            .put(process.env.PUBLIC_URL + "/api/rest/mq/project/" + this.props.projectId + "/channel/" + this.props.channelId, {
                ...update,
                defaultMockResponseId: update.defaultMockResponseId || null,
                networkDelay: delay
            })
            .then(response => {
                this.setState({message: null});
                document.getElementById("updateChannelClose").click();
                this.props.getChannel();
            })
            .catch(error => {
                if (error.response && error.response.status === 400 && error.response.data && error.response.data.message) {
                    this.setState({message: error.response.data.message});
                } else {
                    validateErrorResponse(error);
                }
            });
    }

    render() {
        const update = this.state.updateChannel;
        const noDestination = !(update.requestDestination || "").trim() && !(update.replyDestination || "").trim();
        return (
            <div className="modal fade" id="updateChannelModal" tabIndex="-1" role="dialog"
                 aria-labelledby="updateChannelModalLabel" aria-hidden="true">
                <div className="modal-dialog modal-dialog-centered modal-lg" role="document">
                    <div className="modal-content">
                        <div className="modal-header">
                            <h5 className="modal-title" id="updateChannelModalLabel">Update channel</h5>
                            <button type="button" className="close" id="updateChannelClose" data-dismiss="modal" aria-label="Close">
                                <span aria-hidden="true">&times;</span>
                            </button>
                        </div>
                        <div className="modal-body">
                            <div className="form-group row">
                                <label htmlFor="updateChannelName" className="col-sm-3 col-form-label">Name</label>
                                <div className="col-sm-9">
                                    <input className="form-control" type="text" id="updateChannelName" value={update.name || ""}
                                           onChange={event => this.change({name: event.target.value})} onKeyDown={preventEnterEvent}/>
                                </div>
                            </div>
                            <DestinationFields prefix="updateChannel" brokerType={this.props.brokerType}
                                               requestDestination={update.requestDestination} replyDestination={update.replyDestination}
                                               topic={update.topic} onChange={values => this.change(values)}/>
                            <div className="form-group row">
                                <label htmlFor="updateChannelStatus" className="col-sm-3 col-form-label">Status</label>
                                <div className="col-sm-9">
                                    <select id="updateChannelStatus" className="form-control" value={update.status}
                                            onChange={event => this.change({status: event.target.value})}>
                                        <option value={"MOCKED"}>{channelStatusFormatter("MOCKED")}</option>
                                        <option value={"DISABLED"}>{channelStatusFormatter("DISABLED")}</option>
                                        <option value={"ECHO"}>{channelStatusFormatter("ECHO")}</option>
                                    </select>
                                    <small className="form-text text-muted">Mocked: a message is answered with a mock response, and the mock responses with a
                                        schedule are sent. Echo: a message is answered with itself. Disabled: nothing is read and nothing is sent.</small>
                                </div>
                            </div>
                            <div className="form-group row">
                                <label htmlFor="updateChannelResponseStrategy" className="col-sm-3 col-form-label">Response strategy</label>
                                <div className="col-sm-9">
                                    <select id="updateChannelResponseStrategy" className="form-control"
                                            value={update.responseStrategy}
                                            onChange={event => this.change({responseStrategy: event.target.value})}>
                                        <option value={"RANDOM"}>{channelResponseStrategy("RANDOM")}</option>
                                        <option value={"SEQUENCE"}>{channelResponseStrategy("SEQUENCE")}</option>
                                        <option value={"XPATH"}>{channelResponseStrategy("XPATH")}</option>
                                        <option value={"JSON_PATH"}>{channelResponseStrategy("JSON_PATH")}</option>
                                        <option value={"HEADER_MATCH"}>{channelResponseStrategy("HEADER_MATCH")}</option>
                                    </select>
                                    <small className="form-text text-muted">XPath and JSON path: the first enabled response with an expression that matches the message is given.
                                        The expressions are on the page of each mock response.
                                        Header: the same, by the {this.props.brokerType === "KAFKA" ? "headers" : "properties"} of the message. When no response matches, the default response is given.</small>
                                </div>
                            </div>
                            <div className="form-group row">
                                <label htmlFor="updateChannelSimulateNetworkDelay" className="col-sm-3 col-form-label">Delay the answers</label>
                                <div className="col-sm-9">
                                    <input type="checkbox" id="updateChannelSimulateNetworkDelay" checked={!!update.simulateNetworkDelay}
                                           onChange={event => this.change({simulateNetworkDelay: event.target.checked})}/>
                                </div>
                            </div>
                            <div className="form-group row">
                                <label htmlFor="updateChannelNetworkDelay" className="col-sm-3 col-form-label">Delay (ms)</label>
                                <div className="col-sm-9">
                                    <input className="form-control" type="number" min="0" id="updateChannelNetworkDelay" value={update.networkDelay === null || update.networkDelay === undefined ? "" : update.networkDelay}
                                           onChange={event => this.change({networkDelay: event.target.value})} onKeyDown={preventEnterEvent}/>
                                </div>
                            </div>
                            <div className="form-group row">
                                <label htmlFor="updateChannelDefaultResponse" className="col-sm-3 col-form-label">Default response</label>
                                <div className="col-sm-9">
                                    <select id="updateChannelDefaultResponse" className="form-control"
                                            value={update.defaultMockResponseId || ""}
                                            onChange={event => this.change({defaultMockResponseId: event.target.value})}>
                                        <option value="">No default response</option>
                                        {this.state.mockResponses.map(mockResponse =>
                                            <option key={mockResponse.id} value={mockResponse.id}>{mockResponse.name}</option>
                                        )}
                                    </select>
                                    <small className="form-text text-muted">Given by the strategies XPath, JSON path and Header when no response matches the message.</small>
                                </div>
                            </div>
                            {this.state.message && <div className="alert alert-danger" id="updateChannelMessage">{this.state.message}</div>}
                        </div>
                        <div className="modal-footer">
                            <button className="btn btn-success" id="updateChannelSave" disabled={!(update.name || "").trim() || noDestination}
                                    onClick={this.onUpdateChannelClick}><FontAwesomeIcon icon={faCheckCircle} className="button-icon"/>Update</button>
                        </div>
                    </div>
                </div>
            </div>
        );
    }
}

export default UpdateChannelModal;
