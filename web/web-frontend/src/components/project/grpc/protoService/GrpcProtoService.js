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
import {loadProjectUsage, withUsage, usageColumns} from "../../utility/Usage";
import ToolkitProvider, {Search} from "react-bootstrap-table2-toolkit";
import BootstrapTable from "react-bootstrap-table-next";
import PaginationFactory from "react-bootstrap-table2-paginator";
import validateErrorResponse from "../../../../utility/HttpResponseValidator";
import AuthenticationContext from "../../../../context/AuthenticationContext";
import UpdateProtoServiceModal from "./modal/UpdateProtoServiceModal";
import {isOnlyReader} from "../../../../utility/AuthorizeUtility";
import DeleteProtoServiceModal from "./modal/DeleteProtoServiceModal"
import UpdateEndpointModal from "./modal/UpdateEndpointModal";
import UpdateStatusModal from "./modal/UpdateStatusModal";
import {methodStatusFormatter, methodResponseStrategy, methodNoResponseText} from "../utility/GrpcFormatter"
import GrpcPort from "../utility/GrpcPort";
import {faTrash, faEdit, faCodeBranch} from "@fortawesome/free-solid-svg-icons";
import {FontAwesomeIcon} from "@fortawesome/react-fontawesome";

const { SearchBar } = Search;
const SELECT = true;
const DESELECT = false;

class GrpcProtoService extends PureComponent {

    constructor(props) {
        super(props);

        // Table
        this.onRowSelect = this.onRowSelect.bind(this);
        this.onRowSelectAll = this.onRowSelectAll.bind(this);
        this.nameFormat = this.nameFormat.bind(this);
        this.responseStrategyHeaderStyle = this.responseStrategyHeaderStyle.bind(this);
        this.statusHeaderStyle = this.statusHeaderStyle.bind(this);
        this.responseStrategyFormat = this.responseStrategyFormat.bind(this);
        this.statusFormat = this.statusFormat.bind(this);

        this.getProtoService = this.getProtoService.bind(this);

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
            dataField: 'inputType',
            text: 'Request type',
            sort: true
        }, {
            dataField: 'outputType',
            text: 'Answer type',
            sort: true
        }, {
            dataField: 'responseStrategy',
            text: 'Response strategy',
            sort: true,
            headerStyle: this.responseStrategyHeaderStyle,
            formatter: this.responseStrategyFormat
        }, {
            dataField: 'status',
            text: 'Status',
            sort: true,
            headerStyle: this.statusHeaderStyle,
            formatter: this.statusFormat
        }, ...usageColumns(() => this.state.usage)];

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
            protoServiceId: this.props.match.params.protoServiceId,
            protoService: {
                methods: []
            },
            selectedMethods: []
        };

        this.getProtoService();

        loadProjectUsage("grpc", this.props.match.params.projectId).then(usage => this.setState({usage: usage}));
    }

    responseStrategyHeaderStyle() {
        return { 'whiteSpace': 'nowrap', width: '200px' };
    }

    statusHeaderStyle() {
        return { 'whiteSpace': 'nowrap', width: '150px' };
    }
    
    onRowSelect(value, mode) {
        let methods = this.state.selectedMethods.slice();
        let method = {
            id: value.id,
            name: value.name
        };
        if(mode === SELECT){
            methods.push(method);
        } else if(mode === DESELECT){
            let index = methods.indexOf(method);
            methods.splice(index, 1);
        }
        this.setState({
            selectedMethods: methods
        });
    }

    onRowSelectAll(mode) {
        if(mode === SELECT){
            let methods = [];
            this.state.protoService.methods.forEach(value => {
                let method = {
                    id: value.id,
                    name: value.name
                };
                methods.push(method);
            });
            this.setState({
                selectedMethods: methods
            });
        } else if(mode === DESELECT){
            this.setState({
                selectedMethods: []
            });
        }
    }

    nameFormat(cell, row) {
        if(cell == null){
            return;
        }

        return (
            <div className="table-link">
                <Link to={"/web/grpc/project/" + this.state.projectId + "/service/" + this.state.protoServiceId + "/method/" + row.id}>{cell}</Link>
            </div>
        )
    }

    responseStrategyFormat(cell) {
        if(cell == null){
            return;
        }

        return methodResponseStrategy(cell);
    }

    statusFormat(cell, row) {
        if(cell == null){
            return;
        }

        if(row != null && row.noEnabledMockResponse === true){
            return (
                <span title={methodNoResponseText}>
                    {methodStatusFormatter(cell)} <span className="badge badge-warning method-no-response">No enabled response</span>
                </span>
            );
        }

        return methodStatusFormatter(cell);
    }

    getProtoService() {
        axios
            .get(process.env.PUBLIC_URL + "/api/rest/grpc/project/" + this.state.projectId + "/service/" + this.state.protoServiceId)
            .then(response => {
                this.setState({
                    protoService: response.data
                });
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
                                <li className="breadcrumb-item"><Link to={"/web/grpc/project/" + this.state.projectId}>Project</Link></li>
                                <li className="breadcrumb-item">{this.state.protoService.name}</li>
                            </ol>
                        </nav>
                    </div>
                    <div className="content-top">
                        <div className="title">
                            <h1>Service: {this.state.protoService.name}</h1>
                        </div>
                        <AuthenticationContext.Consumer>
                            {context => (
                                <div className="menu" align="right">
                                    <button className="btn btn-success demo-button-disabled menu-button" data-toggle="modal" data-target="#updateProtoServiceModal" disabled={isOnlyReader(context.authentication.role)}>
                                        <i className="fas fa-plus-circle"/>
                                        <FontAwesomeIcon icon={faEdit} className="button-icon"/>
                                        <span>Update service</span>
                                    </button>
                                    <button className="btn btn-danger demo-button-disabled menu-button" data-toggle="modal" data-target="#deleteProtoServiceModal" disabled={isOnlyReader(context.authentication.role)}>
                                        <FontAwesomeIcon icon={faTrash} className="button-icon"/><span>Delete service</span>
                                    </button>
                                </div>
                            )}
                        </AuthenticationContext.Consumer>
                    </div>
                    <div className="content-summary">
                        <dl className="row">
                            <dt className="col-sm-2 content-title">Full name</dt>
                            <dd className="col-sm-9"><code id="grpcServiceName" style={{userSelect: "all"}}>{this.state.protoService.uri}</code></dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-2 content-title">Called on</dt>
                            <dd className="col-sm-9" id="grpcServiceAddress"><GrpcPort>A method of the service is called
                                as <code>{this.state.protoService.uri}/Method</code>.</GrpcPort>
                            </dd>
                        </dl>
                    </div>
                    <div className="panel panel-primary table-panel">
                        <div className="panel-heading table-panel-heading">
                            <h3 className="panel-title">Methods</h3>
                        </div>
                        <div className="table-result">
                            <ToolkitProvider bootstrap4
                                             columns={ this.columns}
                                             data={withUsage(this.state.protoService.methods, this.state.usage, "target")}
                                             keyField="id"
                                             search>
                                {
                                    (props) => (
                                        <div>
                                            <div>
                                                <SearchBar {...props.searchProps} className={"table-filter-field"}/>
                                            </div>
                                            <BootstrapTable {...props.baseProps} bootstrap4
                                                            data={withUsage(this.state.protoService.methods, this.state.usage, "target")} columns={this.columns}
                                                            defaultSorted={this.defaultSort} keyField='id' hover
                                                            selectRow={this.selectRow}
                                                            striped
                                                            noDataIndication="No methods"
                                                            pagination={ PaginationFactory() }/>
                                        </div>
                                    )}
                            </ToolkitProvider>
                            <AuthenticationContext.Consumer>
                                {context => (
                                    <div className="panel-buttons">
                                        <button className="btn btn-primary demo-button-disabled menu-button" data-toggle="modal"
                                                disabled={this.state.selectedMethods.length === 0 || isOnlyReader(context.authentication.role)}
                                                data-target="#updateStatusModal"><FontAwesomeIcon icon={faEdit} className="button-icon"/><span>Update status</span></button>
                                        <button className="btn btn-primary demo-button-disabled menu-button" data-toggle="modal"
                                                disabled={this.state.selectedMethods.length === 0 || isOnlyReader(context.authentication.role)}
                                                data-target="#updateEndpointModal"><FontAwesomeIcon icon={faCodeBranch} className="button-icon"/><span>Update endpoint</span></button>
                                    </div>
                                )}
                            </AuthenticationContext.Consumer>
                        </div>
                    </div>
                    <HistoryPanel scope="object" kind="grpc" level="service" objectId={this.props.match.params.protoServiceId} onRestored={() => window.location.reload()}/>
                </section>
                <UpdateProtoServiceModal projectId={this.state.projectId} protoServiceId={this.state.protoServiceId} getProtoService={this.getProtoService} />
                <DeleteProtoServiceModal projectId={this.state.projectId} protoServiceId={this.state.protoServiceId} selectedMethods={this.state.selectedMethods} />
                <UpdateEndpointModal projectId={this.state.projectId} protoServiceId={this.state.protoServiceId} selectedMethods={this.state.selectedMethods} getProtoService={this.getProtoService} />
                <UpdateStatusModal projectId={this.state.projectId} protoServiceId={this.state.protoServiceId} selectedMethods={this.state.selectedMethods} getProtoService={this.getProtoService} />

            </div>
        )
    }
}

export default GrpcProtoService;