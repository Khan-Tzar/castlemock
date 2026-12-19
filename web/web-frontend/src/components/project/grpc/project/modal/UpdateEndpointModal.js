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
import ToolkitProvider from "react-bootstrap-table2-toolkit";
import BootstrapTable from "react-bootstrap-table-next";
import PaginationFactory from "react-bootstrap-table2-paginator";
import axios from "axios";
import validateErrorResponse from "../../../../../utility/HttpResponseValidator";
import preventEnterEvent from "../../../../../utility/KeyboardUtility";
import {faCheckCircle} from "@fortawesome/free-solid-svg-icons";
import {FontAwesomeIcon} from "@fortawesome/react-fontawesome";
import ForwardHostHint from "../../../utility/ForwardHostHint";


class UpdateEndpointModal extends PureComponent {

    constructor(props) {
        super(props);
        this.onUpdateEndpointClick = this.onUpdateEndpointClick.bind(this);
        this.setUpdateForwardedEndpoint = this.setUpdateForwardedEndpoint.bind(this);

        this.updateColumns = [{
            dataField: 'id',
            text: 'id',
            hidden: true
        }, {
            dataField: 'name',
            text: 'Name',
            sort: true
        }];

        this.defaultSort = [{
            dataField: 'name',
            order: 'asc'
        }];

        this.state = {
            updateForwardedEndpoint: "",
        }

    }

    setUpdateForwardedEndpoint(forwardedEndpoint) {
        this.setState({ forwardedEndpoint: forwardedEndpoint });
    }

    onUpdateEndpointClick() {
        let protoServiceIds = this.props.selectedProtoServices.map(protoService => protoService.id);
        axios
            .put(process.env.PUBLIC_URL + "/api/rest/grpc/project/" + this.props.projectId + "/service/endpoint/forwarded", {
                projectId: this.props.projectId,
                protoServiceIds: protoServiceIds,
                forwardedEndpoint: this.state.forwardedEndpoint
            })
            .then(response => {
                this.props.getProject();
            })
            .catch(error => {
                validateErrorResponse(error)
            });
    }

    render() {
        return (
            <div className="modal fade" id="updateEndpointModal" tabIndex="-1" role="dialog"
                 aria-labelledby="updateEndpointModalLabel" aria-hidden="true">
                <div className="modal-dialog modal-dialog-centered modal-lg" role="document">
                    <div className="modal-content">
                        <div className="modal-header">
                            <h5 className="modal-title" id="updateEndpointModalLabel">Update endpoint?</h5>
                            <button type="button" className="close" data-dismiss="modal" aria-label="Close">
                                <span aria-hidden="true">&times;</span>
                            </button>
                        </div>
                        <div className="modal-body">
                            <p>Do you want to update the forwarded endpoint of all methods of the following services?</p>
                            <div className="table-result">
                                <ToolkitProvider bootstrap4
                                                 columns={ this.updateColumns}
                                                 data={ this.props.selectedProtoServices }
                                                 keyField="id">
                                    {
                                        (props) => (
                                            <div>
                                                <BootstrapTable { ...props.baseProps } bootstrap4 data={this.props.selectedProtoServices} columns={this.updateColumns}
                                                                defaultSorted={ this.defaultSort } keyField='id' hover
                                                                striped
                                                                pagination={ PaginationFactory({hideSizePerPage: true}) }/>
                                            </div>
                                        )}
                                </ToolkitProvider>
                            </div>
                            <div className="form-group row">
                                <label className="col-sm-2 col-form-label" htmlFor="updateEndpointForwarded">Endpoint</label>
                                <div className="col-sm-10">
                                    <input className="form-control" type="text" id="updateEndpointForwarded" placeholder="host:port" onChange={event => this.setUpdateForwardedEndpoint(event.target.value)} onKeyDown={preventEnterEvent} />
                                    <small className="form-text text-muted">The address of a real gRPC server as <code>host:port</code> (plain text), or <code>grpcs://host:port</code> for TLS.</small>
                                    <ForwardHostHint endpoint={this.state.forwardedEndpoint}/>
                                </div>
                            </div>
                        </div>
                        <div className="modal-footer">
                            <button className="btn btn-primary" data-dismiss="modal" onClick={this.onUpdateEndpointClick}><FontAwesomeIcon icon={faCheckCircle} className="button-icon"/>Update</button>
                        </div>
                    </div>
                </div>
            </div>
        );
    }
}

export default UpdateEndpointModal;