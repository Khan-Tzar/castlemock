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
import {responsesSwitchedOff} from "../../../utility/MyTestResponse";
import validateErrorResponse from "../../../../../utility/HttpResponseValidator";
import ToolkitProvider from "react-bootstrap-table2-toolkit";
import BootstrapTable from "react-bootstrap-table-next";
import PaginationFactory from "react-bootstrap-table2-paginator";
import {mockResponseStatusFormatter} from "../../utility/SoapFormatter"
import {faCheckCircle} from "@fortawesome/free-solid-svg-icons";
import {FontAwesomeIcon} from "@fortawesome/react-fontawesome";

class UpdateStatusModal extends PureComponent {

    constructor(props) {
        super(props);
        this.setUpdateStatus = this.setUpdateStatus.bind(this);
        this.onUpdateStatusClick = this.onUpdateStatusClick.bind(this);
        this.disablesTheLastEnabled = this.disablesTheLastEnabled.bind(this);

        this.columns = [{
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
            updateStatus: "ENABLED",
            confirmed: false
        };
    }

    setUpdateStatus(status) {
        this.setState({
            updateStatus: status,
            confirmed: false
        });
    }

    // True when the update leaves a mocked operation without an enabled mock response
    disablesTheLastEnabled() {
        const operation = this.props.operation;
        if(this.state.updateStatus !== "DISABLED" || operation == null || operation.status !== "MOCKED"){
            return false;
        }
        const selected = this.props.selectedMockResponses.map(mockResponse => mockResponse.id);
        const enabled = (operation.mockResponses || []).filter(mockResponse => mockResponse.status === "ENABLED");
        return enabled.length > 0 && enabled.every(mockResponse => selected.includes(mockResponse.id));
    }

    onUpdateStatusClick(){
        let mockResponseIds = this.props.selectedMockResponses.map(mockResponse => mockResponse.id);
        axios
            .put(process.env.PUBLIC_URL + "/api/rest/soap/project/" + this.props.projectId + "/port/" +
                this.props.portId + "/operation/" + this.props.operationId + "/mockresponse/status", {
                status: this.state.updateStatus,
                mockResponseIds: mockResponseIds
            })
            .then(response => {
                if (this.state.updateStatus === "DISABLED") {
                    responsesSwitchedOff();
                }
                this.setState({confirmed: false});
                this.props.getOperation();
            })
            .catch(error => {
                validateErrorResponse(error)
            });
    }

    render() {
        return (
            <div className="modal fade" id="updateStatusModal" tabIndex="-1" role="dialog"
                 aria-labelledby="updateStatusModalLabel" aria-hidden="true">
                <div className="modal-dialog modal-dialog-centered modal-lg" role="document">
                    <div className="modal-content">
                        <div className="modal-header">
                            <h5 className="modal-title" id="updateStatusModalLabel">Update status?</h5>
                            <button type="button" className="close" data-dismiss="modal" aria-label="Close">
                                <span aria-hidden="true">&times;</span>
                            </button>
                        </div>
                        <div className="modal-body">
                            <p>Do you want update the status for the following mock responses?</p>
                            <div className="table-result">
                                <ToolkitProvider bootstrap4
                                                 columns={ this.columns}
                                                 data={ this.props.selectedMockResponses }
                                                 keyField="id">
                                    {
                                        (props) => (
                                            <div>
                                                <BootstrapTable { ...props.baseProps } bootstrap4 data={this.props.selectedMockResponses} columns={this.columns}
                                                                defaultSorted={ this.defaultSort } keyField='id' hover
                                                                striped
                                                                pagination={ PaginationFactory({hideSizePerPage: true}) }/>
                                            </div>
                                        )}
                                </ToolkitProvider>
                            </div>
                            <div className="form-group row">
                                <label className="col-sm-2 col-form-label">Status</label>
                                <div className="col-sm-10">
                                    <select id="inputStatus" className="form-control" value={this.state.updateStatus} onChange={event => this.setUpdateStatus(event.target.value)}>
                                        <option value={"ENABLED"}>{mockResponseStatusFormatter("ENABLED")}</option>
                                        <option value={"DISABLED"}>{mockResponseStatusFormatter("DISABLED")}</option>
                                    </select>
                                </div>
                            </div>
                            {this.disablesTheLastEnabled() &&
                                <div className="alert alert-warning" role="alert" id="lastEnabledWarning">
                                    <p>This leaves the operation without an enabled mock response. Every request for it will be answered with a fault.</p>
                                    <div className="form-check">
                                        <input type="checkbox" className="form-check-input" id="confirmLastEnabled" checked={this.state.confirmed}
                                               onChange={event => this.setState({confirmed: event.target.checked})}/>
                                        <label className="form-check-label" htmlFor="confirmLastEnabled">Disable the last enabled mock response</label>
                                    </div>
                                </div>
                            }
                        </div>
                        <div className="modal-footer">
                            <button className="btn btn-primary" data-dismiss="modal" id="updateStatusButton" disabled={this.disablesTheLastEnabled() && !this.state.confirmed} onClick={this.onUpdateStatusClick}><FontAwesomeIcon icon={faCheckCircle} className="button-icon"/>Update</button>
                        </div>
                    </div>
                </div>
            </div>
        );
    }
}

export default UpdateStatusModal;