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
import {methodStatusFormatter, methodResponseStrategy} from "../../utility/GrpcFormatter"
import preventEnterEvent from "../../../../../utility/KeyboardUtility";
import {faCheckCircle} from "@fortawesome/free-solid-svg-icons";
import {FontAwesomeIcon} from "@fortawesome/react-fontawesome";
import ForwardHostHint from "../../../utility/ForwardHostHint";

class UpdateMethodModal extends PureComponent {

    constructor(props) {
        super(props);
        this.onUpdateMethodClick = this.onUpdateMethodClick.bind(this);
        this.onStatusChange = this.onStatusChange.bind(this);
        this.onResponseStrategyChange = this.onResponseStrategyChange.bind(this);
        this.onForwardedEndpointChange = this.onForwardedEndpointChange.bind(this);
        this.onSimulateNetworkDelayChange = this.onSimulateNetworkDelayChange.bind(this);
        this.onAutomaticForward = this.onAutomaticForward.bind(this);
        this.onNetworkDelayChange = this.onNetworkDelayChange.bind(this);
        this.onMockOnFailureChange = this.onMockOnFailureChange.bind(this);
        this.onDefaultMockResponseIdChange = this.onDefaultMockResponseIdChange.bind(this);

        this.getMethod = this.getMethod.bind(this);
        this.state = {
            updateMethod: {},
            mockResponses: []
        };

        this.getMethod(props.projectId, props.protoServiceId, props.methodId)
    }

    getMethod(projectId, protoServiceId, methodId) {
        axios
            .get(process.env.PUBLIC_URL + "/api/rest/grpc/project/" + projectId + "/service/" + protoServiceId + "/method/" + methodId)
            .then(response => {
                this.setState({
                    updateMethod: {
                        status: response.data.status,
                        responseStrategy: response.data.responseStrategy,
                        forwardedEndpoint: response.data.forwardedEndpoint || "",
                        simulateNetworkDelay: response.data.simulateNetworkDelay,
                        networkDelay: response.data.networkDelay,
                        mockOnFailure: response.data.mockOnFailure,
                        defaultMockResponseId: response.data.defaultMockResponseId || "",
                        automaticForward: response.data.automaticForward
                    },
                    mockResponses: response.data.mockResponses
                });
            })
            .catch(error => {
                validateErrorResponse(error)
            });
    }

    onStatusChange(status){
        this.setState({ updateMethod: {
            ...this.state.updateMethod,
                status: status
            }
        });
    }

    onResponseStrategyChange(responseStrategy){
        this.setState({ updateMethod: {
                ...this.state.updateMethod,
                responseStrategy: responseStrategy
            }
        });
    }

    onForwardedEndpointChange(forwardedEndpoint){
        this.setState({ updateMethod: {
                ...this.state.updateMethod,
                forwardedEndpoint: forwardedEndpoint,
                automaticForward: forwardedEndpoint ? this.state.updateMethod.automaticForward : false
            }
        });
    }

    onSimulateNetworkDelayChange(simulateNetworkDelay){
        this.setState({ updateMethod: {
                ...this.state.updateMethod,
                simulateNetworkDelay: simulateNetworkDelay
            }
        });
    }

    onAutomaticForward(automaticForward){
        this.setState({ updateMethod: {
                ...this.state.updateMethod,
                automaticForward: automaticForward
            }
        });
    }

    onNetworkDelayChange(networkDelay){
        this.setState({ updateMethod: {
                ...this.state.updateMethod,
                networkDelay: networkDelay
            }
        });
    }

    onMockOnFailureChange(mockOnFailure){
        this.setState({ updateMethod: {
                ...this.state.updateMethod,
                mockOnFailure: mockOnFailure
            }
        });
    }

    onDefaultMockResponseIdChange(defaultMockResponseId){
        this.setState({ updateMethod: {
                ...this.state.updateMethod,
                defaultMockResponseId: defaultMockResponseId,
                // Without a default response a request with no match can be forwarded
                automaticForward: defaultMockResponseId === "" ? this.state.updateMethod.automaticForward : false
            }
        });
    }

    onUpdateMethodClick(){
        // An empty field means "none": it is sent as null, and the delay as a number
        const update = this.state.updateMethod;
        const delay = update.networkDelay === "" || update.networkDelay === null || update.networkDelay === undefined
            ? null : Number(update.networkDelay);
        axios
            .put(process.env.PUBLIC_URL + "/api/rest/grpc/project/" + this.props.projectId + "/service/" +
                this.props.protoServiceId + "/method/" + this.props.methodId, {
                ...update,
                forwardedEndpoint: update.forwardedEndpoint ? update.forwardedEndpoint.trim() : null,
                defaultMockResponseId: update.defaultMockResponseId || null,
                networkDelay: delay,
                automaticForward: this.canEnableAutomaticForward() && !!update.automaticForward
            })
            .then(response => {
                this.props.getMethod();
            })
            .catch(error => {
                validateErrorResponse(error)
            });
    }

    canEnableAutomaticForward() {
        return !!this.state.updateMethod.forwardedEndpoint && !this.state.updateMethod.defaultMockResponseId
    }

    render() {
        return (
            <div className="modal fade" id="updateMethodModal" tabIndex="-1" role="dialog"
                 aria-labelledby="updateMethodModalLabel" aria-hidden="true">
                <div className="modal-dialog modal-dialog-centered modal-lg" role="document">
                    <div className="modal-content">
                        <div className="modal-header">
                            <h5 className="modal-title" id="updateMethodModalLabel">Update method</h5>
                            <button type="button" className="close" data-dismiss="modal" aria-label="Close">
                                <span aria-hidden="true">&times;</span>
                            </button>
                        </div>
                        <div className="modal-body">
                            <div className="form-group row">
                                <label htmlFor="updateMethodStatus" className="col-sm-3 col-form-label">Status</label>
                                <div className="col-sm-9">
                                    <select id="updateMethodStatus" className="form-control" value={this.state.updateMethod.status}
                                            onChange={event => this.onStatusChange(event.target.value)}>
                                        <option value={"MOCKED"}>{methodStatusFormatter("MOCKED")}</option>
                                        <option value={"DISABLED"}>{methodStatusFormatter("DISABLED")}</option>
                                        <option value={"FORWARDED"}>{methodStatusFormatter("FORWARDED")}</option>
                                        <option value={"RECORDING"}>{methodStatusFormatter("RECORDING")}</option>
                                        <option value={"RECORD_ONCE"}>{methodStatusFormatter("RECORD_ONCE")}</option>
                                        <option value={"ECHO"}>{methodStatusFormatter("ECHO")}</option>
                                    </select>
                                </div>
                            </div>
                            <div className="form-group row">
                                <label htmlFor="updateMethodResponseStrategy" className="col-sm-3 col-form-label">Response strategy</label>
                                <div className="col-sm-9">
                                    <select id="updateMethodResponseStrategy" className="form-control"
                                            value={this.state.updateMethod.responseStrategy}
                                            onChange={event => this.onResponseStrategyChange(event.target.value)}>
                                        <option value={"RANDOM"}>{methodResponseStrategy("RANDOM")}</option>
                                        <option value={"SEQUENCE"}>{methodResponseStrategy("SEQUENCE")}</option>
                                        <option value={"JSON_PATH"}>{methodResponseStrategy("JSON_PATH")}</option>
                                        <option value={"METADATA_MATCH"}>{methodResponseStrategy("METADATA_MATCH")}</option>
                                    </select>
                                    <small className="form-text text-muted">JSON path: the first enabled response with a JSON path that matches the request is given.
                                        The paths are on the page of each mock response.
                                        Metadata: the same, by the metadata of the call. When no response matches, the default response is given.</small>
                                </div>
                            </div>
                            <div className="form-group row">
                                <label htmlFor="updateMethodForwardedEndpoint" className="col-sm-3 col-form-label">Forwarded endpoint</label>
                                <div className="col-sm-9">
                                    <input className="form-control" type="text" id="updateMethodForwardedEndpoint" placeholder="host:port"
                                           value={this.state.updateMethod.forwardedEndpoint || ""}
                                           onChange={event => this.onForwardedEndpointChange(event.target.value)} onKeyDown={preventEnterEvent}/>
                                    <small className="form-text text-muted">The address of a real gRPC server as <code>host:port</code> (plain text), or <code>grpcs://host:port</code> for TLS.</small>
                                    <ForwardHostHint endpoint={this.state.updateMethod.forwardedEndpoint}/>
                                </div>
                            </div>
                            <div className="form-group row">
                                <label htmlFor="updateMethodAutomaticForward" className="col-sm-3 col-form-label">Automatic forward with no match</label>
                                <div className="col-sm-9">
                                    <input type="checkbox" id="updateMethodAutomaticForward"
                                            checked={this.canEnableAutomaticForward() && !!this.state.updateMethod.automaticForward}
                                            disabled={!this.canEnableAutomaticForward()}
                                            onChange={event => this.onAutomaticForward(event.target.checked)}/>
                                </div>
                            </div>
                            <div className="form-group row">
                                <label htmlFor="updateMethodSimulateNetworkDelay" className="col-sm-3 col-form-label">Simulate network delay</label>
                                <div className="col-sm-9">
                                    <input type="checkbox" id="updateMethodSimulateNetworkDelay" checked={!!this.state.updateMethod.simulateNetworkDelay}
                                           onChange={event => this.onSimulateNetworkDelayChange(event.target.checked)}/>
                                </div>
                            </div>
                            <div className="form-group row">
                                <label htmlFor="updateMethodNetworkDelay" className="col-sm-3 col-form-label">Network delay (ms)</label>
                                <div className="col-sm-9">
                                    <input className="form-control" type="number" min="0" id="updateMethodNetworkDelay" value={this.state.updateMethod.networkDelay === null || this.state.updateMethod.networkDelay === undefined ? "" : this.state.updateMethod.networkDelay}
                                           onChange={event => this.onNetworkDelayChange(event.target.value)} onKeyDown={preventEnterEvent}/>
                                </div>
                            </div>
                            <div className="form-group row">
                                <label htmlFor="updateMethodDefaultResponse" className="col-sm-3 col-form-label">Default response</label>
                                <div className="col-sm-9">
                                    <select id="updateMethodDefaultResponse" className="form-control"
                                            value={this.state.updateMethod.defaultMockResponseId || ""}
                                            onChange={event => this.onDefaultMockResponseIdChange(event.target.value)}>
                                        <option value="">No default response</option>
                                        {this.state.mockResponses.map(mockResponse =>
                                            <option key={mockResponse.id} value={mockResponse.id}>{mockResponse.name}</option>
                                        )}
                                    </select>
                                    <small className="form-text text-muted">Given by the strategy JSON path when no response matches the request.</small>
                                </div>
                            </div>
                            <div className="form-group row">
                                <label htmlFor="updateMethodMockOnFailure" className="col-sm-3 col-form-label">Mock on failure</label>
                                <div className="col-sm-9">
                                    <input type="checkbox" id="updateMethodMockOnFailure" checked={!!this.state.updateMethod.mockOnFailure}
                                           onChange={event => this.onMockOnFailureChange(event.target.checked)}/>
                                </div>
                            </div>
                        </div>
                        <div className="modal-footer">
                            <button className="btn btn-success" data-dismiss="modal" onClick={this.onUpdateMethodClick}><FontAwesomeIcon icon={faCheckCircle} className="button-icon"/>Update</button>
                        </div>
                    </div>
                </div>
            </div>
        );
    }
}

export default UpdateMethodModal;