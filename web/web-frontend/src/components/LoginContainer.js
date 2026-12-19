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

import React, {PureComponent} from 'react'
import '../css/Login.css';
import Logo from '../images/logo.png'
import axios from "axios";
import {forgetWhatsNewShown} from "./whatsnew/WhatsNewShown";
import {Redirect} from "react-router-dom";
import AuthenticationContext from "../context/AuthenticationContext";
import VersionContext from "../context/VersionContext";
import ContextContext from "../context/ContextContext";
import ContactLine from "./ContactLine";
import {faSignInAlt} from "@fortawesome/free-solid-svg-icons";
import {FontAwesomeIcon} from "@fortawesome/react-fontawesome";

// The directory refused the login and it was not a wrong password. No time is named for a
// locked account: when it unlocks is a rule of the domain
const domainAccountMessage = (reason) => {
    if (reason === "LDAP_ACCOUNT_LOCKED") {
        return "Your domain account is locked after too many wrong passwords. It unlocks by itself after some time, or ask the helpdesk.";
    } else if (reason === "LDAP_PASSWORD_EXPIRED") {
        return "Your domain password has expired. Change it in Windows and sign in again.";
    } else if (reason === "LDAP_ACCOUNT_NOT_ACTIVE") {
        return "Your domain account is not active. Ask the helpdesk.";
    }
    return null;
};

class LoginContainer extends PureComponent {

    constructor(props) {
        super(props);
        this.onButtonLoginClick = this.onButtonLoginClick.bind(this);
        this.setUsername = this.setUsername.bind(this);
        this.setPassword = this.setPassword.bind(this);
        this.isAuthenticated = this.isAuthenticated.bind(this);
        this.onEnterClick = this.onEnterClick.bind(this);
        this.onButtonConnectClick = this.onButtonConnectClick.bind(this);
        this.onConnectEnterClick = this.onConnectEnterClick.bind(this);
        this.onButtonContinueClick = this.onButtonContinueClick.bind(this);
        this.setAccountType = this.setAccountType.bind(this);
        this.onButtonNewPasswordClick = this.onButtonNewPasswordClick.bind(this);

        this.state = {
            username: "",
            password: "",
            authenticated: false,
            loginFailed: false,
            ldapLogin: false,
            accountType: "DOMAIN",
            failedAccountType: "",
            ldapLinkOffered: false,
            ldapUsername: "",
            ldapPassword: "",
            ldapLinkError: "",
            passwordChangeRequired: false,
            newPassword: "",
            newPasswordRepeat: "",
            newPasswordError: "",
            authentication: {}
        };
    }

    componentDidMount() {
        // Tells whether the users of this installation sign in with a domain account
        axios
            .get(process.env.PUBLIC_URL + "/api/rest/core/login/settings")
            .then(response => {
                this.setState({ ldapLogin: response.data.ldapLogin === true });
            })
            .catch(() => {
                // An older server or no answer: the page stays as it is without the domain login
            });
    }

    setAccountType(accountType) {
        this.setState({ accountType: accountType, loginFailed: false });
    }

    setUsername(username) {
        this.setState({ username: username });
    }

    setPassword(password) {
        this.setState({ password: password });
    }

    onButtonLoginClick(context) {
        const request = {
            username: this.state.username,
            password: this.state.password
        };
        const accountType = this.state.accountType;
        if (this.state.ldapLogin) {
            request.accountType = accountType;
        }
        axios
            .post(process.env.PUBLIC_URL + "/api/rest/core/login", request)
            .then(response => {
                // A new login: the "What's new" notice may be shown again
                forgetWhatsNewShown();
                const authentication = {
                    token: response.data.token,
                    username: response.data.username,
                    role: response.data.role
                };
                if (response.data.passwordChangeRequired === true) {
                    // The password is the one that the installation gave. The login opens nothing
                    // until the user has chosen an own one, so the page asks for it here
                    this.setState({
                        loginFailed: false,
                        passwordChangeRequired: true,
                        newPassword: "",
                        newPasswordRepeat: "",
                        newPasswordError: "",
                        authentication: authentication
                    });
                    return;
                }
                if (response.data.ldapLinkOffered === true) {
                    // The user is signed in with the local account. A domain account has the same
                    // name: the page offers to connect the two, and the user can pass it by
                    this.setState({
                        loginFailed: false,
                        ldapLinkOffered: true,
                        ldapUsername: response.data.username,
                        ldapPassword: "",
                        ldapLinkError: "",
                        authentication: authentication
                    });
                    return;
                }
                context.updateAuthentication(authentication);
                this.setState({
                    authenticated: true,
                    loginFailed: false
                })
            })
            .catch(error => {
                const data = (error.response && error.response.data) || {};
                this.setState({
                    loginFailed: true,
                    failedReason: data.reason,
                    failedAccountType: accountType,
                    ldapLogin: this.state.ldapLogin || data.ldapLogin === true
                })
            });
    }

    onButtonConnectClick(context) {
        axios
            .post(process.env.PUBLIC_URL + "/api/rest/core/login/link", {
                username: this.state.username,
                password: this.state.password,
                ldapUsername: this.state.ldapUsername,
                ldapPassword: this.state.ldapPassword
            })
            .then(response => {
                context.updateAuthentication({
                    token: response.data.token,
                    username: response.data.username,
                    role: response.data.role
                });
                this.setState({
                    authenticated: true,
                    ldapLinkOffered: false
                })
            })
            .catch(error => {
                const data = (error.response && error.response.data) || {};
                let message = "Unable to connect the domain account. Please try again.";
                if (domainAccountMessage(data.reason) !== null) {
                    message = domainAccountMessage(data.reason);
                } else if (data.reason === "LDAP_CREDENTIALS") {
                    message = "The domain username or password is wrong. Please try again.";
                } else if (data.reason === "USERNAME_TAKEN") {
                    message = "This domain account is already used by another Castle Mock user. Please contact an administrator.";
                } else if (data.reason === "LDAP_UNAVAILABLE") {
                    message = "The domain accounts cannot be checked right now. Please try again later.";
                } else if (data.reason === "LOCAL_CREDENTIALS") {
                    message = "Your Castle Mock username or password is not valid any more. Please sign in again.";
                }
                this.setState({
                    ldapLinkError: message
                })
            });
    }

    onButtonNewPasswordClick(context) {
        if (this.state.newPassword.length < 8) {
            this.setState({ newPasswordError: "The password needs at least 8 characters." });
            return;
        }
        if (this.state.newPassword !== this.state.newPasswordRepeat) {
            this.setState({ newPasswordError: "The two passwords are not the same." });
            return;
        }
        axios
            .put(process.env.PUBLIC_URL + "/api/rest/core/profile/password", { password: this.state.newPassword })
            .then(() => {
                context.updateAuthentication(this.state.authentication);
                this.setState({
                    authenticated: true,
                    passwordChangeRequired: false,
                    newPassword: "",
                    newPasswordRepeat: ""
                });
            })
            .catch(error => {
                const data = (error.response && error.response.data) || {};
                this.setState({
                    newPasswordError: data.message ? data.message + "." : "The password was not saved. Please try again."
                });
            });
    }

    onConnectEnterClick(event, context) {
        if (event.key === 'Enter') {
            this.onButtonConnectClick(context);
        }
    }

    onButtonContinueClick(context) {
        // The login itself has succeeded already, this only leaves the offer
        context.updateAuthentication(this.state.authentication);
        this.setState({
            authenticated: true,
            ldapLinkOffered: false,
            ldapLinkError: ""
        });
    }

    onEnterClick(event, context) {
        if (event.key === 'Enter') {
            this.onButtonLoginClick(context);
        }
    }

    isAuthenticated(){
        return this.state.authenticated;
    }

    render() {
        if(this.isAuthenticated()){
            return <Redirect to = {{ pathname: "/web" }} />
        }

        return (
            <AuthenticationContext.Consumer>
                {context => (
                    <div id="login-body">
                        <div className="login">
                            <div id="login-box">
                                <div className="logoImage">
                                    <img src={Logo} id="logo" alt="Castle Mock Logo"/>
                                </div>
                                {this.state.ldapLinkOffered && !this.state.passwordChangeRequired &&
                                <div className="credentialsBox">
                                    <div className="login-title">Castle Mock</div>
                                    <div className="login-sub-title">Connect your domain account?</div>

                                    <div className="alert alert-info" role="alert" id="ldapLinkOffer">
                                        You are signed in with the local account <strong>{this.state.username}</strong>. If you want, you can
                                        connect it to your domain account: enter the domain username and password. Your projects and permissions
                                        stay as they are, and from then on you sign in with the domain account only.
                                        Do not connect a shared or technical account. You can also do this later.
                                    </div>

                                    <div className="alert alert-danger" role="alert" hidden={this.state.ldapLinkError ? '' : 'hidden'}>
                                        {this.state.ldapLinkError}
                                    </div>

                                    <div className="form-label-group">
                                        <input type="text" id="inputLdapUsername" className="form-control" placeholder="Domain username" autoComplete="off" value={this.state.ldapUsername} onChange={event => this.setState({ldapUsername: event.target.value})} onKeyDown={event => this.onConnectEnterClick(event, context)} required autoFocus/>
                                    </div>
                                    <div className="form-label-group">
                                        <input type="password" id="inputLdapPassword" className="form-control" placeholder="Domain password" autoComplete="off" onChange={event => this.setState({ldapPassword: event.target.value})} onKeyDown={event => this.onConnectEnterClick(event, context)} required />
                                    </div>
                                    <button id="buttonContinueLocal" className="btn btn-lg btn-success btn-block text-uppercase" onClick={event => this.onButtonContinueClick(context)}>Continue with the local account <FontAwesomeIcon icon={faSignInAlt} className="button-icon"/></button>
                                    <button id="buttonConnectDomain" className="btn btn-outline-light btn-block" onClick={event => this.onButtonConnectClick(context)}>Connect the domain account and sign in</button>
                                </div>
                                }
                                {this.state.passwordChangeRequired &&
                                <div className="credentialsBox">
                                    <div className="login-title">Castle Mock</div>
                                    <div className="login-sub-title">Choose a new password</div>

                                    <div className="alert alert-info" role="alert" id="passwordChangeNote">
                                        The user <strong>{this.state.username}</strong> still has the password that came with the installation,
                                        and everybody knows it. Choose your own password, at least 8 characters. Nothing else is open until then.
                                    </div>

                                    <div className="alert alert-danger" role="alert" id="passwordChangeError" hidden={this.state.newPasswordError ? '' : 'hidden'}>
                                        {this.state.newPasswordError}
                                    </div>

                                    <div className="form-label-group">
                                        <input type="password" id="inputNewPassword" className="form-control" placeholder="New password" autoComplete="new-password" value={this.state.newPassword} onChange={event => this.setState({newPassword: event.target.value})} onKeyDown={event => { if (event.key === 'Enter') { this.onButtonNewPasswordClick(context); } }} required autoFocus/>
                                    </div>
                                    <div className="form-label-group">
                                        <input type="password" id="inputNewPasswordRepeat" className="form-control" placeholder="New password again" autoComplete="new-password" value={this.state.newPasswordRepeat} onChange={event => this.setState({newPasswordRepeat: event.target.value})} onKeyDown={event => { if (event.key === 'Enter') { this.onButtonNewPasswordClick(context); } }} required />
                                    </div>
                                    <button id="buttonNewPassword" className="btn btn-lg btn-success btn-block text-uppercase" onClick={event => this.onButtonNewPasswordClick(context)}>Save the password and sign in <FontAwesomeIcon icon={faSignInAlt} className="button-icon"/></button>
                                </div>
                                }
                                {!this.state.ldapLinkOffered && !this.state.passwordChangeRequired &&
                                <div className="credentialsBox">
                                    <div className="login-title">Castle Mock</div>
                                    {!this.state.ldapLogin &&
                                    <div className="login-sub-title">Login with your Castle Mock ID</div>
                                    }
                                    {this.state.ldapLogin &&
                                    <div>
                                        <div className="login-sub-title">This Castle Mock uses domain accounts</div>
                                        <div className="btn-group btn-block login-account-type" role="group" aria-label="Account type">
                                            <button type="button" id="buttonDomainAccount" aria-pressed={this.state.accountType === "DOMAIN"}
                                                    className={"btn " + (this.state.accountType === "DOMAIN" ? "btn-light active" : "btn-outline-light")}
                                                    onClick={() => this.setAccountType("DOMAIN")}>Domain account</button>
                                            <button type="button" id="buttonLocalAccount" aria-pressed={this.state.accountType === "LOCAL"}
                                                    className={"btn " + (this.state.accountType === "LOCAL" ? "btn-light active" : "btn-outline-light")}
                                                    onClick={() => this.setAccountType("LOCAL")}>Local account</button>
                                        </div>
                                    </div>
                                    }

                                    {this.state.loginFailed && domainAccountMessage(this.state.failedReason) !== null &&
                                        <div className="alert alert-danger" role="alert" id="domainAccountState">
                                            {domainAccountMessage(this.state.failedReason)}
                                        </div>
                                    }
                                    <div className="alert alert-danger" role="alert" hidden={this.state.loginFailed && domainAccountMessage(this.state.failedReason) === null ? '' : 'hidden'}>
                                        Invalid credentials. Please try again.
                                        {this.state.ldapLogin && this.state.failedAccountType === "DOMAIN" &&
                                            <span> Use the username and password of your domain account. If they are right and you had a Castle Mock user before,
                                                it could not be matched to your domain account: choose <strong>Local account</strong> and sign in with your
                                                Castle Mock password, or ask an administrator.</span>
                                        }
                                        {this.state.ldapLogin && this.state.failedAccountType === "LOCAL" &&
                                            <span> A local account is a user created in Castle Mock itself. If you have a domain account, choose <strong>Domain account</strong>.</span>
                                        }
                                    </div>

                                    <div className="form-label-group">
                                        <input type="text" id="inputUsername" className="form-control" placeholder={!this.state.ldapLogin ? "Username" : (this.state.accountType === "DOMAIN" ? "Domain username" : "Castle Mock username")} onChange={event => this.setUsername(event.target.value)} onKeyDown={event => this.onEnterClick(event, context)} required autoFocus/>
                                    </div>
                                    <div className="form-label-group">
                                        <input type="password" id="inputPassword" className="form-control" placeholder={!this.state.ldapLogin ? "Password" : (this.state.accountType === "DOMAIN" ? "Domain password" : "Castle Mock password")} onChange={event => this.setPassword(event.target.value)} onKeyDown={event => this.onEnterClick(event, context)} required />
                                    </div>
                                    <button className="btn btn-lg btn-success btn-block text-uppercase" onClick={event => this.onButtonLoginClick(context)}>Sign in <FontAwesomeIcon icon={faSignInAlt} className="button-icon"/></button>
                                </div>
                                }
                            </div>
                        </div>


                                <div id="login-footer">
                                    <div id="login-contact">
                                        <ContactLine id="loginContact"/>
                                    </div>
                                    <VersionContext.Consumer>
                                        {version => (
                                            <div id="login-footer-info">
                                                <span className="footer-version">Castle Mock version. {version}</span>
                                            </div>
                                        )}
                                    </VersionContext.Consumer>

                                    <ContextContext.Consumer>
                                        {context => (
                                            <div id="login-footer-info-api">
                                                <a href={context + "/doc/api/rest"} target="_blank" rel="noopener noreferrer">REST API</a>
                                            </div>
                                        )}
                                    </ContextContext.Consumer>
                                </div>

                    </div>
                )}
            </AuthenticationContext.Consumer>
    );
    }
}

export default LoginContainer;