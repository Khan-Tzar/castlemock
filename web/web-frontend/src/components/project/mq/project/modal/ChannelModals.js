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
import {faCheckCircle, faTrash} from "@fortawesome/free-solid-svg-icons";
import {FontAwesomeIcon} from "@fortawesome/react-fontawesome";
import {channelStatusFormatter} from "../../utility/MqFormatter";

const projectUrl = projectId => process.env.PUBLIC_URL + "/api/rest/mq/project/" + projectId;

/** The fields of the destinations of a channel; the same in the modal that creates and the one that updates */
export function DestinationFields(props) {
    const kafka = props.brokerType === "KAFKA";
    return (
        <div>
            <div className="form-group row">
                <label htmlFor={props.prefix + "Reads"} className="col-sm-3 col-form-label">Reads</label>
                <div className="col-sm-9">
                    <input className="form-control" type="text" id={props.prefix + "Reads"} value={props.requestDestination || ""}
                           placeholder={kafka ? "orders.requests" : "ORDERS.REQUEST"}
                           onChange={event => props.onChange({requestDestination: event.target.value})} onKeyDown={preventEnterEvent}/>
                    <small className="text-muted">The {kafka ? "topic" : "queue or topic"} whose messages Castle Mock reads. Empty: the channel only sends.</small>
                </div>
            </div>
            <div className="form-group row">
                <label htmlFor={props.prefix + "Sends"} className="col-sm-3 col-form-label">Sends to</label>
                <div className="col-sm-9">
                    <input className="form-control" type="text" id={props.prefix + "Sends"} value={props.replyDestination || ""}
                           placeholder={kafka ? "orders.replies" : "ORDERS.REPLY"}
                           onChange={event => props.onChange({replyDestination: event.target.value})} onKeyDown={preventEnterEvent}/>
                    <small className="text-muted">Where the answers and the messages sent by hand or on a schedule go. A request that names
                        its own destination for the answer ({kafka ? <span>the header <code>kafka_replyTopic</code></span> : <code>JMSReplyTo</code>}) is answered there.
                        Empty: the channel only reads.</small>
                </div>
            </div>
            {!kafka &&
                <div className="form-group row">
                    <label htmlFor={props.prefix + "Topic"} className="col-sm-3 col-form-label">Kind</label>
                    <div className="col-sm-9">
                        <select className="form-control" id={props.prefix + "Topic"} value={props.topic ? "TOPIC" : "QUEUE"}
                                onChange={event => props.onChange({topic: event.target.value === "TOPIC"})}>
                            <option value="QUEUE">Queues</option>
                            <option value="TOPIC">Topics</option>
                        </select>
                    </div>
                </div>
            }
        </div>
    );
}

export class CreateChannelModal extends PureComponent {

    constructor(props) {
        super(props);
        this.state = {name: "", requestDestination: "", replyDestination: "", topic: false, message: null};
        this.onCreateClick = this.onCreateClick.bind(this);
    }

    onCreateClick() {
        axios
            .post(projectUrl(this.props.projectId) + "/channel", {
                name: this.state.name,
                requestDestination: this.state.requestDestination,
                replyDestination: this.state.replyDestination,
                topic: this.state.topic
            })
            .then(response => {
                this.setState({name: "", requestDestination: "", replyDestination: "", message: null});
                document.getElementById("createChannelClose").click();
                this.props.history.push("/web/mq/project/" + this.props.projectId + "/channel/" + response.data.id);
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
        return (
            <div className="modal fade" id="createChannelModal" tabIndex="-1" role="dialog" aria-labelledby="createChannelModalLabel" aria-hidden="true">
                <div className="modal-dialog modal-dialog-centered modal-lg" role="document">
                    <div className="modal-content">
                        <div className="modal-header">
                            <h5 className="modal-title" id="createChannelModalLabel">Create channel</h5>
                            <button type="button" className="close" id="createChannelClose" data-dismiss="modal" aria-label="Close">
                                <span aria-hidden="true">&times;</span>
                            </button>
                        </div>
                        <div className="modal-body">
                            <form>
                                <div className="form-group row">
                                    <label htmlFor="createChannelName" className="col-sm-3 col-form-label">Name</label>
                                    <div className="col-sm-9">
                                        <input className="form-control" type="text" id="createChannelName" value={this.state.name}
                                               onChange={event => this.setState({name: event.target.value})} onKeyDown={preventEnterEvent}/>
                                    </div>
                                </div>
                                <DestinationFields prefix="createChannel" brokerType={this.props.brokerType}
                                                   requestDestination={this.state.requestDestination} replyDestination={this.state.replyDestination}
                                                   topic={this.state.topic} onChange={change => this.setState(change)}/>
                                {this.state.message && <div className="alert alert-danger" id="createChannelMessage">{this.state.message}</div>}
                                <small className="text-muted">A new channel is switched off: it starts to read when its status is set to mocked.</small>
                            </form>
                        </div>
                        <div className="modal-footer">
                            <button className="btn btn-success" id="createChannelSave" onClick={this.onCreateClick}
                                    disabled={!this.state.name.trim() || (!this.state.requestDestination.trim() && !this.state.replyDestination.trim())}>
                                <FontAwesomeIcon icon={faCheckCircle} className="button-icon"/>Create</button>
                        </div>
                    </div>
                </div>
            </div>
        );
    }
}

export class UpdateStatusModal extends PureComponent {

    constructor(props) {
        super(props);
        this.state = {status: "MOCKED"};
        this.onUpdateClick = this.onUpdateClick.bind(this);
    }

    onUpdateClick() {
        axios
            .put(projectUrl(this.props.projectId) + "/channel/status", {
                channelIds: this.props.selectedChannels.map(channel => channel.id),
                status: this.state.status
            })
            .then(() => this.props.getProject())
            .catch(error => validateErrorResponse(error));
    }

    render() {
        return (
            <div className="modal fade" id="updateStatusModal" tabIndex="-1" role="dialog" aria-labelledby="updateStatusModalLabel" aria-hidden="true">
                <div className="modal-dialog modal-dialog-centered modal-lg" role="document">
                    <div className="modal-content">
                        <div className="modal-header">
                            <h5 className="modal-title" id="updateStatusModalLabel">Update status?</h5>
                            <button type="button" className="close" data-dismiss="modal" aria-label="Close">
                                <span aria-hidden="true">&times;</span>
                            </button>
                        </div>
                        <div className="modal-body">
                            <p>Do you want to update the status of the following channels?</p>
                            <ul>{this.props.selectedChannels.map(channel => <li key={channel.id}>{channel.name}</li>)}</ul>
                            <div className="form-group row">
                                <label className="col-sm-2 col-form-label">Status</label>
                                <div className="col-sm-10">
                                    <select id="inputStatus" className="form-control" value={this.state.status} onChange={event => this.setState({status: event.target.value})}>
                                        <option value={"MOCKED"}>{channelStatusFormatter("MOCKED")}</option>
                                        <option value={"DISABLED"}>{channelStatusFormatter("DISABLED")}</option>
                                        <option value={"ECHO"}>{channelStatusFormatter("ECHO")}</option>
                                    </select>
                                </div>
                            </div>
                        </div>
                        <div className="modal-footer">
                            <button className="btn btn-primary" id="updateStatusSave" data-dismiss="modal" onClick={this.onUpdateClick}><FontAwesomeIcon icon={faCheckCircle} className="button-icon"/>Update</button>
                        </div>
                    </div>
                </div>
            </div>
        );
    }
}

export class DeleteChannelsModal extends PureComponent {

    constructor(props) {
        super(props);
        this.onDeleteClick = this.onDeleteClick.bind(this);
    }

    onDeleteClick() {
        Promise.all(this.props.selectedChannels.map(channel =>
            axios.delete(projectUrl(this.props.projectId) + "/channel/" + channel.id)))
            .then(() => this.props.getProject())
            .catch(error => validateErrorResponse(error));
    }

    render() {
        return (
            <div className="modal fade" id="deleteChannelsModal" tabIndex="-1" role="dialog" aria-labelledby="deleteChannelsModalLabel" aria-hidden="true">
                <div className="modal-dialog modal-dialog-centered modal-lg" role="document">
                    <div className="modal-content">
                        <div className="modal-header">
                            <h5 className="modal-title" id="deleteChannelsModalLabel">Delete channels?</h5>
                            <button type="button" className="close" data-dismiss="modal" aria-label="Close">
                                <span aria-hidden="true">&times;</span>
                            </button>
                        </div>
                        <div className="modal-body">
                            <p>Do you want to delete the following channels, with their mock responses?</p>
                            <ul>{this.props.selectedChannels.map(channel => <li key={channel.id}>{channel.name}</li>)}</ul>
                        </div>
                        <div className="modal-footer">
                            <button className="btn btn-danger" id="deleteChannelsConfirm" data-dismiss="modal" onClick={this.onDeleteClick}><FontAwesomeIcon icon={faTrash} className="button-icon"/>Delete</button>
                        </div>
                    </div>
                </div>
            </div>
        );
    }
}
