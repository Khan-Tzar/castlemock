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
import ToolkitProvider, {Search} from "react-bootstrap-table2-toolkit";
import BootstrapTable from "react-bootstrap-table-next";
import PaginationFactory from "react-bootstrap-table2-paginator";
import validateErrorResponse from "../../../../utility/HttpResponseValidator";
import AuthenticationContext from "../../../../context/AuthenticationContext";
import {isOnlyReader} from "../../../../utility/AuthorizeUtility";
import UpdateStatusModal from "./modal/UpdateStatusModal";
import UpdateChannelModal from "./modal/UpdateChannelModal";
import DeleteMockResponsesModal from "./modal/DeleteMockResponsesModal";
import CreateMockResponseModal from "./modal/CreateMockResponseModal";
import DuplicateMockResponseModal from "./modal/DuplicateMockResponseModal"
import {channelStatusFormatter, channelDirectionFormatter, channelResponseStrategy, mockResponseStatusFormatter,
    channelNoResponseText} from "../utility/MqFormatter"
import {faTrash, faFile, faEdit, faCopy} from "@fortawesome/free-solid-svg-icons";
import {FontAwesomeIcon} from "@fortawesome/react-fontawesome";

const { SearchBar } = Search;
const SELECT = true;
const DESELECT = false;

class MqChannel extends PureComponent {

    constructor(props) {
        super(props);

        // Table
        this.onRowSelect = this.onRowSelect.bind(this);
        this.onRowSelectAll = this.onRowSelectAll.bind(this);
        this.nameFormat = this.nameFormat.bind(this);
        this.statusFormat = this.statusFormat.bind(this);
        this.getChannel = this.getChannel.bind(this);
        this.getProject = this.getProject.bind(this);
        this.onDeleteChannelClick = this.onDeleteChannelClick.bind(this);

        // On click
        this.onDuplicateClick = this.onDuplicateClick.bind(this);

        this.columns = [{
            dataField: 'id',
            text: 'id',
            hidden: true
        }, {
            dataField: 'name',
            text: 'Response name',
            sort: true,
            formatter: this.nameFormat
        }, {
            dataField: 'status',
            text: 'Status',
            sort: true,
            formatter: this.statusFormat
        }, {
            dataField: 'publishInterval',
            text: 'Sent every',
            sort: true,
            formatter: cell => cell > 0 ? cell + " s" : ""
        }];

        this.defaultSort = [{
            dataField: 'name',
            order: 'asc'
        }];

        this.selectRow = {
            mode: 'checkbox',
            onSelect: this.onRowSelect,
            onSelectAll: this.onRowSelectAll
        };

        this.state = {
            projectId: this.props.match.params.projectId,
            channelId: this.props.match.params.channelId,
            channel: {
                mockResponses: []
            },
            project: {},
            selectedMockResponses: []
        };

        this.getChannel();

        this.getProject();
    }

    onRowSelect(value, mode) {
        let mockResponses = this.state.selectedMockResponses.slice();
        let mockResponse = {
            id: value.id,
            name: value.name
        };
        if(mode === SELECT){
            mockResponses.push(mockResponse);
        } else if(mode === DESELECT){
            let index = mockResponses.indexOf(mockResponse);
            mockResponses.splice(index, 1);
        }
        this.setState({
            selectedMockResponses: mockResponses
        });
    }

    onRowSelectAll(mode) {
        if(mode === SELECT){
            let mockResponses = [];
            this.state.channel.mockResponses.forEach(value => {
                let mockResponse = {
                    id: value.id,
                    name: value.name
                };
                mockResponses.push(mockResponse);
            });
            this.setState({
                selectedMockResponses: mockResponses
            });
        } else if(mode === DESELECT){
            this.setState({
                selectedMockResponses: []
            });
        }
    }

    nameFormat(cell, row) {
        if(cell == null){
            return;
        }

        return (
            <div className="table-link">
                <Link to={"/web/mq/project/" + this.state.projectId + "/channel/" + this.state.channelId + "/mockresponse/" + row.id }>{cell}</Link>
            </div>
        )
    }

    statusFormat(cell) {
        if(cell == null){
            return;
        }

        return mockResponseStatusFormatter(cell);
    }

    getChannel() {
        axios
            .get(process.env.PUBLIC_URL + "/api/rest/mq/project/" + this.state.projectId + "/channel/" + this.state.channelId)
            .then(response => {
                this.setState({
                    channel: response.data});
            })
            .catch(error => {
                validateErrorResponse(error)
            });
    }

    getProject() {
        axios
            .get(process.env.PUBLIC_URL + "/api/rest/mq/project/" + this.state.projectId)
            .then(response => {
                this.setState({
                    project: response.data
                });
            })
            .catch(error => {
                validateErrorResponse(error)
            });
    }

    onDeleteChannelClick() {
        axios
            .delete(process.env.PUBLIC_URL + "/api/rest/mq/project/" + this.state.projectId + "/channel/" + this.state.channelId)
            .then(() => {
                this.props.history.push("/web/mq/project/" + this.state.projectId);
            })
            .catch(error => {
                validateErrorResponse(error)
            });
    }

    onDuplicateClick(){
        let mockResponseIds = this.state.selectedMockResponses.map(mockResponse => mockResponse.id);
        axios
            .post(process.env.PUBLIC_URL + "/api/rest/mq/project/" + this.state.projectId + "/channel/" + this.state.channelId + "/mockresponse/duplicate", {
                mockResponseIds: mockResponseIds
            })
            .then(response => {
                this.getChannel();
            })
            .catch(error => {
                validateErrorResponse(error)
            });
    }

    render() {
        const kafka = this.state.project.brokerType === "KAFKA";
        return (
            <div>
                <section>
                    <div className="navigation">
                        <nav aria-label="breadcrumb">
                            <ol className="breadcrumb breadcrumb-custom">
                                <li className="breadcrumb-item"><Link to={"/web"}>Home</Link></li>
                                <li className="breadcrumb-item"><Link to={"/web/mq/project/" + this.state.projectId}>Project</Link></li>
                                <li className="breadcrumb-item">{this.state.channel.name}</li>
                            </ol>
                        </nav>
                    </div>
                    <div className="content-top">
                        <div className="title">
                            <h1>Channel: {this.state.channel.name}</h1>
                        </div>
                        <AuthenticationContext.Consumer>
                            {context => (
                                <div className="menu" align="right">
                                    <button className="btn btn-success demo-button-disabled menu-button" data-toggle="modal" data-target="#updateChannelModal" disabled={isOnlyReader(context.authentication.role)}>
                                        <i className="fas fa-plus-circle"/>
                                        <FontAwesomeIcon icon={faEdit} className="button-icon"/>
                                        <span>Update channel</span>
                                    </button>
                                    <button className="btn btn-primary demo-button-disabled menu-button" data-toggle="modal" data-target="#createMockResponseModal" disabled={isOnlyReader(context.authentication.role)}>
                                        <i className="fas fa-plus-circle"/>
                                        <FontAwesomeIcon icon={faFile} className="button-icon"/>
                                        <span>Create response</span>
                                    </button>
                                    <button className="btn btn-danger demo-button-disabled menu-button" id="deleteChannelOpen" data-toggle="modal" data-target="#deleteChannelModal" disabled={isOnlyReader(context.authentication.role)}>
                                        <FontAwesomeIcon icon={faTrash} className="button-icon"/>
                                        <span>Delete channel</span>
                                    </button>
                                </div>
                            )}
                        </AuthenticationContext.Consumer>
                    </div>
                    {this.state.channel.noEnabledMockResponse === true &&
                        <div className="alert alert-warning" role="alert" id="channelNoResponse">
                            {channelNoResponseText}. Enable a mock response, or change the status of the channel.
                        </div>
                    }
                    <div className="content-summary">
                        <dl className="row">
                            <dt className="col-sm-3 content-title">Reads</dt>
                            <dd className="col-sm-9" id="mqChannelReads">{this.state.channel.requestDestination
                                ? <code style={{userSelect: "all"}}>{this.state.channel.requestDestination}</code>
                                : <span className="text-muted">Nothing: the channel only sends</span>}</dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-3 content-title">Sends to</dt>
                            <dd className="col-sm-9" id="mqChannelSends">{this.state.channel.replyDestination
                                ? <code style={{userSelect: "all"}}>{this.state.channel.replyDestination}</code>
                                : <span className="text-muted">Nothing of its own: a request is answered only where it asks for its answer</span>}</dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-3 content-title">Kind</dt>
                            <dd className="col-sm-9" id="mqChannelKind">{kafka ? "Topics" : (this.state.channel.topic ? "Topics" : "Queues")}, {channelDirectionFormatter(this.state.channel).toLowerCase()}</dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-3 content-title">Status</dt>
                            <dd className="col-sm-9">{channelStatusFormatter(this.state.channel.status)}
                                {this.state.channel.noEnabledMockResponse === true &&
                                    <span> <span className="badge badge-warning channel-no-response">No enabled response</span></span>
                                }
                            </dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-3 content-title">Response strategy</dt>
                            <dd className="col-sm-9">{channelResponseStrategy(this.state.channel.responseStrategy)}</dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-3 content-title">Delay the answers</dt>
                            <dd className="col-sm-9"><input type="checkbox" checked={!!this.state.channel.simulateNetworkDelay} disabled={true}/></dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-3 content-title">Delay</dt>
                            <dd className="col-sm-9">{this.state.channel.networkDelay} ms</dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-3 content-title">Default response</dt>
                            <dd className="col-sm-9">{this.state.channel.defaultResponseName}</dd>
                        </dl>
                    </div>
                    <div className="panel panel-primary table-panel">
                        <div className="panel-heading table-panel-heading">
                            <h3 className="panel-title">Mock responses</h3>
                        </div>
                        <div className="table-result">
                            <ToolkitProvider bootstrap4
                                             columns={ this.columns}
                                             data={this.state.channel.mockResponses}
                                             keyField="id"
                                             search>
                                {
                                    (props) => (
                                        <div>
                                            <div>
                                                <SearchBar {...props.searchProps} className={"table-filter-field"}/>
                                            </div>
                                            <BootstrapTable {...props.baseProps} bootstrap4
                                                            data={this.state.channel.mockResponses} columns={this.columns}
                                                            defaultSorted={this.defaultSort} keyField='id' hover
                                                            selectRow={this.selectRow}
                                                            noDataIndication="No mock responses"
                                                            pagination={ PaginationFactory() }/>
                                        </div>
                                    )}
                            </ToolkitProvider>
                            <AuthenticationContext.Consumer>
                                {context => (
                                    <div className="panel-buttons">
                                        <button className="btn btn-primary demo-button-disabled menu-button" data-toggle="modal"
                                                disabled={this.state.selectedMockResponses.length === 0 || isOnlyReader(context.authentication.role)}
                                                data-target="#updateStatusModal"><FontAwesomeIcon icon={faEdit} className="button-icon"/><span>Update status</span></button>
                                        <button className="btn btn-primary demo-button-disabled menu-button" data-toggle="modal"
                                                disabled={this.state.selectedMockResponses.length === 0 || isOnlyReader(context.authentication.role)}
                                                data-target="#duplicateModal"><FontAwesomeIcon icon={faCopy} className="button-icon"/><span>Duplicate</span></button>
                                        <button className="btn btn-danger demo-button-disabled menu-button" data-toggle="modal"
                                                disabled={this.state.selectedMockResponses.length === 0 || isOnlyReader(context.authentication.role)}
                                                data-target="#deleteMockResponsesModal"><FontAwesomeIcon icon={faTrash} className="button-icon"/><span>Delete responses</span></button>
                                    </div>
                                )}
                            </AuthenticationContext.Consumer>
                        </div>
                    </div>
                    <HistoryPanel scope="object" kind="mq" level="channel" objectId={this.props.match.params.channelId} onRestored={() => window.location.reload()}/>
                </section>

                <UpdateStatusModal projectId={this.state.projectId} channelId={this.state.channelId} getChannel={this.getChannel} selectedMockResponses={this.state.selectedMockResponses} channel={this.state.channel}/>
                <CreateMockResponseModal projectId={this.state.projectId} channelId={this.state.channelId}/>
                <DeleteMockResponsesModal projectId={this.state.projectId} channelId={this.state.channelId} selectedMockResponses={this.state.selectedMockResponses} getChannel={this.getChannel}/>
                <UpdateChannelModal projectId={this.state.projectId} brokerType={this.state.project.brokerType} channelId={this.state.channelId} channel={this.state.channel} getChannel={this.getChannel}/>
                <div className="modal fade" id="deleteChannelModal" tabIndex="-1" role="dialog" aria-hidden="true">
                    <div className="modal-dialog modal-dialog-centered" role="document">
                        <div className="modal-content">
                            <div className="modal-header">
                                <h5 className="modal-title">Delete channel?</h5>
                                <button type="button" className="close" data-dismiss="modal" aria-label="Close"><span aria-hidden="true">&times;</span></button>
                            </div>
                            <div className="modal-body">
                                <p>Do you want to delete the channel {this.state.channel.name}, with its mock responses?</p>
                            </div>
                            <div className="modal-footer">
                                <button className="btn btn-danger" id="deleteChannelConfirm" data-dismiss="modal" onClick={this.onDeleteChannelClick}><FontAwesomeIcon icon={faTrash} className="button-icon"/>Delete</button>
                            </div>
                        </div>
                    </div>
                </div>
                <DuplicateMockResponseModal projectId={this.state.projectId} channelId={this.state.channelId} getChannel={this.getChannel} selectedMockResponses={this.state.selectedMockResponses}/>
            </div>
        )
    }
}

export default MqChannel;