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
import validateErrorResponse from "../../../utility/HttpResponseValidator";

const MODES = {
    OFF: "Off: nothing is checked",
    WARN: "Warn: the request is answered, its event says what did not match",
    REFUSE: "Refuse: a request that does not match is answered with the reason"
};

/**
 * The check of a project against its definition (the WSDL of a SOAP project), on the page of the
 * project: the setting, and whether the definition can be used for the check.
 *
 * A gRPC project has no setting: its .proto files are always needed to answer a call. The page
 * shows whether they can be read, which files they are, and the reason when they cannot.
 */
class DefinitionCheck extends PureComponent {

    constructor(props) {
        super(props);
        this.setMode = this.setMode.bind(this);
        this.download = this.download.bind(this);
        this.remove = this.remove.bind(this);
        this.state = {definition: null};
    }

    componentDidMount() {
        this.load();
    }

    componentDidUpdate(previous) {
        if (previous.version !== this.props.version || previous.projectId !== this.props.projectId) {
            this.load();
        }
    }

    url() {
        return process.env.PUBLIC_URL + "/api/rest/" + this.props.kind + "/project/" + this.props.projectId + "/definition";
    }

    load() {
        axios
            .get(this.url())
            .then(response => this.setState({definition: response.data}))
            .catch(() => {
            });
    }

    setMode(event) {
        axios
            .put(this.url(), {mode: event.target.value})
            .then(response => this.setState({definition: response.data}))
            .catch(error => validateErrorResponse(error));
    }

    download(file) {
        axios
            .get(this.url() + "/file/" + file.id, {responseType: "blob"})
            .then(response => {
                const link = document.createElement("a");
                link.href = window.URL.createObjectURL(response.data);
                link.download = file.name;
                document.body.appendChild(link);
                link.click();
                link.remove();
                window.URL.revokeObjectURL(link.href);
            })
            .catch(error => validateErrorResponse(error));
    }

    remove(file) {
        if (!window.confirm("Delete the kept file " + file.name + "? The applications, resources and mock responses of the project stay as they are. Requests are no longer checked against this file.")) {
            return;
        }
        axios
            .delete(this.url() + "/file/" + file.id)
            .then(response => this.setState({definition: response.data}))
            .catch(error => validateErrorResponse(error));
    }

    renderGrpc(definition) {
        const files = definition.files || [];
        return (
            <div id="definitionCheck">
                <dl className="row">
                    <dt className="col-sm-2 content-title">.proto files</dt>
                    <dd className="col-sm-9">
                        {definition.usable
                            ? <span id="definitionCheckState">The .proto files can be read
                                {" (" + files.length + (files.length === 1 ? " file)" : " files)")}.</span>
                            : <span className="text-danger" id="definitionCheckState" style={{whiteSpace: "pre-line"}}>
                                The .proto files cannot be used, and no method of the project is answered. {definition.reason}
                            </span>}
                        {files.length > 0 &&
                            <ul className="mb-0" id="definitionFiles">
                                {files.map(file => <li key={file}><code>{file}</code></li>)}
                            </ul>}
                    </dd>
                </dl>
            </div>
        );
    }

    render() {
        const definition = this.state.definition;
        if (!definition) {
            return null;
        }
        if (this.props.kind === "grpc") {
            return this.renderGrpc(definition);
        }
        const name = this.props.kind === "soap" ? "WSDL" : "definition";
        return (
            <div id="definitionCheck">
                <dl className="row">
                    <dt className="col-sm-2 content-title">Check against the {name}</dt>
                    <dd className="col-sm-9">
                        <select id="definitionCheckMode" className="form-control definition-check-mode" value={definition.mode}
                                onChange={this.setMode} disabled={this.props.readOnly}>
                            {Object.keys(MODES).map(mode => <option key={mode} value={mode}>{MODES[mode]}</option>)}
                        </select>
                        {definition.usable
                            ? <small className="form-text text-muted" id="definitionCheckState">
                                The {name} can be used for the check{definition.schemas !== undefined
                                    ? " (" + definition.schemas + (definition.schemas === 1 ? " schema)" : " schemas)") : ""}.
                            </small>
                            : <small className={"form-text " + (definition.mode === "OFF" ? "text-muted" : "text-danger")} id="definitionCheckState">
                                {definition.mode === "OFF" ? "A check would not work now. " : "Nothing is checked now. "}{definition.reason}
                            </small>}
                    </dd>
                </dl>
                {definition.files && definition.files.length > 0 && <dl className="row">
                    <dt className="col-sm-2 content-title">Definition files</dt>
                    <dd className="col-sm-9" id="definitionFiles">
                        {definition.files.map(file =>
                            <div key={file.id} className="definition-file">
                                <button type="button" className="btn btn-link definition-file-link" onClick={() => this.download(file)}>{file.name}</button>
                                <span className="text-muted"> {file.type}, kept on {new Date(file.uploaded).toLocaleString()}{file.username ? " by " + file.username : ""}</span>
                                {!this.props.readOnly &&
                                    <button type="button" className="btn btn-link text-danger definition-file-link" onClick={() => this.remove(file)}>Delete</button>}
                            </div>)}
                        <small className="form-text text-muted">An upload of a file with the same name replaces the kept one.</small>
                    </dd>
                </dl>}
            </div>
        );
    }
}

export default DefinitionCheck;
