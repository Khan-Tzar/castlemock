/*
 Copyright 2021 Karl Dahlgren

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
import {faCheckCircle} from "@fortawesome/free-solid-svg-icons";
import {FontAwesomeIcon} from "@fortawesome/react-fontawesome";

class UpdateProtoServiceModal extends PureComponent {

    constructor(props) {
        super(props);
        this.onUriChange = this.onUriChange.bind(this);
        this.onUpdateProtoServiceClick = this.onUpdateProtoServiceClick.bind(this);
        this.getProtoService = this.getProtoService.bind(this);
        this.state = {
            updateProtoService: {}
        };

        this.getProtoService(props.projectId, props.protoServiceId)
    }

    getProtoService(projectId, protoServiceId) {
        axios
            .get(process.env.PUBLIC_URL + "/api/rest/grpc/project/" + projectId + "/service/" + protoServiceId)
            .then(response => {
                this.setState({
                    updateProtoService: {
                        uri: response.data.uri
                    }
                });
            })
            .catch(error => {
                validateErrorResponse(error)
            });
    }

    onUriChange(uri){
        this.setState({ updateProtoService: {
                ...this.state.updateProtoService,
                uri: uri
            }
        });
    }

    onUpdateProtoServiceClick(){
        axios
            .put(process.env.PUBLIC_URL + "/api/rest/grpc/project/" + this.props.projectId + "/service/" +
                this.props.protoServiceId, this.state.updateProtoService)
            .then(response => {
                this.props.getProtoService();
            })
            .catch(error => {
                validateErrorResponse(error)
            });
    }

    render() {
        return (
            <div className="modal fade" id="updateProtoServiceModal" tabIndex="-1" role="dialog"
                 aria-labelledby="updateProtoServiceModalLabel" aria-hidden="true">
                <div className="modal-dialog modal-dialog-centered modal-lg" role="document">
                    <div className="modal-content">
                        <div className="modal-header">
                            <h5 className="modal-title" id="updateProtoServiceModalLabel">Update service</h5>
                            <button type="button" className="close" data-dismiss="modal" aria-label="Close">
                                <span aria-hidden="true">&times;</span>
                            </button>
                        </div>
                        <div className="modal-body">
                            <div className="form-group row">
                                <label className="col-sm-3 col-form-label" htmlFor="updateServiceUri">Full name</label>
                                <div className="col-sm-9">
                                    <input className="form-control" type="text" id="updateServiceUri"
                                           defaultValue={this.state.updateProtoService.uri}
                                           onChange={event => this.onUriChange(event.target.value)} onKeyDown={preventEnterEvent}/>
                                    <small className="form-text text-muted">The name by which the service is called, with its package: <code>package.Service</code>.
                                        It comes from the .proto files. Change it only when the files name the service differently now.</small>
                                </div>
                            </div>

                        </div>
                        <div className="modal-footer">
                            <button className="btn btn-success" data-dismiss="modal" onClick={this.onUpdateProtoServiceClick}><FontAwesomeIcon icon={faCheckCircle} className="button-icon"/>Update</button>
                        </div>
                    </div>
                </div>
            </div>
        );
    }
}

export default UpdateProtoServiceModal;