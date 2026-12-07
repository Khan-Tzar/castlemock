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
import Badge from "react-bootstrap/Badge";

/**
 * The owner team of a project on the page of the project: the team, whether only it changes the
 * project, and for a user who cannot change the project, whom to ask.
 */
class OwnerTeam extends PureComponent {

    constructor(props) {
        super(props);
        this.state = {access: null};
    }

    componentDidMount() {
        this.load();
    }

    componentDidUpdate(previous) {
        if (previous.version !== this.props.version || previous.projectId !== this.props.projectId) {
            this.load();
        }
    }

    load() {
        axios
            .get(process.env.PUBLIC_URL + "/api/rest/core/project/" + this.props.kind + "/" + this.props.projectId + "/access")
            .then(response => {
                this.setState({access: response.data});
                if (this.props.onAccess) {
                    this.props.onAccess(response.data);
                }
            })
            .catch(() => {
            });
    }

    render() {
        const access = this.state.access;
        if (!access) {
            return null;
        }
        const members = access.members && access.members.length > 0 ? access.members.join(", ") : null;
        return (
            <div id="ownerTeam">
                <dl className="row">
                    <dt className="col-sm-2 content-title">Owner team</dt>
                    <dd className="col-sm-9">
                        {access.ownerTeam
                            ? <span id="ownerTeamName">{access.ownerTeam}</span>
                            : <span id="ownerTeamName" className="text-muted">No owner team</span>}
                        {access.ownerOnly && <Badge bg="warning" text="dark" className="owner-only-badge" id="ownerOnlyBadge">Only the owner team changes this project</Badge>}
                    </dd>
                </dl>
                {access.ownerOnly && <dl className="row">
                    <dt className="col-sm-2 content-title">Changed by</dt>
                    <dd className="col-sm-9" id="ownerChangedBy">
                        The team {access.ownerTeam}{members ? " (" + members + ")" : ""} and the administrators.
                        {access.canChange ? " You can change it." : " Everybody sees the project and calls its mocks."}
                    </dd>
                </dl>}
                {access.managedInGit && <dl className="row">
                    <dt className="col-sm-2 content-title">Managed in git</dt>
                    <dd className="col-sm-9" id="managedInGit">
                        <Badge bg="info" text="dark" id="managedInGitBadge">Managed in git</Badge>{" "}
                        {access.gitUrl}, branch {access.gitBranch}{access.gitFolder ? ", folder " + access.gitFolder : ""}
                    </dd>
                </dl>}
                {access.message && <div className={"alert " + (access.managedInGit ? "alert-info" : "alert-warning")} role="alert" id="ownerMessage">{access.message}</div>}
            </div>
        );
    }
}

export default OwnerTeam;
