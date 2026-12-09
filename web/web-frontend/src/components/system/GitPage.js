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
import {Link} from "react-router-dom";
import axios from "axios";
import kindLabel from "../../utility/ProjectKind";

const API = process.env.PUBLIC_URL + "/api/rest/core/git";

function time(at) {
    return at ? new Date(at).toLocaleString() : "never";
}

/**
 * The copy of the projects in a git repository, for administrators: where it is written, the
 * last commit, what waits to be written or pushed, and a full write at once.
 */
class GitPage extends PureComponent {

    constructor(props) {
        super(props);
        this.state = {status: null, projects: [], working: false, error: null, done: null};
        this.onWrite = this.onWrite.bind(this);
        this.onManage = this.onManage.bind(this);
    }

    componentDidMount() {
        axios.get(API).then(response => this.setState({status: response.data})).catch(() => {
        });
        axios.get(process.env.PUBLIC_URL + "/api/rest/core/project").then(response => this.setState({projects: response.data || []})).catch(() => {
        });
    }

    onManage(kind, projectId, managed) {
        this.setState({working: true, error: null, done: null});
        axios
            .put(API + "/managed", {kind: kind, projectId: projectId, managed: managed})
            .then(response => this.setState({
                working: false, status: response.data,
                done: managed ? "The project is managed in git from now on: it is loaded from the branch and not changed on its pages"
                    : "The project is not managed in git any more: it is changed on its pages and written to git again"
            }))
            .catch(error => {
                const data = error.response && error.response.data;
                this.setState({working: false, error: (data && data.message) || "The mark could not be changed"});
            });
    }

    onWrite() {
        this.setState({working: true, error: null, done: null});
        axios
            .post(API + "/write")
            .then(response => this.setState({
                working: false, status: response.data,
                done: response.data.lastError ? null : "Every project is in the repository as Castle Mock has it"
            }))
            .catch(error => {
                const data = error.response && error.response.data;
                this.setState({working: false, error: (data && data.message) || "The projects could not be written"});
            });
    }

    render() {
        const status = this.state.status;
        return (
            <div>
                <section>
                    <div className="navigation">
                        <nav aria-label="breadcrumb">
                            <ol className="breadcrumb breadcrumb-custom">
                                <li className="breadcrumb-item"><Link to={"/web/system"}>System</Link></li>
                                <li className="breadcrumb-item">Projects in git</li>
                            </ol>
                        </nav>
                    </div>
                    <div className="content-top">
                        <div className="title">
                            <h1>Projects in git</h1>
                        </div>
                    </div>
                    <div className="content-summary">
                        {this.state.error && <div className="alert alert-danger" role="alert" id="gitError">{this.state.error}</div>}
                        {this.state.done && <div className="alert alert-success" role="alert" id="gitDone">{this.state.done}</div>}
                        <p>Castle Mock can write a copy of every project to a git repository: one folder per project, one file per operation or method with its settings, and the body of every mock response as a file of its own. Every change of a project is a commit with the user who made it as the author. For the projects that are not managed in git the copy is only written: nothing is loaded from the repository, and the pages work as before.</p>
                        {status && !status.enabled &&
                            <p id="gitOff">No repository is set. It is switched on with the settings <code>CASTLEMOCK_GIT_URL</code>, <code>CASTLEMOCK_GIT_BRANCH</code> and <code>CASTLEMOCK_GIT_TOKEN</code>.</p>}
                        {status && status.enabled &&
                            <dl className="row" id="gitStatus">
                                <dt className="col-sm-3">Repository</dt>
                                <dd className="col-sm-9" id="gitUrl">{status.url}</dd>
                                <dt className="col-sm-3">Branch</dt>
                                <dd className="col-sm-9" id="gitBranch">{status.branch}</dd>
                                <dt className="col-sm-3">Objects written</dt>
                                <dd className="col-sm-9" id="gitObjects">{status.objects}</dd>
                                <dt className="col-sm-3">Last commit</dt>
                                <dd className="col-sm-9" id="gitLastCommit">{status.lastCommit
                                    ? status.lastCommit + " · " + time(status.lastCommitAt) + " · " + status.lastCommitMessage : "none yet"}</dd>
                                <dt className="col-sm-3">Last push</dt>
                                <dd className="col-sm-9" id="gitLastPush">{time(status.lastPushAt)}</dd>
                                <dt className="col-sm-3">Waiting</dt>
                                <dd className="col-sm-9" id="gitWaiting">{status.pending} changes to be written, {status.unpushed} commits to be pushed</dd>
                                {status.lastError && <dt className="col-sm-3">Last error</dt>}
                                {status.lastError && <dd className="col-sm-9 text-danger" id="gitLastError">{status.lastError}. The changes are kept and written again every five minutes.</dd>}
                            </dl>}
                        {status && status.enabled &&
                            <button className="btn btn-primary menu-button" id="gitWrite" onClick={this.onWrite} disabled={this.state.working}>Write every project now</button>}
                        {this.state.working && <p className="text-muted">Working…</p>}
                    </div>
                </section>
                {status && status.enabled && <section id="gitManaged">
                    <div className="content-top">
                        <h2>Projects managed in git</h2>
                    </div>
                    <div className="content-summary">
                        <p>A project that is managed in git is loaded from the branch: a change merged there is loaded into Castle Mock within {status.pollSeconds} seconds, and the pages of the project say that it is changed in the repository and do not change it. A change that cannot be loaded (a file that cannot be read, a missing file, an id that is used twice) is refused with the reason, and the project stays as it was. When a project is marked, Castle Mock writes it once more as it has it.</p>
                        <table className="table table-striped table-hover table-sm">
                            <thead>
                            <tr>
                                <th>Project</th>
                                <th>Type</th>
                                <th>Folder</th>
                                <th>Last change loaded</th>
                                <th>Managed in git</th>
                            </tr>
                            </thead>
                            <tbody>
                            {this.state.projects.map(project => {
                                const kind = (project.type || "").toLowerCase();
                                const managed = (status.managed || []).find(one => one.kind === kind && one.projectId === project.id);
                                return (
                                    <tr key={kind + "/" + project.id} id={"gitProject-" + project.id}>
                                        <td>{project.name}</td>
                                        <td>{kindLabel(kind)}</td>
                                        <td>{managed && managed.folder ? <code>{managed.folder}</code> : ""}</td>
                                        <td>
                                            {managed && managed.loadedCommit && <span>{managed.loadedCommit} · {time(managed.loadedAt)}</span>}
                                            {managed && managed.refused && <div className="text-danger gitRefused">Refused (commit {managed.refusedCommit || "?"}, {time(managed.refusedAt)}): {managed.refused}</div>}
                                        </td>
                                        <td>
                                            <input type="checkbox" className="form-check-input gitManage" checked={!!managed}
                                                   disabled={this.state.working}
                                                   aria-label={"Managed in git: " + project.name}
                                                   onChange={() => this.onManage(kind, project.id, !managed)}/>
                                        </td>
                                    </tr>
                                );
                            })}
                            </tbody>
                        </table>
                    </div>
                </section>}
            </div>
        );
    }
}

export default GitPage;
