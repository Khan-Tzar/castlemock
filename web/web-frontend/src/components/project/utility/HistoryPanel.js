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
import validateErrorResponse from "../../../utility/HttpResponseValidator";
import AuthenticationContext from "../../../context/AuthenticationContext";
import {canModify} from "../../../utility/AuthorizeUtility";
import kindLabel from "../../../utility/ProjectKind";

const LEVELS = {
    PROJECT: "project", APPLICATION: "application", RESOURCE: "resource", METHOD: "method",
    MOCKRESPONSE: "mock response", PORT: "port", OPERATION: "operation",
    SERVICE: "service", PROTOFILE: ".proto file", CHANNEL: "channel"
};

const describe = (entry) => {
    if (entry.action === "SWITCHED") {
        return "switched: " + entry.summary;
    }
    return entry.action.toLowerCase();
};

const sameObject = (first, second) => first.kind === second.kind && first.level === second.level && first.objectId === second.objectId;

const PAGE = 50;
const KEPT_MESSAGE = "castlemock.history.message";

/**
 * The history of the changes: of one object, of a project with everything in it, or of all
 * projects. A change is opened to see the object before and after it, two versions of an object
 * are compared, and an earlier version is put back.
 *
 * scope: "object" (kind, level, objectId), "project" (kind, objectId is the project) or "all".
 */
class HistoryPanel extends PureComponent {

    constructor(props) {
        super(props);
        // After a restore the page is loaded again to show the object as it is now: the panel
        // stays open and keeps the line that says what was done
        let kept = "";
        try {
            kept = window.sessionStorage.getItem(KEPT_MESSAGE) || "";
            window.sessionStorage.removeItem(KEPT_MESSAGE);
        } catch (error) {
            kept = "";
        }
        this.state = {
            open: props.scope === "all" || kept !== "",
            loaded: false,
            entries: [],
            days: null,
            whole: false,
            shown: PAGE,
            selected: [],
            detail: null,
            onlyChanged: true,
            message: kept,
            error: "",
            user: "",
            project: "",
            from: "",
            to: ""
        };
        this.load = this.load.bind(this);
        this.onOpenClick = this.onOpenClick.bind(this);
        this.onCompareClick = this.onCompareClick.bind(this);
    }

    componentDidMount() {
        if (this.state.open) {
            this.load();
        }
    }

    componentDidUpdate(previous) {
        if (previous.objectId !== this.props.objectId && this.state.open) {
            this.load();
        }
    }

    onOpenClick() {
        this.setState({open: true}, this.load);
    }

    load() {
        const base = process.env.PUBLIC_URL + "/api/rest/core/history";
        let request;
        if (this.props.scope === "all") {
            const params = new URLSearchParams();
            if (this.state.user !== "") params.append("user", this.state.user);
            if (this.state.project !== "") params.append("project", this.state.project);
            if (this.state.from !== "") params.append("from", String(new Date(this.state.from + "T00:00:00").getTime()));
            if (this.state.to !== "") params.append("to", String(new Date(this.state.to + "T23:59:59").getTime()));
            params.append("limit", "1000");
            request = axios.get(base + "/latest?" + params.toString());
        } else if (!this.props.objectId) {
            return;
        } else if (this.props.scope === "project" && this.state.whole) {
            request = axios.get(base + "/project/" + this.props.kind + "/" + this.props.objectId + "?limit=1000");
        } else {
            request = axios.get(base + "/object/" + this.props.kind + "/" + this.props.level + "/" + this.props.objectId);
        }
        request
            .then(response => this.setState({entries: response.data, loaded: true, selected: [], shown: PAGE}))
            .catch(error => validateErrorResponse(error));
        if (this.state.days === null) {
            axios.get(base + "/settings")
                .then(response => this.setState({days: response.data.days}))
                .catch(() => {});
        }
    }

    onSelect(entry, checked) {
        const selected = this.state.selected.filter(id => id !== entry.id);
        if (checked) {
            selected.push(entry.id);
        }
        this.setState({selected: selected.slice(-2)});
    }

    onViewClick(entry) {
        axios.get(process.env.PUBLIC_URL + "/api/rest/core/history/change/" + entry.id)
            .then(response => this.setState({detail: response.data, onlyChanged: response.data.rows.some(row => row.changed)
                    && entry.action !== "CREATED" && entry.action !== "IMPORTED" && entry.action !== "DELETED"}))
            .catch(error => this.refused(error));
    }

    onCompareClick() {
        axios.get(process.env.PUBLIC_URL + "/api/rest/core/history/compare", {params: {first: this.state.selected[0], second: this.state.selected[1]}})
            .then(response => this.setState({detail: response.data, onlyChanged: true}))
            .catch(error => this.refused(error));
    }

    onRestoreClick(entry) {
        const question = entry.action === "DELETED"
            ? "Restore the deleted " + LEVELS[entry.level] + " \"" + entry.name + "\", with what was deleted together with it?"
            : "Put the " + LEVELS[entry.level] + " \"" + entry.name + "\" back as it was after the change of " + new Date(entry.at).toLocaleString() + "?";
        if (!window.confirm(question)) {
            return;
        }
        axios.post(process.env.PUBLIC_URL + "/api/rest/core/history/change/" + entry.id + "/restore")
            .then(response => {
                this.setState({message: response.data.message, error: "", detail: null});
                this.load();
                if (response.data.objects > 0 && this.props.onRestored) {
                    try {
                        window.sessionStorage.setItem(KEPT_MESSAGE, response.data.message);
                    } catch (error) {
                        // The page is loaded again without the line
                    }
                    this.props.onRestored();
                }
            })
            .catch(error => this.refused(error));
    }

    refused(error) {
        if (error.response && error.response.status === 409 && error.response.data && error.response.data.message) {
            this.setState({error: error.response.data.message, message: ""});
            return;
        }
        validateErrorResponse(error);
    }

    renderDetail(role) {
        const detail = this.state.detail;
        const entry = detail.entry;
        const compare = detail.other !== null && detail.other !== undefined;
        const rows = detail.rows.filter(row => !this.state.onlyChanged || row.changed);
        const value = (text) => text === null || text === undefined
            ? <span className="text-muted">(none)</span>
            : <pre className="history-value">{text}</pre>;
        return (
            <div>
                <div className="modal fade show d-block" id="historyModal" tabIndex="-1" role="dialog">
                    <div className="modal-dialog modal-dialog-centered modal-xl" role="document">
                        <div className="modal-content">
                            <div className="modal-header">
                                <h5 className="modal-title">{compare ? "Two versions of" : "Change of"} the {LEVELS[entry.level]} {entry.name}</h5>
                                <button type="button" className="close" aria-label="Close" onClick={() => this.setState({detail: null})}>
                                    <span aria-hidden="true">&times;</span>
                                </button>
                            </div>
                            <div className="modal-body">
                                {compare
                                    ? <p>Left: after the change of {new Date(detail.other.at).toLocaleString()} by {detail.other.user}.
                                        Right: after the change of {new Date(entry.at).toLocaleString()} by {entry.user}.</p>
                                    : <p><strong>{describe(entry)}</strong> by <strong>{entry.user}</strong> on {new Date(entry.at).toLocaleString()}{entry.path ? " — " + entry.path : ""}</p>
                                }
                                <div className="form-check mb-2">
                                    <input className="form-check-input" type="checkbox" id="historyOnlyChanged" checked={this.state.onlyChanged}
                                           onChange={event => this.setState({onlyChanged: event.target.checked})}/>
                                    <label className="form-check-label" htmlFor="historyOnlyChanged">Only the fields that differ</label>
                                </div>
                                <table className="table table-sm table-bordered history-compare" id="historyCompare">
                                    <thead>
                                    <tr><th style={{width: "16%"}}>Field</th><th style={{width: "42%"}}>{compare ? "Older version" : "Before"}</th><th style={{width: "42%"}}>{compare ? "Newer version" : "After"}</th></tr>
                                    </thead>
                                    <tbody>
                                    {rows.map(row =>
                                        <tr key={row.field} className={row.changed ? "table-warning" : ""}>
                                            <td>{row.field}</td><td>{value(row.before)}</td><td>{value(row.after)}</td>
                                        </tr>
                                    )}
                                    {rows.length === 0 &&
                                        <tr><td colSpan="3" className="text-muted">No field differs.</td></tr>
                                    }
                                    </tbody>
                                </table>
                            </div>
                            <div className="modal-footer">
                                {canModify(role) && !compare &&
                                    <button type="button" className="btn btn-warning" id="historyModalRestore" onClick={() => this.onRestoreClick(entry)}>
                                        {entry.action === "DELETED" ? "Restore" : "Restore this version"}</button>
                                }
                                <button type="button" className="btn btn-secondary" onClick={() => this.setState({detail: null})}>Close</button>
                            </div>
                        </div>
                    </div>
                </div>
                <div className="modal-backdrop fade show"/>
            </div>
        );
    }

    renderTable(role) {
        const entries = this.state.entries;
        const wide = this.props.scope !== "object" && (this.props.scope === "all" || this.state.whole);
        const selected = this.state.selected.map(id => entries.find(entry => entry.id === id)).filter(entry => entry);
        const comparable = selected.length === 2 && sameObject(selected[0], selected[1]);
        return (
            <div>
                {this.state.message !== "" && <div className="alert alert-success" id="historyMessage">{this.state.message}</div>}
                {this.state.error !== "" && <div className="alert alert-danger" id="historyError">{this.state.error}</div>}
                {this.props.scope === "project" &&
                    <div className="form-check mb-2">
                        <input className="form-check-input" type="checkbox" id="historyWhole" checked={this.state.whole}
                               onChange={event => this.setState({whole: event.target.checked}, this.load)}/>
                        <label className="form-check-label" htmlFor="historyWhole">With everything in the project, also what was deleted</label>
                    </div>
                }
                {this.props.scope === "all" &&
                    <div className="form-inline mb-3" id="historyFilter">
                        <input type="text" className="form-control form-control-sm mr-2" id="historyUser" placeholder="User" value={this.state.user}
                               onChange={event => this.setState({user: event.target.value})}/>
                        <input type="text" className="form-control form-control-sm mr-2" id="historyProject" placeholder="Project (name or id)" value={this.state.project}
                               onChange={event => this.setState({project: event.target.value})}/>
                        <label className="mr-1">From</label>
                        <input type="date" className="form-control form-control-sm mr-2" id="historyFrom" value={this.state.from}
                               onChange={event => this.setState({from: event.target.value})}/>
                        <label className="mr-1">To</label>
                        <input type="date" className="form-control form-control-sm mr-2" id="historyTo" value={this.state.to}
                               onChange={event => this.setState({to: event.target.value})}/>
                        <button type="button" className="btn btn-primary btn-sm" id="historySearch" onClick={this.load}>Search</button>
                    </div>
                }
                <table className="table table-sm table-hover" id="historyTable">
                    <thead>
                    <tr><th/><th>When</th><th>Who</th><th>Change</th>{wide && <th>Object</th>}<th>Fields</th><th/></tr>
                    </thead>
                    <tbody>
                    {entries.slice(0, this.state.shown).map((entry, index) =>
                        <tr key={entry.id}>
                            <td><input type="checkbox" aria-label="Select to compare" checked={this.state.selected.includes(entry.id)}
                                       onChange={event => this.onSelect(entry, event.target.checked)}/></td>
                            <td className="text-nowrap">{new Date(entry.at).toLocaleString()}</td>
                            <td>{entry.user}</td>
                            <td>{describe(entry)}</td>
                            {wide && <td>{LEVELS[entry.level]} <strong>{entry.name}</strong>{entry.path ? <div className="small text-muted">{kindLabel(entry.kind)} {"—"} {entry.path}</div> : null}</td>}
                            <td className="small">{entry.fields.slice(0, 6).join(", ")}{entry.fields.length > 6 ? ", …" : ""}</td>
                            <td className="text-nowrap text-right">
                                <button type="button" className="btn btn-outline-primary btn-sm mr-1 history-view" onClick={() => this.onViewClick(entry)}>View</button>
                                {canModify(role) && (entry.action === "DELETED" || wide || index > 0) &&
                                    <button type="button" className="btn btn-outline-warning btn-sm history-restore" onClick={() => this.onRestoreClick(entry)}>
                                        {entry.action === "DELETED" ? "Restore" : "Restore this version"}</button>
                                }
                            </td>
                        </tr>
                    )}
                    {this.state.loaded && entries.length === 0 &&
                        <tr><td colSpan={wide ? 7 : 6} className="text-muted">No change is recorded{this.state.days ? " in the last " + this.state.days + " days" : ""}.</td></tr>
                    }
                    </tbody>
                </table>
                <div>
                    <button type="button" className="btn btn-primary btn-sm mr-2" id="historyCompareButton" disabled={!comparable} onClick={this.onCompareClick}>Compare the two selected versions</button>
                    {entries.length > this.state.shown &&
                        <button type="button" className="btn btn-outline-secondary btn-sm mr-2" id="historyMore" onClick={() => this.setState({shown: this.state.shown + PAGE})}>Show more ({entries.length - this.state.shown} left)</button>
                    }
                    <span className="text-muted small">{selected.length === 2 && !comparable ? "The two selected changes are not of the same object. " : ""}
                        {this.state.days ? "The history is kept for " + this.state.days + " days." : ""}
                        {this.state.days === 0 ? "The history is switched off on this installation." : ""}</span>
                </div>
            </div>
        );
    }

    render() {
        return (
            <AuthenticationContext.Consumer>
                {context => (
                    <div className="panel panel-primary table-panel" id="historyPanel">
                        <div className="panel-heading table-panel-heading">
                            <h3 className="panel-title">{this.props.scope === "all" ? "Latest changes of all projects" : "History"}</h3>
                        </div>
                        <div className="table-result">
                            {this.state.open
                                ? this.renderTable(context.authentication.role)
                                : <button type="button" className="btn btn-outline-primary btn-sm" id="historyOpenButton" onClick={this.onOpenClick}>Show the history of this {LEVELS[(this.props.level || "").toUpperCase()]}</button>
                            }
                        </div>
                        {this.state.detail !== null && this.renderDetail(context.authentication.role)}
                    </div>
                )}
            </AuthenticationContext.Consumer>
        );
    }
}

export default HistoryPanel;
