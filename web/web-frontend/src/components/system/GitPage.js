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
        this.state = {status: null, working: false, error: null, done: null};
        this.onWrite = this.onWrite.bind(this);
    }

    componentDidMount() {
        axios.get(API).then(response => this.setState({status: response.data})).catch(() => {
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
                        <p>Castle Mock can write a copy of every project to a git repository: one folder per project, one file per operation or method with its settings, and the body of every mock response as a file of its own. Every change of a project is a commit with the user who made it as the author. The copy is only written: nothing is loaded from the repository, and the pages work as before.</p>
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
            </div>
        );
    }
}

export default GitPage;
