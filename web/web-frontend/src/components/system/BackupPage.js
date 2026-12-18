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

const API = process.env.PUBLIC_URL + "/api/rest/core/backup";
const ACTIONS = {ADD: "Will be added", REPLACE: "Will be replaced", SAME: "The same, left as it is"};

function parts(count) {
    return count === 1 ? "1 part" : count + " parts";
}

function size(bytes) {
    return bytes > 1024 * 1024 ? (bytes / 1024 / 1024).toFixed(1) + " MB" : Math.max(1, Math.round(bytes / 1024)) + " KB";
}

function message(error, otherwise) {
    const data = error.response && error.response.data;
    return (data && data.message) || otherwise;
}

/**
 * Backup and restore, for administrators: download a backup of everything, see the scheduled
 * backup, and restore everything or chosen projects from a backup file.
 */
class BackupPage extends PureComponent {

    constructor(props) {
        super(props);
        this.state = {info: null, working: false, error: null, done: null, plan: null, chosen: {}, confirm: null, withUsers: true};
        this.onDownload = this.onDownload.bind(this);
        this.onFile = this.onFile.bind(this);
        this.onRestore = this.onRestore.bind(this);
    }

    componentDidMount() {
        this.load();
    }

    load() {
        axios.get(API).then(response => this.setState({info: response.data})).catch(() => {
        });
    }

    onDownload() {
        this.setState({working: true, error: null, done: null});
        axios
            .post(API + "/download", null, {responseType: "blob", params: {users: this.state.withUsers}})
            .then(response => {
                const disposition = response.headers["content-disposition"] || "";
                const match = /filename="([^"]+)"/.exec(disposition);
                const link = document.createElement("a");
                link.href = window.URL.createObjectURL(response.data);
                link.download = match ? match[1] : "castlemock-backup.zip";
                document.body.appendChild(link);
                link.click();
                link.remove();
                const leftOut = parseInt(response.headers["x-castlemock-left-out"] || "0", 10);
                this.setState({working: false, done: "The backup " + link.download + " was downloaded (" + size(response.data.size) + ")"
                        + (leftOut > 0 ? ". " + parts(leftOut) + " could not be read and " + (leftOut === 1 ? "is" : "are") + " not in it, listed below and in its backup.json" : "")});
                axios.get(API).then(info => this.setState({info: info.data})).catch(() => {
                });
            })
            .catch(() => this.setState({working: false, error: "The backup could not be made"}));
    }

    onFile(event) {
        const file = event.target.files[0];
        if (!file) {
            return;
        }
        const form = new FormData();
        form.append("file", file);
        // So that choosing the same file again reads it again
        event.target.value = "";
        this.setState({working: true, error: null, done: null, plan: null, chosen: {}, confirm: null});
        axios
            .post(API + "/plan", form)
            .then(response => this.setState({working: false, plan: response.data, fileName: file.name}))
            .catch(error => this.setState({working: false, error: message(error, "The file could not be read")}));
    }

    onRestore() {
        const everything = this.state.confirm === "everything";
        const projects = Object.keys(this.state.chosen).filter(key => this.state.chosen[key]);
        this.setState({working: true, error: null, done: null, confirm: null});
        axios
            .post(API + "/restore", {token: this.state.plan.token, everything: everything, projects: projects})
            .then(response => {
                const restored = response.data;
                this.setState({working: false, plan: null, chosen: {},
                    done: restored.message + (restored.before ? ". The state before the restore is in " + restored.before : "")});
                this.load();
            })
            .catch(error => this.setState({working: false, error: message(error, "The restore failed")}));
    }

    count(lines, action) {
        return lines.filter(line => line.action === action).length;
    }

    summary(lines) {
        return this.count(lines, "ADD") + " added, " + this.count(lines, "REPLACE") + " replaced, " + this.count(lines, "SAME") + " left as they are";
    }

    renderPlan() {
        const plan = this.state.plan;
        const chosen = Object.keys(this.state.chosen).filter(key => this.state.chosen[key]);
        return (
            <div id="backupPlan">
                <p id="backupPlanTitle">The file <strong>{this.state.fileName}</strong> is a backup of {new Date(plan.created).toLocaleString()} by {plan.createdBy}, made with the version {plan.version}. Nothing was changed yet.</p>
                {plan.leftOut && plan.leftOut.length > 0 && <div className="alert alert-warning" role="alert" id="backupPlanLeftOut">
                    When this backup was made, {parts(plan.leftOut.length)} could not be read and {plan.leftOut.length === 1 ? "is" : "are"} not in it:
                    <ul className="mb-0">{plan.leftOut.map((line, index) => <li key={index}>{line}</li>)}</ul>
                </div>}
                <p id="backupPlanSummary">Restoring everything: projects {this.summary(plan.projects)}; users {this.summary(plan.users)}; settings {this.summary(plan.settings)}. Nothing that is not in the file is deleted.</p>
                <div className="panel panel-primary table-panel">
                    <div className="table-result">
                        <table className="table table-hover" id="backupPlanTable">
                            <thead>
                            <tr><th/><th>Type</th><th>Project</th><th>What a restore does</th></tr>
                            </thead>
                            <tbody>
                            {plan.projects.map(line => {
                                const key = line.type + "/" + line.id;
                                return (
                                    <tr key={key} className={line.action === "REPLACE" ? "table-warning" : ""}>
                                        <td><input type="checkbox" disabled={line.action === "SAME"} checked={!!this.state.chosen[key]}
                                                   onChange={event => this.setState({chosen: {...this.state.chosen, [key]: event.target.checked}})}/></td>
                                        <td>{kindLabel(line.type)}</td>
                                        <td>{line.name}</td>
                                        <td>{ACTIONS[line.action]}</td>
                                    </tr>
                                );
                            })}
                            {plan.projects.length === 0 && <tr><td colSpan="4" className="text-muted">There is no project in the file.</td></tr>}
                            </tbody>
                        </table>
                    </div>
                </div>
                {(plan.users.length > 0 || plan.settings.length > 0) &&
                    <p id="backupPlanOther">With <em>Restore everything</em> also:{" "}
                        {plan.users.concat(plan.settings).filter(line => line.action !== "SAME")
                            .map(line => (line.type === "user" ? "user " : "setting ") + line.name + " (" + (line.action === "ADD" ? "added" : "replaced") + ")").join(", ")
                            || "no user or setting differs from the file"}.</p>}
                <button className="btn btn-primary menu-button" id="backupRestoreChosen" disabled={chosen.length === 0 || this.state.working}
                        onClick={() => this.setState({confirm: "chosen"})}>Restore the {chosen.length} chosen projects</button>
                <button className="btn btn-danger menu-button" id="backupRestoreAll" disabled={this.state.working}
                        onClick={() => this.setState({confirm: "everything"})}>Restore everything</button>
                {this.state.confirm &&
                    <div className="alert alert-warning backup-confirm" role="alert" id="backupConfirm">
                        {this.state.confirm === "everything"
                            ? "Everything in the file is written over what is here now: " + this.summary(plan.projects) + " projects, and the users and settings above. A backup of the current state is written first, so that this can be undone."
                            : "The " + chosen.length + " chosen projects are written as they are in the file. A project that is here already is replaced with everything in it."}
                        {" "}
                        <button className="btn btn-sm btn-danger" id="backupConfirmYes" onClick={this.onRestore}>Yes, restore</button>{" "}
                        <button className="btn btn-sm btn-secondary" onClick={() => this.setState({confirm: null})}>Cancel</button>
                    </div>}
            </div>
        );
    }

    render() {
        const info = this.state.info;
        return (
            <div>
                <section>
                    <div className="navigation">
                        <nav aria-label="breadcrumb">
                            <ol className="breadcrumb breadcrumb-custom">
                                <li className="breadcrumb-item"><Link to={"/web/system"}>System</Link></li>
                                <li className="breadcrumb-item">Backup and restore</li>
                            </ol>
                        </nav>
                    </div>
                    <div className="content-top">
                        <div className="title">
                            <h1>Backup and restore</h1>
                        </div>
                    </div>
                    <div className="content-summary">
                        {this.state.error && <div className="alert alert-danger" role="alert" id="backupError">{this.state.error}</div>}
                        {this.state.done && <div className="alert alert-success" role="alert" id="backupDone">{this.state.done}</div>}
                        <h2>Backup</h2>
                        <p>One file with every project, the users and the settings. The projects in it are in the format of an exported project.</p>
                        <div className="alert alert-warning" role="alert" id="backupHashes">
                            A backup with the users holds their password hashes. Keep such a file where only the administrators can read it, and leave the users out of a file that is passed on.
                        </div>
                        <div className="form-check mb-2">
                            <input className="form-check-input" type="checkbox" id="backupWithUsers" checked={this.state.withUsers}
                                   onChange={event => this.setState({withUsers: event.target.checked})}/>
                            <label className="form-check-label" htmlFor="backupWithUsers">Include the users (with their password hashes)</label>
                        </div>
                        <button className="btn btn-success menu-button" id="backupDownload" onClick={this.onDownload} disabled={this.state.working}>Download a backup</button>
                        {info && <p id="backupSchedule" className="backup-schedule">
                            {info.scheduled
                                ? "A backup is written to " + info.folder + " every " + info.hours + " hours, the latest " + info.keep + " are kept. "
                                + (info.users === false ? "The users are left out (CASTLEMOCK_BACKUP_USERS=false). " : "They hold the users with their password hashes. ")
                                + (info.last ? "The last one: " + info.last.name + ", " + new Date(info.last.at).toLocaleString() + ", " + size(info.last.size) + " (" + info.stored + " kept)." : "None was written yet.")
                                : "No scheduled backup: it is switched on with the setting CASTLEMOCK_BACKUP_FOLDER."}
                            {info.lastError && <span className="text-danger"> The last one failed: {info.lastError}</span>}
                        </p>}
                        {info && info.leftOut && info.leftOut.length > 0 && <div className="alert alert-warning" role="alert" id="backupLeftOut">
                            The last backup could not read {parts(info.leftOut.length)} and left {info.leftOut.length === 1 ? "it" : "them"} out (also named in its backup.json):
                            <ul className="mb-0">{info.leftOut.map((line, index) => <li key={index}>{line}</li>)}</ul>
                        </div>}
                        {info && info.scheduled && <button className="btn btn-primary menu-button" id="backupRun" disabled={this.state.working}
                                onClick={() => axios.post(API + "/run").then(response => this.setState({info: response.data, done: "A backup was written to " + response.data.folder}))
                                    .catch(error => this.setState({error: message(error, "The backup could not be written")}))}>Write one to the folder now</button>}
                        <h2>Restore</h2>
                        <p>Choose a backup file. The page then shows what a restore would add, replace or leave as it is, and nothing is changed before you confirm.</p>
                        <input type="file" id="backupFile" accept=".zip" onChange={this.onFile} disabled={this.state.working}/>
                        {this.state.working && <p className="text-muted">Working…</p>}
                    </div>
                    {this.state.plan && <div className="content-summary">{this.renderPlan()}</div>}
                </section>
            </div>
        );
    }
}

export default BackupPage;
