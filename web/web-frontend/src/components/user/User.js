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
import validateErrorResponse from "../../utility/HttpResponseValidator";
import UserPhoto from "./utility/UserPhoto";
import DeleteUserModal from "./modal/DeleteUserModal";
import UpdateUserModal from "./modal/UpdateUserModal";
import {userStatusFormatter, userRoleFormatter, userAccountFormatter} from "./utility/UserFormatter";
import {faUserEdit, faUserMinus} from "@fortawesome/free-solid-svg-icons";
import {FontAwesomeIcon} from "@fortawesome/react-fontawesome";

class User extends PureComponent {

    constructor(props) {
        super(props);
        this.getUser = this.getUser.bind(this);


        this.state = {
            userId: this.props.match.params.userId,
            user: {},
            ldapLogin: false,
            ldapPhoto: false,
            ldapTeam: false
        };

        this.getUser();
    }

    componentDidMount() {
        // With the LDAP login on the page says what kind of account this is
        axios
            .get(process.env.PUBLIC_URL + "/api/rest/core/login/settings")
            .then(response => {
                this.setState({
                    ldapLogin: response.data.ldapLogin === true,
                    ldapPhoto: response.data.ldapPhoto === true,
                    ldapTeam: response.data.ldapTeam === true
                });
            })
            .catch(() => {
                // An older server or no answer: the page stays as it is without the LDAP login
            });
    }

    getUser() {
        axios
            .get(process.env.PUBLIC_URL + "/api/rest/core/user/" + this.state.userId)
            .then(response => {
                this.setState({
                    user: response.data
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
                            <h1>User</h1>
                        </div>
                        <div className="menu">
                            <button className="btn btn-success demo-button-disabled menu-button" data-toggle="modal" data-target="#updateUserModal"><FontAwesomeIcon icon={faUserEdit} className="button-icon"/><span>Update user</span></button>
                            <button className="btn btn-danger demo-button-disabled menu-button" data-toggle="modal" data-target="#deleteUserModal"><FontAwesomeIcon icon={faUserMinus} className="button-icon"/><span>Delete user</span></button>
                        </div>
                    </div>
                    <div className="content-summary">
                        {this.state.ldapPhoto && this.state.user.ldapLinked != null &&
                            <dl className="row" id="userPhoto">
                                <dt className="col-sm-2 content-title">Photo</dt>
                                <dd className="col-sm-9"><UserPhoto url={process.env.PUBLIC_URL + "/api/rest/core/user/" + this.state.userId + "/photo"} size={96}/></dd>
                            </dl>
                        }
                        <dl className="row">
                            <dt className="col-sm-2 content-title">Username</dt>
                            <dd className="col-sm-9">{this.state.user.username}</dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-2 content-title">Name</dt>
                            <dd className="col-sm-9">{this.state.user.fullName}</dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-2 content-title">Email</dt>
                            <dd className="col-sm-9">{this.state.user.email}</dd>
                        </dl>
                        {this.state.ldapTeam && this.state.user.ldapLinked != null &&
                            <dl className="row" id="userTeam">
                                <dt className="col-sm-2 content-title">Team</dt>
                                <dd className="col-sm-9">{this.state.user.team}</dd>
                            </dl>
                        }
                        {this.state.ldapLogin &&
                            <dl className="row" id="userAccount">
                                <dt className="col-sm-2 content-title">Account</dt>
                                <dd className="col-sm-9">{userAccountFormatter(this.state.user.ldapLinked)}</dd>
                            </dl>
                        }
                        <dl className="row">
                            <dt className="col-sm-2 content-title">Status</dt>
                            <dd className="col-sm-9">{userStatusFormatter(this.state.user.status)}</dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-2 content-title">Role</dt>
                            <dd className="col-sm-9">{userRoleFormatter(this.state.user.role)}</dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-2 content-title">Created</dt>
                            <dd className="col-sm-9">{new Date(this.state.user.created).toLocaleString()}</dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-2 content-title">Updated</dt>
                            <dd className="col-sm-9">{new Date(this.state.user.updated).toLocaleString()}</dd>
                        </dl>
                    </div>
                </section>

                <DeleteUserModal userId={this.state.userId} user={this.state.user}/>
                <UpdateUserModal userId={this.state.userId} user={this.state.user} getUser={this.getUser} ldapLogin={this.state.ldapLogin}/>
            </div>
        )
    }

}


export default User;