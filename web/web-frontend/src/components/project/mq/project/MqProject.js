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
import OwnerTeam from "../../utility/OwnerTeam";
import React, {PureComponent} from 'react';
import {Link} from "react-router-dom";
import axios from "axios";
import ToolkitProvider, {Search} from "react-bootstrap-table2-toolkit";
import BootstrapTable from "react-bootstrap-table-next";
import PaginationFactory from "react-bootstrap-table2-paginator";
import validateErrorResponse from "../../../../utility/HttpResponseValidator";
import Badge from "react-bootstrap/Badge";
import AuthenticationContext from "../../../../context/AuthenticationContext";
import {isOnlyReader} from "../../../../utility/AuthorizeUtility";
import UpdateProjectModal from "./modal/UpdateProjectModal"
import DeleteProjectModal from "./modal/DeleteProjectModal"
import BrokerModal from "./modal/BrokerModal"
import {CreateChannelModal, UpdateStatusModal, DeleteChannelsModal} from "./modal/ChannelModals"
import {faEdit, faTrash, faCloudDownloadAlt, faPlug, faFile} from "@fortawesome/free-solid-svg-icons";
import {FontAwesomeIcon} from "@fortawesome/react-fontawesome";
import {brokerTypeFormatter, channelStatusFormatter, channelNoResponseText} from "../utility/MqFormatter";

const { SearchBar } = Search;

const SELECT = true;
const DESELECT = false;

const BROKER_STATES = {
    CONNECTED: {bg: "success", text: "Connected"},
    CONNECTING: {bg: "secondary", text: "Connecting"},
    FAILED: {bg: "danger", text: "Not connected"},
    OFF: {bg: "secondary", text: "Switched off"}
};

class MqProject extends PureComponent {

    constructor(props) {
        super(props);

        this.onRowSelect = this.onRowSelect.bind(this);
        this.onRowSelectAll = this.onRowSelectAll.bind(this);
        this.nameFormat = this.nameFormat.bind(this);
        this.statusFormat = this.statusFormat.bind(this);
        this.getProject = this.getProject.bind(this);
        this.getBrokerStatus = this.getBrokerStatus.bind(this);
        this.onExportProjectClick = this.onExportProjectClick.bind(this);

        this.columns = [{
            dataField: 'id',
            text: 'id',
            hidden: true
        }, {
            dataField: 'name',
            text: 'Name',
            sort: true,
            formatter: this.nameFormat
        }, {
            dataField: 'requestDestination',
            text: 'Reads',
            sort: true
        }, {
            dataField: 'replyDestination',
            text: 'Sends to',
            sort: true
        }, {
            dataField: 'status',
            text: 'Status',
            sort: true,
            formatter: this.statusFormat
        }];

        this.selectRow = {
            mode: 'checkbox',
            onSelect: this.onRowSelect,
            onSelectAll: this.onRowSelectAll
        };

        this.defaultSort = [{
            dataField: 'name',
            order: 'asc'
        }];

        this.state = {
            projectId: this.props.match.params.projectId,
            project: {
                channels: []
            },
            broker: null,
            selectedChannels: []
        };

        this.getProject();
    }

    componentDidMount() {
        // The connection is tried in the background: the page follows it
        this.brokerTimer = setInterval(this.getBrokerStatus, 5000);
    }

    componentWillUnmount() {
        clearInterval(this.brokerTimer);
    }

    onRowSelect(value, mode) {
        let channels = this.state.selectedChannels.filter(channel => channel.id !== value.id);
        if(mode === SELECT){
            channels.push({id: value.id, name: value.name});
        }
        this.setState({
            selectedChannels: channels
        });
    }

    onRowSelectAll(mode) {
        if(mode === SELECT){
            this.setState({
                selectedChannels: this.state.project.channels.map(value => ({id: value.id, name: value.name}))
            });
        } else if(mode === DESELECT){
            this.setState({
                selectedChannels: []
            });
        }
    }

    nameFormat(cell, row) {
        if(cell == null){
            return;
        }

        return (
            <div className="table-link">
                <Link to={"/web/mq/project/" + this.state.projectId + "/channel/" + row.id}>{cell}</Link>
            </div>
        )
    }

    statusFormat(cell, row) {
        const reading = this.state.broker && (this.state.broker.reading || []).includes(row.id);
        return (
            <span>
                {channelStatusFormatter(cell)}
                {reading && <Badge bg="success" className="ml-2">reading</Badge>}
                {row.noEnabledMockResponse && <Badge bg="warning" text="dark" className="ml-2" title={channelNoResponseText}>no response</Badge>}
            </span>
        )
    }

    getProject() {
        axios
            .get(process.env.PUBLIC_URL + "/api/rest/mq/project/" + this.state.projectId)
            .then(response => {
                this.setState({
                    project: response.data,
                    selectedChannels: []
                });
                this.getBrokerStatus();
            })
            .catch(error => {
                validateErrorResponse(error)
            });
    }

    getBrokerStatus() {
        axios
            .get(process.env.PUBLIC_URL + "/api/rest/mq/project/" + this.state.projectId + "/broker/status")
            .then(response => {
                this.setState({
                    broker: response.data
                });
            })
            .catch(() => {
                // The state is asked again in a few seconds
            });
    }

    onExportProjectClick() {
        axios({
            url:  process.env.PUBLIC_URL + "/api/rest/mq/project/" + this.state.projectId + "/export",
            method: 'GET',
            responseType: 'blob'
        }).then((response) => {
            const url = window.URL.createObjectURL(new Blob([response.data]));
            const link = document.createElement('a');
            link.href = url;
            link.setAttribute('download', this.state.projectId + ".xml");
            document.body.appendChild(link);
            link.click();
        })
        .catch(error => {
            validateErrorResponse(error)
        });
    }

    renderBroker() {
        const project = this.state.project;
        if (!project.brokerType || !project.brokerUrl) {
            return <span id="mqBroker" className="text-muted">No broker yet: the project reads and sends nothing. Set the broker to connect it.</span>;
        }
        const state = this.state.broker ? BROKER_STATES[this.state.broker.state] : null;
        return (
            <div id="mqBroker">
                <div>{brokerTypeFormatter(project.brokerType)}, <code>{project.brokerUrl}</code>
                    {project.brokerUser && <span>, user <code>{project.brokerUser}</code></span>}
                    {project.brokerPasswordSet ? <span className="text-muted">, a password is kept</span> : <span className="text-muted">, no password</span>}
                </div>
                {state &&
                    <div><Badge bg={state.bg} id="mqBrokerState">{state.text}</Badge>
                        {this.state.broker.message && <span className="ml-2" id="mqBrokerMessage">{this.state.broker.message}</span>}
                    </div>}
            </div>
        );
    }

    render() {
        return (
            <div>
                <section>
                    <div className="navigation">
                        <nav aria-label="breadcrumb">
                            <ol className="breadcrumb breadcrumb-custom">
                                <li className="breadcrumb-item"><Link to={"/web"}>Home</Link></li>
                                <li className="breadcrumb-item">{this.state.project.name}</li>
                            </ol>
                        </nav>
                    </div>
                    <div className="content-top">
                        <div className="title">
                            <h1>Project: {this.state.project.name}</h1>
                        </div>
                        <AuthenticationContext.Consumer>
                            {context => (
                                <div className="menu" align="right">
                                    <button className="btn btn-success demo-button-disabled menu-button" data-toggle="modal" data-target="#updateProjectModal" disabled={isOnlyReader(context.authentication.role)}><FontAwesomeIcon icon={faEdit} className="button-icon"/><span>Update project</span></button>
                                    <button className="btn btn-primary demo-button-disabled menu-button" id="brokerOpen" data-toggle="modal" data-target="#brokerModal" disabled={isOnlyReader(context.authentication.role)}><FontAwesomeIcon icon={faPlug} className="button-icon"/><span>Broker</span></button>
                                    <Link className="btn btn-primary menu-button" id="receivedRequestsLink" to={"/web/mq/project/" + this.state.projectId + "/events"}><span>Messages</span></Link>
                                    <button className="btn btn-primary demo-button-disabled menu-button" onClick={this.onExportProjectClick} disabled={isOnlyReader(context.authentication.role)}><FontAwesomeIcon icon={faCloudDownloadAlt} className="button-icon"/><span>Export project</span></button>
                                    <button className="btn btn-danger demo-button-disabled menu-button" data-toggle="modal" data-target="#deleteProjectModal" disabled={isOnlyReader(context.authentication.role)}><FontAwesomeIcon icon={faTrash} className="button-icon"/><span>Delete project</span></button>
                                </div>
                            )}
                        </AuthenticationContext.Consumer>
                    </div>
                    <div className="content-summary">
                        <dl className="row">
                            <dt className="col-sm-2 content-title content-title">Description</dt>
                            <dd className="col-sm-9">{this.state.project.description}</dd>
                        </dl>
                        <OwnerTeam kind="mq" projectId={this.props.match.params.projectId} version={this.state.project.ownerTeam + "|" + this.state.project.ownerOnly}/>
                        <dl className="row">
                            <dt className="col-sm-2 content-title">Type</dt>
                            <dd className="col-sm-9"><Badge bg="dark">Message queue</Badge></dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-2 content-title">Broker</dt>
                            <dd className="col-sm-9">{this.renderBroker()}</dd>
                        </dl>
                    </div>
                    <div className="panel panel-primary table-panel">
                        <div className="panel-heading table-panel-heading">
                            <h3 className="panel-title">Channels</h3>
                        </div>
                        <div className="table-result">
                            <ToolkitProvider bootstrap4
                                             columns={ this.columns}
                                             data={this.state.project.channels}
                                             keyField="id"
                                             search>
                                {
                                    (props) => (
                                        <div>
                                            <div>
                                                <SearchBar {...props.searchProps} className={"table-filter-field"}/>
                                            </div>
                                            <BootstrapTable {...props.baseProps} bootstrap4
                                                            data={this.state.project.channels} columns={this.columns}
                                                            defaultSorted={this.defaultSort} keyField='id' hover
                                                            selectRow={this.selectRow}
                                                            noDataIndication="Create a channel: a queue or a topic that is read, answered or sent to"
                                                            pagination={ PaginationFactory() }/>
                                        </div>
                                    )}
                            </ToolkitProvider>
                            <AuthenticationContext.Consumer>
                                {context => (
                                    <div className="panel-buttons">
                                        <button className="btn btn-success demo-button-disabled menu-button" id="createChannelOpen" data-toggle="modal"
                                                disabled={isOnlyReader(context.authentication.role)}
                                                data-target="#createChannelModal"><FontAwesomeIcon icon={faFile} className="button-icon"/><span>Create channel</span></button>
                                        <button className="btn btn-primary demo-button-disabled menu-button" id="updateStatusOpen" data-toggle="modal"
                                                disabled={this.state.selectedChannels.length === 0 || isOnlyReader(context.authentication.role)}
                                                data-target="#updateStatusModal"><FontAwesomeIcon icon={faEdit} className="button-icon"/><span>Update status</span></button>
                                        <button className="btn btn-danger demo-button-disabled menu-button" id="deleteChannelsOpen" data-toggle="modal"
                                                disabled={this.state.selectedChannels.length === 0 || isOnlyReader(context.authentication.role)}
                                                data-target="#deleteChannelsModal"><FontAwesomeIcon icon={faTrash} className="button-icon"/><span>Delete channels</span></button>
                                    </div>
                                )}
                            </AuthenticationContext.Consumer>
                        </div>
                    </div>
                    <HistoryPanel scope="project" kind="mq" level="project" objectId={this.props.match.params.projectId} onRestored={() => window.location.reload()}/>
                </section>

                <DeleteProjectModal projectId={this.state.projectId}/>
                <UpdateProjectModal projectId={this.state.projectId} project={this.state.project} getProject={this.getProject}/>
                <BrokerModal projectId={this.state.projectId} project={this.state.project} getProject={this.getProject}/>
                <CreateChannelModal projectId={this.state.projectId} brokerType={this.state.project.brokerType} history={this.props.history}/>
                <UpdateStatusModal projectId={this.state.projectId} selectedChannels={this.state.selectedChannels} getProject={this.getProject}/>
                <DeleteChannelsModal projectId={this.state.projectId} selectedChannels={this.state.selectedChannels} getProject={this.getProject}/>
            </div>
        )
    }

}

export default MqProject;
