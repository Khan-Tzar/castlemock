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

import React, {PureComponent} from 'react';
import {EventScenario} from "../../project/utility/ScenarioHeader";
import axios from "axios";
import validateErrorResponse from "../../../utility/HttpResponseValidator";
import {Link} from "react-router-dom";
import Tabs from "react-bootstrap/Tabs";
import Tab from "react-bootstrap/Tab";
import ToolkitProvider from "react-bootstrap-table2-toolkit";
import BootstrapTable from "react-bootstrap-table-next";
import PaginationFactory from "react-bootstrap-table2-paginator";
import {grpcStatusCodeFormatter} from "../../project/grpc/utility/GrpcFormatter";

class GrpcEvent extends PureComponent {

    constructor(props) {
        super(props);
        this.getEvent = this.getEvent.bind(this);

        this.columns = [{
            dataField: 'id',
            text: 'id',
            hidden: true
        }, {
            dataField: 'name',
            text: 'Name',
            sort: true
        }, {
            dataField: 'value',
            text: 'Value',
            sort: true
        }];

        this.defaultSort = [{
            dataField: 'name',
            order: 'asc'
        }];

        this.state = {
            eventId: this.props.match.params.eventId,
            event: {
                request: {
                    httpHeaders: []
                },
                response: null
            }
        };

        this.getEvent();
    }


    getEvent() {
        axios
            .get(process.env.PUBLIC_URL + "/api/rest/grpc/event/" + this.state.eventId)
            .then(response => {
                this.setState({
                    event: response.data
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
                                <li className="breadcrumb-item"><Link to={"/web/event"}>Log</Link></li>
                                <li className="breadcrumb-item"><Link to={"/web/grpc/event/" + this.state.eventId}>{this.state.eventId}</Link></li>
                            </ol>
                        </nav>
                    </div>
                    <div className="content-top">
                        <div className="title">
                            <h1>gRPC event: {this.state.event.id}</h1>
                        </div>
                    </div>
                    <div className="content-summary">
                        <dl className="row">
                            <dt className="col-sm-3 content-title">Event Id</dt>
                            <dd className="col-sm-9">{this.state.event.id}</dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-3 content-title">Project id</dt>
                            <dd className="col-sm-9"><Link to={"/web/grpc/project/" + this.state.event.projectId}>{this.state.event.projectId}</Link></dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-3 content-title">Service id</dt>
                            <dd className="col-sm-9"><Link to={"/web/grpc/project/" + this.state.event.projectId + "/service/" + this.state.event.protoServiceId}>{this.state.event.protoServiceId}</Link></dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-3 content-title">Method id</dt>
                            <dd className="col-sm-9"><Link to={"/web/grpc/project/" + this.state.event.projectId + "/service/" + this.state.event.protoServiceId + "/method/" + this.state.event.methodId}>{this.state.event.methodId}</Link></dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-3 content-title">Start date</dt>
                            <dd className="col-sm-9">{new Date(this.state.event.startDate).toLocaleString()}</dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-3 content-title">End date</dt>
                            <dd className="col-sm-9">{new Date(this.state.event.endDate).toLocaleString()}</dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-3 content-title">Method</dt>
                            <dd className="col-sm-9" id="eventMethodName">{this.state.event.request.uri}</dd>
                        </dl>
                        {this.state.event.response !== null && this.state.event.response !== undefined &&
                            <dl className="row">
                                <dt className="col-sm-3 content-title">Status code</dt>
                                <dd className="col-sm-9" id="eventStatusCode">{grpcStatusCodeFormatter(this.state.event.response.statusCode)}</dd>
                            </dl>
                        }
                        {this.state.event.response !== null && this.state.event.response !== undefined && this.state.event.response.statusMessage &&
                            <dl className="row">
                                <dt className="col-sm-3 content-title">Status message</dt>
                                <dd className="col-sm-9" id="eventStatusMessage" style={{whiteSpace: "pre-line"}}>{this.state.event.response.statusMessage}</dd>
                            </dl>
                        }
                        <EventScenario kind="grpc" event={this.state.event}/>
                    </div>
                    <div>
                        <Tabs defaultActiveKey="request">
                            <Tab eventKey="request" title="Request">
                                {this.state.event.request.body !== null && this.state.event.request.body !== undefined && this.state.event.request.body !== "" &&
                                <div>
                                    <h2>Body (JSON)</h2>
                                    <textarea className="form-control" id="requestBody" rows="10"
                                              value={this.state.event.request.body} disabled={true}/>
                                </div>
                                }
                                <h2>Metadata</h2>
                                <div className="table-result">
                                    <ToolkitProvider bootstrap4
                                                     columns={ this.columns}
                                                     data={this.state.event.request.httpHeaders || []}
                                                     keyField="name"
                                                     search>
                                        {
                                            (props) => (
                                                <div>
                                                    <BootstrapTable {...props.baseProps} bootstrap4
                                                                    data={this.state.event.request.httpHeaders || []} columns={this.columns}
                                                                    defaultSorted={this.defaultSort} keyField='name' hover
                                                                    striped
                                                                    noDataIndication="No metadata"
                                                                    pagination={ PaginationFactory() }/>
                                                </div>
                                            )}
                                    </ToolkitProvider>
                                </div>
                            </Tab>
                            {this.state.event.response !== null && this.state.event.response !== undefined &&
                            <Tab eventKey="response" title="Response">
                                {this.state.event.response.body !== null && this.state.event.response.body !== undefined && this.state.event.response.body !== "" &&
                                <div>
                                    <h2>Body (JSON)</h2>
                                    <textarea className="form-control" id="responseBody" rows="10"
                                              value={this.state.event.response.body} disabled={true}/>
                                </div>
                                }
                                <div>
                                    <h2>Metadata</h2>
                                    <div className="table-result">
                                        <ToolkitProvider bootstrap4
                                                         columns={ this.columns}
                                                         data={this.state.event.response.httpHeaders || []}
                                                         keyField="name"
                                                         search>
                                            {
                                                (props) => (
                                                    <div>
                                                        <BootstrapTable {...props.baseProps} bootstrap4
                                                                        data={this.state.event.response.httpHeaders || []} columns={this.columns}
                                                                        defaultSorted={this.defaultSort} keyField='name' hover
                                                                        striped
                                                                        noDataIndication="No metadata"
                                                                        pagination={ PaginationFactory() }/>
                                                    </div>
                                                )}
                                        </ToolkitProvider>
                                    </div>
                                </div>
                            </Tab>
                            }
                        </Tabs>
                    </div>
                </section>
            </div>
        )
    }

}

export default GrpcEvent;