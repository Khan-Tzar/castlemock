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
import DefinitionCheck from "../../utility/DefinitionCheck";
import React, {PureComponent} from 'react';
import {Link} from "react-router-dom";
import axios from "axios";
import {loadProjectUsage, withUsage, usageColumns} from "../../utility/Usage";
import ToolkitProvider, {Search} from "react-bootstrap-table2-toolkit";
import BootstrapTable from "react-bootstrap-table-next";
import PaginationFactory from "react-bootstrap-table2-paginator";
import validateErrorResponse from "../../../../utility/HttpResponseValidator";
import Badge from "react-bootstrap/Badge";
import AuthenticationContext from "../../../../context/AuthenticationContext";
import {isOnlyReader} from "../../../../utility/AuthorizeUtility";
import UpdateEndpointModal from "./modal/UpdateEndpointModal"
import UpdateStatusModal from "./modal/UpdateStatusModal"
import UpdateProjectModal from "./modal/UpdateProjectModal"
import DeleteProtoServicesModal from "./modal/DeleteProtoServicesModal"
import DeleteProjectModal from "./modal/DeleteProjectModal"
import UploadProtoModal from "./modal/UploadProtoModal"
import {faEdit, faTrash, faCloudDownloadAlt, faCloudUploadAlt, faCodeBranch} from "@fortawesome/free-solid-svg-icons";
import {FontAwesomeIcon} from "@fortawesome/react-fontawesome";
import {grpcPortText} from "../utility/GrpcFormatter";

const { SearchBar } = Search;

const SELECT = true;
const DESELECT = false;

class GrpcProject extends PureComponent {

    constructor(props) {
        super(props);

        // Table
        this.onRowSelect = this.onRowSelect.bind(this);
        this.onRowSelectAll = this.onRowSelectAll.bind(this);
        this.resourceNameFormat = this.resourceNameFormat.bind(this);
        this.nameFormat = this.nameFormat.bind(this);
        this.statusHeaderStyle = this.statusHeaderStyle.bind(this);

        // Getters
        this.getProject = this.getProject.bind(this);

        // On click
        this.onExportProjectClick = this.onExportProjectClick.bind(this);

        // Setters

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
            dataField: 'statusCount.MOCKED',
            text: 'Mocked',
            width: 20,
            sort: true,
            align: "center",
            headerStyle: this.statusHeaderStyle
        }, {
            dataField: 'statusCount.DISABLED',
            text: 'Disabled',
            width: 20,
            sort: true,
            align: "center",
            headerStyle: this.statusHeaderStyle
        }, {
            dataField: 'statusCount.FORWARDED',
            text: 'Forwarded',
            width: 20,
            sort: true,
            align: "center",
            headerStyle: this.statusHeaderStyle
        }, {
            dataField: 'statusCount.RECORDING',
            text: 'Recording',
            width: 20,
            sort: true,
            align: "center",
            headerStyle: this.statusHeaderStyle
        }, {
            dataField: 'statusCount.RECORD_ONCE',
            text: 'Record once',
            width: 20,
            sort: true,
            align: "center",
            headerStyle: this.statusHeaderStyle
        }, {
            dataField: 'statusCount.ECHO',
            text: 'Echo',
            width: 20,
            sort: true,
            align: "center",
            headerStyle: this.statusHeaderStyle
        }, ...usageColumns(() => this.state.usage)];

        this.resourceColumns = [{
            dataField: 'id',
            text: 'id',
            hidden: true
        }, {
            dataField: 'name',
            text: 'Path',
            sort: true,
            formatter: this.resourceNameFormat
        }];

        this.updateColumns = [{
            dataField: 'id',
            text: 'id',
            hidden: true
        }, {
            dataField: 'name',
            text: 'Name',
            sort: true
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
                protoServices: [],
                resources: []
            },
            selectedProtoServices: []
        };

        this.getProject();

        loadProjectUsage("grpc", this.props.match.params.projectId).then(usage => this.setState({usage: usage}));
    }

    statusHeaderStyle() {
        return { 'whiteSpace': 'nowrap', width: '140px' };
    }

    onRowSelect(value, mode) {
        let protoServices = this.state.selectedProtoServices.slice();
        let protoService = {
            id: value.id,
            name: value.name
        };
        if(mode === SELECT){
            protoServices.push(protoService);
        } else if(mode === DESELECT){
            let index = protoServices.indexOf(protoService);
            protoServices.splice(index, 1);
        }
        this.setState({
            selectedProtoServices: protoServices
        });
    }

    onRowSelectAll(mode) {
        if(mode === SELECT){
            let protoServices = [];
            this.state.project.protoServices.forEach(value => {
                let protoService = {
                    id: value.id,
                    name: value.name
                };
                protoServices.push(protoService);
            });
            this.setState({
                selectedProtoServices: protoServices
            });
        } else if(mode === DESELECT){
            this.setState({
                selectedProtoServices: []
            });
        }
    }

    nameFormat(cell, row) {
        if(cell == null){
            return;
        }

        return (
            <div className="table-link">
                <Link to={"/web/grpc/project/" + this.state.projectId + "/service/" + row.id}>{cell}</Link>
            </div>
        )
    }

    resourceNameFormat(cell, row) {
        if(cell == null){
            return;
        }

        return (
            <div className="table-link">
                <Link to={"/web/grpc/project/" + this.state.projectId + "/resource/" + row.id}>{cell}</Link>
            </div>
        )
    }

    getProject() {
        axios
            .get(process.env.PUBLIC_URL + "/api/rest/grpc/project/" + this.state.projectId)
            .then(response => {
                this.setState({
                    project: response.data
                });
            })
            .catch(error => {
                validateErrorResponse(error)
            });
    }

    onExportProjectClick() {
        axios({
            url:  process.env.PUBLIC_URL + "/api/rest/grpc/project/" + this.state.projectId + "/export",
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
                                    <button className="btn btn-primary demo-button-disabled menu-button" id="uploadProtoOpen" data-toggle="modal" data-target="#uploadProtoModal" disabled={isOnlyReader(context.authentication.role)}><FontAwesomeIcon icon={faCloudUploadAlt} className="button-icon"/><span>Upload .proto files</span></button>
                                    <Link className="btn btn-primary menu-button" id="receivedRequestsLink" to={"/web/grpc/project/" + this.state.projectId + "/events"}><span>Received requests</span></Link>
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
                        <OwnerTeam kind="grpc" projectId={this.props.match.params.projectId} version={this.state.project.ownerTeam + "|" + this.state.project.ownerOnly}/>
                        <dl className="row">
                            <dt className="col-sm-2 content-title">Type</dt>
                            <dd className="col-sm-9"><Badge bg="info" text="dark">gRPC</Badge></dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-2 content-title">Called on</dt>
                            <dd className="col-sm-9" id="grpcProjectAddress">{grpcPortText} A method is called by its full name, <code>package.Service/Method</code>.
                                <div className="text-muted small">When another project has a service with the same name, the caller names this project
                                    with the metadata entry <code style={{userSelect: "all"}}>x-mock-project: {this.state.projectId}</code> (the id or the name of the project).</div>
                            </dd>
                        </dl>
                        <DefinitionCheck kind="grpc" projectId={this.props.match.params.projectId}
                                         version={(this.state.project.resources || []).map(resource => resource.id).join(",")}/>
                    </div>
                    <div className="panel panel-primary table-panel">
                        <div className="panel-heading table-panel-heading">
                            <h3 className="panel-title">Services</h3>
                        </div>
                        <div className="table-result">
                            <ToolkitProvider bootstrap4
                                             columns={ this.columns}
                                             data={withUsage(this.state.project.protoServices, this.state.usage, "group")}
                                             keyField="id"
                                             search>
                                {
                                    (props) => (
                                        <div>
                                            <div>
                                                <SearchBar {...props.searchProps} className={"table-filter-field"}/>
                                            </div>
                                            <BootstrapTable {...props.baseProps} bootstrap4
                                                            data={withUsage(this.state.project.protoServices, this.state.usage, "group")} columns={this.columns}
                                                            defaultSorted={this.defaultSort} keyField='id' hover
                                                            selectRow={this.selectRow}
                                                            noDataIndication="Upload .proto files to load the services"
                                                            pagination={ PaginationFactory() }/>
                                        </div>
                                    )}
                            </ToolkitProvider>
                            <AuthenticationContext.Consumer>
                                {context => (
                                    <div className="panel-buttons">
                                        <button className="btn btn-primary demo-button-disabled menu-button" data-toggle="modal"
                                                disabled={this.state.selectedProtoServices.length === 0 || isOnlyReader(context.authentication.role)}
                                                data-target="#updateStatusModal"><FontAwesomeIcon icon={faEdit} className="button-icon"/><span>Update status</span></button>
                                        <button className="btn btn-primary demo-button-disabled menu-button" data-toggle="modal"
                                                disabled={this.state.selectedProtoServices.length === 0 || isOnlyReader(context.authentication.role)}
                                                data-target="#updateEndpointModal"><FontAwesomeIcon icon={faCodeBranch} className="button-icon"/><span>Update endpoint</span></button>
                                        <button className="btn btn-danger demo-button-disabled menu-button" data-toggle="modal"
                                                disabled={this.state.selectedProtoServices.length === 0 || isOnlyReader(context.authentication.role)}
                                                data-target="#deleteProtoServicesModal"><FontAwesomeIcon icon={faTrash} className="button-icon"/><span>Delete services</span></button>
                                    </div>
                                )}
                            </AuthenticationContext.Consumer>
                        </div>
                    </div>
                    <div className="panel panel-primary table-panel">
                        <div className="panel-heading table-panel-heading">
                            <h3 className="panel-title">.proto files</h3>
                        </div>
                        <div className="table-result">
                            <ToolkitProvider bootstrap4
                                             columns={ this.resourceColumns}
                                             data={this.state.project.resources}
                                             keyField="id"
                                             search>
                                {
                                    (props) => (
                                        <div>
                                            <BootstrapTable {...props.baseProps} bootstrap4
                                                            data={this.state.project.resources} columns={this.resourceColumns}
                                                            defaultSorted={this.defaultSort} keyField='id' hover
                                                            noDataIndication="No .proto files"
                                                            pagination={ PaginationFactory() }/>
                                        </div>
                                    )}
                            </ToolkitProvider>
                        </div>
                    </div>
                    <HistoryPanel scope="project" kind="grpc" level="project" objectId={this.props.match.params.projectId} onRestored={() => window.location.reload()}/>
                </section>

                <DeleteProtoServicesModal projectId={this.state.projectId} selectedProtoServices={this.state.selectedProtoServices} getProject={this.getProject}/>
                <DeleteProjectModal projectId={this.state.projectId}/>
                <UpdateEndpointModal projectId={this.state.projectId} selectedProtoServices={this.state.selectedProtoServices} getProject={this.getProject}/>
                <UpdateProjectModal projectId={this.state.projectId} project={this.state.project} getProject={this.getProject}/>
                <UpdateStatusModal projectId={this.state.projectId} selectedProtoServices={this.state.selectedProtoServices} getProject={this.getProject}/>
                <UploadProtoModal projectId={this.state.projectId} getProject={this.getProject}/>
            </div>
        )
    }

}

export default GrpcProject;