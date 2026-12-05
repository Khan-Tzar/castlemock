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

/**
 * The fields "Owner team" and "Only the owner team changes this project" of the dialog that
 * updates a project. They are open for an administrator and for the owner team; everybody
 * else sees them and reads why they are closed.
 *
 * Props: kind, projectId, ownerTeam, ownerOnly, onChange({ownerTeam, ownerOnly, canSetOwner}).
 */
class OwnerFields extends PureComponent {

    constructor(props) {
        super(props);
        this.state = {access: null, teams: []};
    }

    componentDidMount() {
        axios
            .get(process.env.PUBLIC_URL + "/api/rest/core/project/" + this.props.kind + "/" + this.props.projectId + "/access")
            .then(response => {
                this.setState({access: response.data});
                this.props.onChange({ownerTeam: response.data.ownerTeam || "", ownerOnly: !!response.data.ownerOnly,
                    canSetOwner: !!response.data.canSetOwner});
            })
            .catch(() => {
            });
        axios
            .get(process.env.PUBLIC_URL + "/api/rest/core/project/teams")
            .then(response => this.setState({teams: response.data.teams || []}))
            .catch(() => {
            });
    }

    render() {
        const access = this.state.access;
        if (!access) {
            return null;
        }
        const open = access.canSetOwner;
        const ownerTeam = this.props.ownerTeam || "";
        const onlyOpen = open && ownerTeam.trim() !== "";
        return (
            <div>
                <div className="form-group row">
                    <label htmlFor="updateProjectOwnerTeam" className="col-sm-2 col-form-label">Owner team</label>
                    <div className="col-sm-10">
                        <input className="form-control" type="text" id="updateProjectOwnerTeam" list="updateProjectTeams"
                               value={ownerTeam} disabled={!open} placeholder="No owner team"
                               onChange={event => this.props.onChange({ownerTeam: event.target.value,
                                   ownerOnly: event.target.value.trim() === "" ? false : this.props.ownerOnly, canSetOwner: open})}/>
                        <datalist id="updateProjectTeams">
                            {this.state.teams.map(team => <option key={team} value={team}/>)}
                        </datalist>
                    </div>
                </div>
                <div className="form-group row">
                    <div className="col-sm-2"/>
                    <div className="col-sm-10">
                        <div className="form-check">
                            <input className="form-check-input" type="checkbox" id="updateProjectOwnerOnly"
                                   checked={!!this.props.ownerOnly} disabled={!onlyOpen}
                                   onChange={event => this.props.onChange({ownerTeam: ownerTeam, ownerOnly: event.target.checked, canSetOwner: open})}/>
                            <label className="form-check-label" htmlFor="updateProjectOwnerOnly">Only the owner team changes this project</label>
                        </div>
                        <small className="form-text text-muted" id="updateProjectOwnerHint">
                            {open
                                ? "Off: every user with the role MODIFIER changes the project, as before. On: the others still see the project and call its mocks, they only cannot change it. An administrator always can."
                                : access.ownerTeam
                                    ? "The owner and this setting are changed by the team " + access.ownerTeam + " or by an administrator."
                                    : "An administrator sets the owner of a project that has none."}
                        </small>
                    </div>
                </div>
            </div>
        );
    }
}

export default OwnerFields;
