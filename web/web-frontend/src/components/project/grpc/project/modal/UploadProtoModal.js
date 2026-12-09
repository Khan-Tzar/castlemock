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
import {faCloudUploadAlt} from "@fortawesome/free-solid-svg-icons";
import {FontAwesomeIcon} from "@fortawesome/react-fontawesome";
import DefinitionDifference from "../../../utility/DefinitionDifference";

class UploadProtoModal extends PureComponent {

    constructor(props){
        super(props);
        this.setFiles = this.setFiles.bind(this);
        this.uploadProto = this.uploadProto.bind(this);
        this.setGenerateResponse = this.setGenerateResponse.bind(this);

        this.state = {
            selectedFiles: [],
            generateResponse: true
        }
    }

    setGenerateResponse(event) {
        this.setState({
            generateResponse: event.target.checked
        });
    }

    setFiles(event) {
        this.setState({
            selectedFiles: Array.from(event.target.files || [])
        });
    }

    uploadProto(){
        let data = new FormData();
        this.state.selectedFiles.forEach(file => data.append('file', file));
        data.append('generateResponse', this.state.generateResponse);
        axios
            .post(process.env.PUBLIC_URL + "/api/rest/grpc/project/" + this.props.projectId + "/proto/file", data, {})
            .then(response => {
                this.props.getProject();
            })
            .catch(error => {
                if (error.response && error.response.status === 400 && error.response.data && error.response.data.message) {
                    // The reason comes from the server: a file cannot be read, an import is missing ...
                    window.alert(error.response.data.message);
                    return;
                }
                validateErrorResponse(error)
            });
    }

    render() {
        return (
            <div className="modal fade" id="uploadProtoModal" tabIndex="-1" role="dialog"
                 aria-labelledby="uploadProtoModalLabel" aria-hidden="true">
                <div className="modal-dialog modal-dialog-centered modal-lg" role="document">
                    <div className="modal-content">
                        <div className="modal-header">
                            <h5 className="modal-title" id="uploadProtoModalLabel">Upload .proto files</h5>
                            <button type="button" className="close" data-dismiss="modal" aria-label="Close">
                                <span aria-hidden="true">&times;</span>
                            </button>
                        </div>
                        <div className="modal-body">
                            <div>
                                <div className="form-group row">
                                    <div className="input-group mb-3">
                                        <div className="custom-file">
                                            <input type="file" className="custom-file-input" id="uploadProtoFile" accept=".proto,.zip" multiple onChange={this.setFiles}/>
                                            <label className="custom-file-label" htmlFor="uploadProtoFile">{this.state.selectedFiles.map(file => file.name).join(", ")}</label>
                                        </div>
                                    </div>
                                    <small className="form-text text-muted" id="uploadProtoHint">One or more .proto files, or one zip archive with the .proto files in their folders.
                                        Choose a zip archive when the files import each other by a path with folders, like <code>shop/v1/order.proto</code>.</small>
                                </div>
                                <div className="form-group row">
                                    <label className="col-sm-5 col-form-label" htmlFor="uploadProtoGenerateResponse">Generate a response for each method</label>
                                    <div className="col-sm-5">
                                        <input type="checkbox" id="uploadProtoGenerateResponse" checked={this.state.generateResponse} onChange={this.setGenerateResponse}/>
                                    </div>
                                </div>
                                <DefinitionDifference files={this.state.selectedFiles} things="methods" name="set of .proto files"
                                                      url={process.env.PUBLIC_URL + "/api/rest/grpc/project/" + this.props.projectId + "/definition/compare"}/>
                                <div className="upload-modal-button">
                                    <button className="btn btn-success" data-dismiss="modal" id="uploadProtoButton"
                                            disabled={this.state.selectedFiles.length === 0}
                                            onClick={this.uploadProto}><FontAwesomeIcon icon={faCloudUploadAlt} className="button-icon"/>Upload</button>
                                </div>
                            </div>
                        </div>
                    </div>
                </div>
            </div>
        );
    }
}

export default UploadProtoModal;
