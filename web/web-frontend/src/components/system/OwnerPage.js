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

/**
 * The owner teams of the projects, for administrators: the projects without an owner team,
 * and setting the owner of a project on its line.
 */
class OwnerPage extends PureComponent {

    constructor(props) {
        super(props);
        this.state = {projects: [], teams: [], onlyWithout: true, typed: {}, message: null};
        this.load = this.load.bind(this);
    }

    componentDidMount() {
        this.load();
    }

    load() {
        axios
            .get(process.env.PUBLIC_URL + "/api/rest/core/project")
            .then(response => this.setState({projects: response.data, typed: {}}))
            .catch(() => {
            });
        axios
            .get(process.env.PUBLIC_URL + "/api/rest/core/project/teams")
            .then(response => this.setState({teams: response.data.teams || []}))
            .catch(() => {
            });
    }

    save(project) {
        const ownerTeam = (this.state.typed[project.id] === undefined ? (project.ownerTeam || "") : this.state.typed[project.id]).trim();
        axios
            .put(process.env.PUBLIC_URL + "/api/rest/" + project.type + "/project/" + project.id,
                {name: project.name, description: project.description, ownerTeam: ownerTeam})
            .then(() => {
                this.setState({message: ownerTeam === ""
                        ? "The project " + project.name + " has no owner team now"
                        : "The owner team of the project " + project.name + " is " + ownerTeam});
                this.load();
            })
            .catch(error => {
                const data = error.response && error.response.data;
                this.setState({message: (data && data.message) || "The owner team was not saved"});
            });
    }

    render() {
        const without = this.state.projects.filter(project => !project.ownerTeam);
        const shown = (this.state.onlyWithout ? without : this.state.projects)
            .slice()
            .sort((first, second) => first.name.localeCompare(second.name));
        return (
            <div>
                <section>
                    <div className="navigation">
                        <nav aria-label="breadcrumb">
                            <ol className="breadcrumb breadcrumb-custom">
                                <li className="breadcrumb-item"><Link to={"/web/system"}>System</Link></li>
                                <li className="breadcrumb-item">Owner teams of the projects</li>
                            </ol>
                        </nav>
                    </div>
                    <div className="content-top">
                        <div className="title">
                            <h1>Owner teams of the projects</h1>
                        </div>
                    </div>
                    <div className="content-summary">
                        <p id="ownerCount">{without.length} of {this.state.projects.length} projects have no owner team. A project without an owner team is changed by every user with the role MODIFIER, as before.</p>
                        <div className="form-check">
                            <input className="form-check-input" type="checkbox" id="ownerOnlyWithout" checked={this.state.onlyWithout}
                                   onChange={event => this.setState({onlyWithout: event.target.checked})}/>
                            <label className="form-check-label" htmlFor="ownerOnlyWithout">Only the projects without an owner team</label>
                        </div>
                        {this.state.message && <div className="alert alert-info owner-page-message" role="alert" id="ownerPageMessage">{this.state.message}</div>}
                    </div>
                    <div className="panel panel-primary table-panel">
                        <div className="table-result">
                            <table className="table table-hover" id="ownerTable">
                                <thead>
                                <tr><th>Type</th><th>Project</th><th>Owner team</th><th>Only the owner team changes it</th><th/></tr>
                                </thead>
                                <tbody>
                                {shown.map(project =>
                                    <tr key={project.type + project.id}>
                                        <td>{kindLabel(project.type)}</td>
                                        <td><Link to={"/web/" + project.type + "/project/" + project.id}>{project.name}</Link></td>
                                        <td>
                                            <input className="form-control form-control-sm" type="text" list="ownerPageTeams" placeholder="No owner team"
                                                   value={this.state.typed[project.id] === undefined ? (project.ownerTeam || "") : this.state.typed[project.id]}
                                                   onChange={event => this.setState({typed: {...this.state.typed, [project.id]: event.target.value}})}/>
                                        </td>
                                        <td>{project.ownerOnly ? "Yes" : "No"}</td>
                                        <td><button className="btn btn-sm btn-success" onClick={() => this.save(project)}
                                                    disabled={this.state.typed[project.id] === undefined || this.state.typed[project.id].trim() === (project.ownerTeam || "")}>Save</button></td>
                                    </tr>
                                )}
                                {shown.length === 0 && <tr><td colSpan="5" className="text-muted">Every project has an owner team.</td></tr>}
                                </tbody>
                            </table>
                            <datalist id="ownerPageTeams">
                                {this.state.teams.map(team => <option key={team} value={team}/>)}
                            </datalist>
                        </div>
                    </div>
                </section>
            </div>
        );
    }
}

export default OwnerPage;
