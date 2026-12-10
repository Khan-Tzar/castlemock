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
import axios from "axios";
import {Link} from "react-router-dom";
import validateErrorResponse from "../../utility/HttpResponseValidator";
import kindLabel from "../../utility/ProjectKind";

class System extends PureComponent {

    constructor(props) {
        super(props);

        this.state = {
            system: {},
            contactName: "",
            contactEmail: "",
            contactSaved: false,
            contactError: "",
            whatsNewNote: "",
            whatsNewNoteSaved: false,
            whatsNewNoteError: ""
        };
        this.onSaveWhatsNewNoteClick = this.onSaveWhatsNewNoteClick.bind(this);
        this.onSaveContactClick = this.onSaveContactClick.bind(this);

        this.getSystem();
        this.getContact();
        this.getWhatsNewNote();
        this.getUsage();
        this.getUnused(90);
    }

    getUnused(days) {
        axios
            .get(process.env.PUBLIC_URL + "/api/rest/core/usage/unused", {params: {days: days}})
            .then(response => {
                this.setState({unused: response.data, unusedDays: days});
            })
            .catch(() => {
                // The page works without this list
            });
    }

    getUsage() {
        axios
            .get(process.env.PUBLIC_URL + "/api/rest/core/mock/usage")
            .then(response => {
                this.setState({usage: response.data});
            })
            .catch(() => {
                // The page works without these numbers
            });
    }

    getContact() {
        axios
            .get(process.env.PUBLIC_URL + "/api/rest/core/contact")
            .then(response => {
                this.setState({
                    contactName: response.data.name || "",
                    contactEmail: response.data.email || ""
                });
            })
            .catch(error => {
                validateErrorResponse(error)
            });
    }

    onSaveContactClick() {
        axios
            .put(process.env.PUBLIC_URL + "/api/rest/core/contact", {
                name: this.state.contactName,
                email: this.state.contactEmail
            })
            .then(response => {
                this.setState({
                    contactName: response.data.name || "",
                    contactEmail: response.data.email || "",
                    contactSaved: true,
                    contactError: ""
                });
            })
            .catch(error => {
                if (error.response && error.response.status === 400 && error.response.data && error.response.data.message) {
                    this.setState({contactSaved: false, contactError: error.response.data.message});
                    return;
                }
                validateErrorResponse(error)
            });
    }

    getWhatsNewNote() {
        axios
            .get(process.env.PUBLIC_URL + "/api/rest/core/whatsnew")
            .then(response => this.setState({whatsNewNote: response.data.note || ""}))
            .catch(() => {
                // The page works without the note
            });
    }

    onSaveWhatsNewNoteClick() {
        axios
            .put(process.env.PUBLIC_URL + "/api/rest/core/whatsnew/note", {note: this.state.whatsNewNote})
            .then(response => this.setState({whatsNewNote: response.data.note || "", whatsNewNoteSaved: true, whatsNewNoteError: ""}))
            .catch(error => {
                const data = error.response && error.response.data;
                this.setState({whatsNewNoteSaved: false, whatsNewNoteError: (data && data.message) || "The note was not saved"});
            });
    }

    getSystem() {
        axios
            .get(process.env.PUBLIC_URL + "/api/rest/core/system")
            .then(response => {
                this.setState({
                    system: response.data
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
                    </div>
                    <div className="content-top">
                        <div className="title">
                            <h1>System</h1>
                        </div>
                    </div>
                    <div className="content-summary">
                        <dl className="row">
                            <dt className="col-sm-2 content-title">OS</dt>
                            <dd className="col-sm-9">{this.state.system.operatingSystemName}</dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-2 content-title">Java version</dt>
                            <dd className="col-sm-9">{this.state.system.javaVersion}</dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-2 content-title">Java vendor</dt>
                            <dd className="col-sm-9">{this.state.system.javaVendor}</dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-2 content-title">Server info</dt>
                            <dd className="col-sm-9">{this.state.system.tomcatInfo}</dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-2 content-title">Server built</dt>
                            <dd className="col-sm-9">{this.state.system.tomcatBuilt}</dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-2 content-title">Server version</dt>
                            <dd className="col-sm-9">{this.state.system.tomcatVersion}</dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-2 content-title">Total memory</dt>
                            <dd className="col-sm-9">{this.state.system.totalMemory} MB</dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-2 content-title">Max memory</dt>
                            <dd className="col-sm-9">{this.state.system.maxMemory} MB</dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-2 content-title">Free memory</dt>
                            <dd className="col-sm-9">{this.state.system.freeMemory} MB</dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-2 content-title">Available processors</dt>
                            <dd className="col-sm-9">{this.state.system.availableProcessors}</dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-2 content-title">Home directory</dt>
                            <dd className="col-sm-9">{this.state.system.castleMockHomeDirectory}</dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-2 content-title">About</dt>
                            <dd className="col-sm-9" id="systemAbout">The source code of this version is at{" "}
                                <a href="https://github.com/Khan-Tzar/castlemock" target="_blank" rel="noopener noreferrer">github.com/Khan-Tzar/castlemock</a>,
                                a continuation of the open source project{" "}
                                <a href="https://github.com/castlemock/castlemock" target="_blank" rel="noopener noreferrer">castlemock/castlemock</a>.
                                The help for the users is on the page <Link id="systemHelpLink" to={"/web/help"}>Help</Link> and needs no internet.</dd>
                        </dl>
                    </div>
                    <div className="content-top">
                        <div className="title">
                            <h2>History of the changes</h2>
                        </div>
                    </div>
                    <div className="content-summary">
                        <p>Every change of a project is recorded with the user, the time and the values before and after.{" "}
                            <Link id="historyLink" to={"/web/history"}>Open the latest changes of all projects</Link></p>
                    </div>
                    <div className="content-top">
                        <div className="title">
                            <h2>Backup and restore</h2>
                        </div>
                    </div>
                    <div className="content-summary">
                        <p>A backup of every project, the users and the settings as one file, and the restore of everything or of chosen projects from such a file.{" "}
                            <Link id="backupLink" to={"/web/backup"}>Open backup and restore</Link></p>
                    </div>
                    <div className="content-top">
                        <div className="title">
                            <h2>Projects in git</h2>
                        </div>
                    </div>
                    <div className="content-summary">
                        <p>A copy of every project as files in a git repository, with every change as a commit of the user who made it.{" "}
                            <Link id="gitLink" to={"/web/git"}>Open projects in git</Link></p>
                    </div>
                    <div className="content-top">
                        <div className="title">
                            <h2>Owner teams of the projects</h2>
                        </div>
                    </div>
                    <div className="content-summary">
                        <p>A project can have an owner team, and the owner team can decide that only it changes the project.{" "}
                            <Link id="ownersLink" to={"/web/owners"}>Open the projects without an owner team</Link></p>
                    </div>
                    {this.state.usage &&
                        <div>
                            <div className="content-top">
                                <div className="title">
                                    <h2>Response for one test</h2>
                                </div>
                            </div>
                            <div className="content-summary" id="responseChoiceUsage">
                                <p>How the response of a test was chosen since {new Date(this.state.usage.since).toLocaleDateString()}.
                                    All but the last one change nothing for other users; switching a response off changes the answer for everybody.</p>
                                <dl className="row">
                                    <dt className="col-sm-4 content-title">Requests that named their response with the header</dt>
                                    <dd className="col-sm-6" id="usageHeader">{this.state.usage.HEADER}</dd>
                                </dl>
                                <dl className="row">
                                    <dt className="col-sm-4 content-title">Temporary responses that were set up</dt>
                                    <dd className="col-sm-6" id="usageTemporarySet">{this.state.usage.TEMPORARY_SET}</dd>
                                </dl>
                                <dl className="row">
                                    <dt className="col-sm-4 content-title">Calls answered with a temporary response</dt>
                                    <dd className="col-sm-6" id="usageTemporaryAnswer">{this.state.usage.TEMPORARY_ANSWER}</dd>
                                </dl>
                                <dl className="row">
                                    <dt className="col-sm-4 content-title">Responses by test data that were made</dt>
                                    <dd className="col-sm-6" id="usageRuleSet">{this.state.usage.RULE_SET || 0}</dd>
                                </dl>
                                <dl className="row">
                                    <dt className="col-sm-4 content-title">Calls answered by a response by test data</dt>
                                    <dd className="col-sm-6" id="usageRule">{this.state.usage.RULE || 0}</dd>
                                </dl>
                                <dl className="row">
                                    <dt className="col-sm-4 content-title">Mock responses that were switched off</dt>
                                    <dd className="col-sm-6" id="usageSwitchedOff">{this.state.usage.SWITCHED_OFF}</dd>
                                </dl>
                            </div>
                        </div>
                    }
                    {this.state.unused &&
                        <div>
                            <div className="content-top">
                                <div className="title">
                                    <h2>Unused projects</h2>
                                </div>
                            </div>
                            <div className="content-summary" id="unusedProjects">
                                <p>The projects that were not called for the chosen time. Calls are counted since {new Date(this.state.unused.since).toLocaleDateString()}:
                                    a project that shows <em>never</em> was not called since then. Nothing is deleted here.</p>
                                <div className="form-inline mb-2">
                                    <label className="mr-2" htmlFor="unusedDays">No call for</label>
                                    <select id="unusedDays" className="form-control mr-2" value={this.state.unusedDays}
                                            onChange={event => this.getUnused(Number(event.target.value))}>
                                        <option value="30">30 days</option>
                                        <option value="90">90 days</option>
                                        <option value="180">180 days</option>
                                        <option value="365">one year</option>
                                    </select>
                                    <a className="btn btn-outline-secondary" id="unusedDownload"
                                       href={process.env.PUBLIC_URL + "/api/rest/core/usage/unused?format=csv&days=" + this.state.unusedDays}>Download as CSV</a>
                                </div>
                                <table className="table table-sm table-striped" id="unusedTable">
                                    <thead>
                                    <tr><th>Type</th><th>Name</th><th>Last called</th><th>Last change</th></tr>
                                    </thead>
                                    <tbody>
                                    {this.state.unused.projects.map(project => (
                                        <tr key={project.type + project.id}>
                                            <td>{kindLabel(project.type)}</td>
                                            <td><a href={"#/web/" + project.type + "/project/" + project.id}>{project.name}</a></td>
                                            <td>{project.lastCall ? new Date(project.lastCall).toLocaleString() : "never"}</td>
                                            <td>{project.updated ? new Date(project.updated).toLocaleDateString() : ""}</td>
                                        </tr>
                                    ))}
                                    </tbody>
                                </table>
                                <p className="small text-muted mb-0">{this.state.unused.projects.length} projects.</p>
                            </div>
                        </div>
                    }
                    <div className="content-top">
                        <div className="title">
                            <h2>Contact</h2>
                        </div>
                    </div>
                    <div className="content-summary" id="contactSettings">
                        <p>The team that the users ask for an account, a role or help. It is shown at the bottom of every page and on the login page. Both fields can be empty.</p>
                        {this.state.contactError !== "" &&
                            <div className="alert alert-danger" id="contactError">{this.state.contactError}</div>
                        }
                        {this.state.contactSaved &&
                            <div className="alert alert-success" id="contactSaved">The contact is saved. The pages show it after they are loaded again.</div>
                        }
                        <dl className="row">
                            <dt className="col-sm-2 content-title">Team</dt>
                            <dd className="col-sm-6"><input type="text" className="form-control" id="contactName" maxLength="100" placeholder="For example DevOps"
                                                           value={this.state.contactName} onChange={event => this.setState({contactName: event.target.value, contactSaved: false})}/></dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-2 content-title">E-mail</dt>
                            <dd className="col-sm-6"><input type="text" className="form-control" id="contactEmail" maxLength="254" placeholder="For example devops@example.com"
                                                           value={this.state.contactEmail} onChange={event => this.setState({contactEmail: event.target.value, contactSaved: false})}/></dd>
                        </dl>
                        <button className="btn btn-success" id="contactSaveButton" onClick={this.onSaveContactClick}>Save the contact</button>
                    </div>
                    <div className="content-top">
                        <div className="title">
                            <h2>Note in "What's new"</h2>
                        </div>
                    </div>
                    <div className="content-summary" id="whatsNewSettings">
                        <p>After login every user sees once what the new versions bring; the text comes with each version.
                            This note is shown under it, for example who to ask to allow a host for callbacks. It can be empty.
                            A user who has already closed the notice sees the note on the page What's new of the menu.</p>
                        {this.state.whatsNewNoteError !== "" &&
                            <div className="alert alert-danger" id="whatsNewNoteError">{this.state.whatsNewNoteError}</div>
                        }
                        {this.state.whatsNewNoteSaved &&
                            <div className="alert alert-success" id="whatsNewNoteSaved">The note is saved.</div>
                        }
                        <textarea className="form-control mb-2" id="whatsNewNote" rows="4" maxLength="2000"
                                  placeholder="For example: to allow a host for callbacks, write to the DevOps team"
                                  value={this.state.whatsNewNote} onChange={event => this.setState({whatsNewNote: event.target.value, whatsNewNoteSaved: false})}/>
                        <button className="btn btn-success" id="whatsNewNoteSaveButton" onClick={this.onSaveWhatsNewNoteClick}>Save the note</button>
                    </div>
                </section>
            </div>
        )
    }
}


export default System;