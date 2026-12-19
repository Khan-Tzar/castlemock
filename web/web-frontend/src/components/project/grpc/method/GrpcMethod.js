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
import FaultPanel from "../../utility/FaultPanel";
import {loadProjectUsage, withUsage, usageColumns} from "../../utility/Usage";
import {MyTestPanel, myTestColumn} from "../../utility/MyTestResponse";
import ResponseRules from "../../utility/ResponseRules";
import ToolkitProvider, {Search} from "react-bootstrap-table2-toolkit";
import BootstrapTable from "react-bootstrap-table-next";
import PaginationFactory from "react-bootstrap-table2-paginator";
import validateErrorResponse from "../../../../utility/HttpResponseValidator";
import AuthenticationContext from "../../../../context/AuthenticationContext";
import {isOnlyReader} from "../../../../utility/AuthorizeUtility";
import UpdateStatusModal from "./modal/UpdateStatusModal";
import UpdateMethodModal from "./modal/UpdateMethodModal";
import DeleteMockResponsesModal from "./modal/DeleteMockResponsesModal";
import CreateMockResponseModal from "./modal/CreateMockResponseModal";
import DuplicateMockResponseModal from "./modal/DuplicateMockResponseModal"
import {methodStatusFormatter, methodKindFormatter, methodResponseStrategy, mockResponseStatusFormatter,
    methodNoResponseText, grpcStatusCodeFormatter} from "../utility/GrpcFormatter"
import GrpcPort from "../utility/GrpcPort";
import {faTrash, faFile, faEdit, faCopy} from "@fortawesome/free-solid-svg-icons";
import {FontAwesomeIcon} from "@fortawesome/react-fontawesome";
import ForwardHostHint from "../../utility/ForwardHostHint";

const { SearchBar } = Search;
const SELECT = true;
const DESELECT = false;

class GrpcMethod extends PureComponent {

    constructor(props) {
        super(props);

        // Table
        this.onRowSelect = this.onRowSelect.bind(this);
        this.onRowSelectAll = this.onRowSelectAll.bind(this);
        this.nameFormat = this.nameFormat.bind(this);
        this.statusFormat = this.statusFormat.bind(this);
        this.getMethod = this.getMethod.bind(this);
        this.getProtoService = this.getProtoService.bind(this);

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
            dataField: 'statusCode',
            text: 'Status code',
            sort: true,
            formatter: grpcStatusCodeFormatter
        }, ...usageColumns(() => this.state.usage), myTestColumn(row => this.myTestPanel.current.open(row))];
        this.myTestPanel = React.createRef();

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
            protoServiceId: this.props.match.params.protoServiceId,
            methodId: this.props.match.params.methodId,
            method: {
                mockResponses: []
            },
            protoService: {
                uri: ""
            },
            selectedMockResponses: []
        };

        this.getMethod();

        loadProjectUsage("grpc", this.props.match.params.projectId).then(usage => this.setState({usage: usage}));
        this.getProtoService();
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
            this.state.method.mockResponses.forEach(value => {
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
                <Link to={"/web/grpc/project/" + this.state.projectId + "/service/" + this.state.protoServiceId + "/method/" + this.state.methodId + "/mockresponse/" + row.id }>{cell}</Link>
            </div>
        )
    }

    statusFormat(cell) {
        if(cell == null){
            return;
        }

        return mockResponseStatusFormatter(cell);
    }

    getMethod() {
        axios
            .get(process.env.PUBLIC_URL + "/api/rest/grpc/project/" + this.state.projectId + "/service/" + this.state.protoServiceId + "/method/" + this.state.methodId)
            .then(response => {
                this.setState({
                    method: response.data});
            })
            .catch(error => {
                validateErrorResponse(error)
            });
    }

    getProtoService() {
        axios
            .get(process.env.PUBLIC_URL + "/api/rest/grpc/project/" + this.state.projectId + "/service/" + this.state.protoServiceId)
            .then(response => {
                this.setState({
                    protoService: {
                        uri: response.data.uri
                    }
                });
            })
            .catch(error => {
                validateErrorResponse(error)
            });
    }

    onDuplicateClick(){
        let mockResponseIds = this.state.selectedMockResponses.map(mockResponse => mockResponse.id);
        axios
            .post(process.env.PUBLIC_URL + "/api/rest/grpc/project/" + this.state.projectId + "/service/" +
                this.state.protoServiceId + "/method/" + this.state.methodId + "/mockresponse/duplicate", {
                mockResponseIds: mockResponseIds
            })
            .then(response => {
                this.getMethod();
            })
            .catch(error => {
                validateErrorResponse(error)
            });
    }

    /** The name by which the method is called: package.Service/Method */
    fullName() {
        if(!this.state.protoService.uri || !this.state.method.name){
            return "";
        }
        return this.state.protoService.uri + "/" + this.state.method.name;
    }

    render() {
        const fullName = this.fullName();
        return (
            <div>
                <section>
                    <div className="navigation">
                        <nav aria-label="breadcrumb">
                            <ol className="breadcrumb breadcrumb-custom">
                                <li className="breadcrumb-item"><Link to={"/web"}>Home</Link></li>
                                <li className="breadcrumb-item"><Link to={"/web/grpc/project/" + this.state.projectId}>Project</Link></li>
                                <li className="breadcrumb-item"><Link to={"/web/grpc/project/" + this.state.projectId + "/service/" + this.state.protoServiceId}>Service</Link></li>
                                <li className="breadcrumb-item">{this.state.method.name}</li>
                            </ol>
                        </nav>
                    </div>
                    <div className="content-top">
                        <div className="title">
                            <h1>Method: {this.state.method.name}</h1>
                        </div>
                        <AuthenticationContext.Consumer>
                            {context => (
                                <div className="menu" align="right">
                                    <button className="btn btn-success demo-button-disabled menu-button" data-toggle="modal" data-target="#updateMethodModal" disabled={isOnlyReader(context.authentication.role)}>
                                        <i className="fas fa-plus-circle"/>
                                        <FontAwesomeIcon icon={faEdit} className="button-icon"/>
                                        <span>Update method</span>
                                    </button>
                                    <button className="btn btn-primary demo-button-disabled menu-button" data-toggle="modal" data-target="#createMockResponseModal" disabled={isOnlyReader(context.authentication.role)}>
                                        <i className="fas fa-plus-circle"/>
                                        <FontAwesomeIcon icon={faFile} className="button-icon"/>
                                        <span>Create response</span>
                                    </button>
                                </div>
                            )}
                        </AuthenticationContext.Consumer>
                    </div>
                    {this.state.method.noEnabledMockResponse === true &&
                        <div className="alert alert-warning" role="alert" id="methodNoResponse">
                            {methodNoResponseText}. Enable a mock response, or change the status of the method.
                        </div>
                    }
                    {this.state.method.clientStreaming === true &&
                        <div className="alert alert-warning" role="alert" id="methodClientStreaming">
                            This method takes a stream of requests. Such methods are not mocked yet: every call is answered with the status UNIMPLEMENTED.
                        </div>
                    }
                    <div className="content-summary">
                        <dl className="row">
                            <dt className="col-sm-3 content-title">Full name</dt>
                            <dd className="col-sm-9"><code id="grpcMethodName" style={{userSelect: "all"}}>{fullName}</code></dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-3 content-title">Called on</dt>
                            <dd className="col-sm-9" id="grpcMethodAddress"><GrpcPort fullName={fullName}>The method is called by its full name, for example:</GrpcPort>
                            </dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-3 content-title">Request type</dt>
                            <dd className="col-sm-9" id="grpcMethodInputType">{this.state.method.inputType}</dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-3 content-title">Answer type</dt>
                            <dd className="col-sm-9" id="grpcMethodOutputType">{this.state.method.outputType}</dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-3 content-title">Messages</dt>
                            <dd className="col-sm-9" id="grpcMethodKind">{methodKindFormatter(this.state.method)}</dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-3 content-title">Status</dt>
                            <dd className="col-sm-9">{methodStatusFormatter(this.state.method.status)}
                                {this.state.method.noEnabledMockResponse === true &&
                                    <span> <span className="badge badge-warning method-no-response">No enabled response</span></span>
                                }
                            </dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-3 content-title">Response strategy</dt>
                            <dd className="col-sm-9">{methodResponseStrategy(this.state.method.responseStrategy)}</dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-3 content-title">Forwarded endpoint</dt>
                            <dd className="col-sm-9">{this.state.method.forwardedEndpoint}
                                {this.state.method.forwardedEndpoint &&
                                    <ForwardHostHint endpoint={this.state.method.forwardedEndpoint} saved={true} short={true}/>}
                            </dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-3 content-title">Automatic forward with no match</dt>
                            <dd className="col-sm-9"><input type="checkbox" checked={!!this.state.method.automaticForward} disabled={true}/></dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-3 content-title">Simulate network delay</dt>
                            <dd className="col-sm-9"><input type="checkbox" checked={!!this.state.method.simulateNetworkDelay} disabled={true}/></dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-3 content-title">Network delay</dt>
                            <dd className="col-sm-9">{this.state.method.networkDelay} ms</dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-3 content-title">Default response</dt>
                            <dd className="col-sm-9">{this.state.method.defaultResponseName}</dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-3 content-title">Mock on failure</dt>
                            <dd className="col-sm-9"><input type="checkbox" checked={!!this.state.method.mockOnFailure} disabled={true}/></dd>
                        </dl>
                    </div>
                    <FaultPanel kind="GRPC" target="method" projectId={this.state.projectId} targetId={this.state.methodId} mockResponses={this.state.method.mockResponses}
                                networkDelay={this.state.method.simulateNetworkDelay ? this.state.method.networkDelay : null}/>
                    <MyTestPanel ref={this.myTestPanel} kind="GRPC" target="method" projectId={this.state.projectId} targetId={this.state.methodId}/>
                    <div className="panel panel-primary table-panel">
                        <div className="panel-heading table-panel-heading">
                            <h3 className="panel-title">Mock responses</h3>
                        </div>
                        <div className="table-result">
                            <ToolkitProvider bootstrap4
                                             columns={ this.columns}
                                             data={withUsage(this.state.method.mockResponses, this.state.usage, "response")}
                                             keyField="id"
                                             search>
                                {
                                    (props) => (
                                        <div>
                                            <div>
                                                <SearchBar {...props.searchProps} className={"table-filter-field"}/>
                                            </div>
                                            <BootstrapTable {...props.baseProps} bootstrap4
                                                            data={withUsage(this.state.method.mockResponses, this.state.usage, "response")} columns={this.columns}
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
                    <ResponseRules kind="grpc" target="method" projectId={this.state.projectId} targetParameter="methodId" targetId={this.state.methodId}
                                   url={process.env.PUBLIC_URL + "/api/rest/grpc/project/" + this.state.projectId + "/service/" + this.state.protoServiceId + "/method/" + this.state.methodId}
                                   rules={this.state.method.responseRules} mockResponses={this.state.method.mockResponses} onChanged={this.getMethod}/>
                    <HistoryPanel scope="object" kind="grpc" level="method" objectId={this.props.match.params.methodId} onRestored={() => window.location.reload()}/>
                </section>

                <UpdateStatusModal projectId={this.state.projectId} protoServiceId={this.state.protoServiceId} methodId={this.state.methodId} getMethod={this.getMethod} selectedMockResponses={this.state.selectedMockResponses} method={this.state.method}/>
                <CreateMockResponseModal projectId={this.state.projectId} protoServiceId={this.state.protoServiceId} methodId={this.state.methodId}/>
                <DeleteMockResponsesModal projectId={this.state.projectId} protoServiceId={this.state.protoServiceId} methodId={this.state.methodId} selectedMockResponses={this.state.selectedMockResponses} getMethod={this.getMethod}/>
                <UpdateMethodModal projectId={this.state.projectId} protoServiceId={this.state.protoServiceId} methodId={this.state.methodId} method={this.state.method} getMethod={this.getMethod}/>
                <DuplicateMockResponseModal projectId={this.state.projectId} protoServiceId={this.state.protoServiceId} methodId={this.state.methodId} getMethod={this.getMethod} selectedMockResponses={this.state.selectedMockResponses}/>
            </div>
        )
    }
}

export default GrpcMethod;