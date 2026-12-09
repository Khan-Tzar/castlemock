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
import preventEnterEvent from "../../../../../utility/KeyboardUtility";
import {faCheckCircle} from "@fortawesome/free-solid-svg-icons";
import {FontAwesomeIcon} from "@fortawesome/react-fontawesome";
import {brokerTypeFormatter} from "../../utility/MqFormatter";

const PLACEHOLDERS = {
    ARTEMIS: "tcp://broker.example.com:61616",
    ACTIVEMQ: "tcp://broker.example.com:61616",
    KAFKA: "broker1.example.com:9092,broker2.example.com:9092"
};

/**
 * The connection of the project to its broker. The password is never read back: the field is
 * empty, and left empty it keeps the password that is kept already.
 */
class BrokerModal extends PureComponent {

    constructor(props) {
        super(props);
        this.state = {loaded: null, brokerType: "", brokerUrl: "", brokerUser: "", brokerPassword: "", removePassword: false};
        this.onSaveClick = this.onSaveClick.bind(this);
    }

    static getDerivedStateFromProps(props, state) {
        // The fields follow the project until they are changed here
        const version = [props.project.brokerType, props.project.brokerUrl, props.project.brokerUser].join("|");
        if (version !== state.loaded) {
            return {
                loaded: version,
                brokerType: props.project.brokerType || "",
                brokerUrl: props.project.brokerUrl || "",
                brokerUser: props.project.brokerUser || "",
                brokerPassword: "",
                removePassword: false
            };
        }
        return null;
    }

    onSaveClick() {
        const body = {
            brokerType: this.state.brokerType || null,
            brokerUrl: this.state.brokerUrl,
            brokerUser: this.state.brokerUser
        };
        if (this.state.removePassword) {
            body.brokerPassword = "";
        } else if (this.state.brokerPassword !== "") {
            body.brokerPassword = this.state.brokerPassword;
        }
        axios
            .put(process.env.PUBLIC_URL + "/api/rest/mq/project/" + this.props.projectId + "/broker", body)
            .then(() => {
                this.setState({brokerPassword: "", removePassword: false});
                this.props.getProject();
            })
            .catch(error => validateErrorResponse(error));
    }

    render() {
        const kafka = this.state.brokerType === "KAFKA";
        return (
            <div className="modal fade" id="brokerModal" tabIndex="-1" role="dialog" aria-labelledby="brokerModalLabel" aria-hidden="true">
                <div className="modal-dialog modal-dialog-centered modal-lg" role="document">
                    <div className="modal-content">
                        <div className="modal-header">
                            <h5 className="modal-title" id="brokerModalLabel">Broker</h5>
                            <button type="button" className="close" data-dismiss="modal" aria-label="Close">
                                <span aria-hidden="true">&times;</span>
                            </button>
                        </div>
                        <div className="modal-body">
                            <form autoComplete="off">
                                <div className="form-group row">
                                    <label htmlFor="brokerType" className="col-sm-3 col-form-label">Kind</label>
                                    <div className="col-sm-9">
                                        <select className="form-control" id="brokerType" value={this.state.brokerType}
                                                onChange={event => this.setState({brokerType: event.target.value})}>
                                            <option value="">No broker: the project is not connected</option>
                                            <option value="ARTEMIS">{brokerTypeFormatter("ARTEMIS")}</option>
                                            <option value="ACTIVEMQ">{brokerTypeFormatter("ACTIVEMQ")}</option>
                                            <option value="KAFKA">{brokerTypeFormatter("KAFKA")}</option>
                                        </select>
                                    </div>
                                </div>
                                <div className="form-group row">
                                    <label htmlFor="brokerUrl" className="col-sm-3 col-form-label">{kafka ? "Bootstrap servers" : "Address"}</label>
                                    <div className="col-sm-9">
                                        <input className="form-control" type="text" id="brokerUrl" value={this.state.brokerUrl}
                                               placeholder={PLACEHOLDERS[this.state.brokerType] || ""}
                                               onChange={event => this.setState({brokerUrl: event.target.value})} onKeyDown={preventEnterEvent}/>
                                        {kafka && <small className="text-muted">With <code>ssl://</code> in front the connection is encrypted. With a user the login is
                                            SASL PLAIN; another mechanism is named at the end: <code>?mechanism=SCRAM-SHA-512</code>.</small>}
                                    </div>
                                </div>
                                <div className="form-group row">
                                    <label htmlFor="brokerUser" className="col-sm-3 col-form-label">User</label>
                                    <div className="col-sm-9">
                                        <input className="form-control" type="text" id="brokerUser" value={this.state.brokerUser} autoComplete="off"
                                               onChange={event => this.setState({brokerUser: event.target.value})} onKeyDown={preventEnterEvent}/>
                                    </div>
                                </div>
                                <div className="form-group row">
                                    <label htmlFor="brokerPassword" className="col-sm-3 col-form-label">Password</label>
                                    <div className="col-sm-9">
                                        <input className="form-control" type="password" id="brokerPassword" value={this.state.brokerPassword} autoComplete="new-password"
                                               disabled={this.state.removePassword}
                                               placeholder={this.props.project.brokerPasswordSet ? "A password is kept. Leave empty to keep it" : ""}
                                               onChange={event => this.setState({brokerPassword: event.target.value})} onKeyDown={preventEnterEvent}/>
                                        <small className="text-muted">The password is kept on the server, apart from the project: it is not shown again,
                                            not exported, not copied to git and not written to the log.</small>
                                        {this.props.project.brokerPasswordSet &&
                                            <div className="form-check">
                                                <input className="form-check-input" type="checkbox" id="brokerRemovePassword" checked={this.state.removePassword}
                                                       onChange={event => this.setState({removePassword: event.target.checked, brokerPassword: ""})}/>
                                                <label className="form-check-label" htmlFor="brokerRemovePassword">Take the kept password away</label>
                                            </div>}
                                    </div>
                                </div>
                            </form>
                        </div>
                        <div className="modal-footer">
                            <button className="btn btn-success" id="brokerSave" data-dismiss="modal" onClick={this.onSaveClick}><FontAwesomeIcon icon={faCheckCircle} className="button-icon"/>Save</button>
                        </div>
                    </div>
                </div>
            </div>
        );
    }
}

export default BrokerModal;
