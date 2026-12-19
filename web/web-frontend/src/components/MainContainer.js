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
import { HashRouter as Router, Route, Switch, Redirect } from "react-router-dom";
import '../css/Main.css';
import {NewMyTestLine, SwitchedOffNote} from "./project/utility/MyTestResponse";
import ReceivedRequests from "./project/events/ReceivedRequests";
import HistoryPage from "./system/HistoryPage";
import OwnerPage from "./system/OwnerPage";
import BackupPage from "./system/BackupPage";
import GitPage from "./system/GitPage";
import WhatsNewNotice from "./whatsnew/WhatsNewNotice";
import WhatsNewPage from "./whatsnew/WhatsNewPage";
import HelpPage from "./help/HelpPage";
import Footer from './Footer'
import Header from './Header'
import ProjectOverview from './project/overview/ProjectOverview'
import RestProject from './project/rest/project/RestProject'
import SoapProject from './project/soap/project/SoapProject'
import SoapPort from './project/soap/port/SoapPort'
import SoapResource from "./project/soap/resource/SoapResource";
import SoapOperation from './project/soap/operation/SoapOperation'
import SoapMockResponse from './project/soap/mockresponse/SoapMockResponse'
import GrpcProject from './project/grpc/project/GrpcProject'
import GrpcProtoService from './project/grpc/protoService/GrpcProtoService'
import GrpcProtoFile from "./project/grpc/resource/GrpcProtoFile";
import GrpcMethod from './project/grpc/method/GrpcMethod'
import GrpcMockResponse from './project/grpc/mockresponse/GrpcMockResponse'
import RestApplication from "./project/rest/application/RestApplication";
import RestResource from "./project/rest/resource/RestResource";
import RestMethod from "./project/rest/method/RestMethod";
import RestMockResponse from "./project/rest/mockresponse/RestMockResponse";
import UserOverview from "./user/UserOverview";
import User from "./user/User";
import Profile from "./profile/Profile";
import System from "./system/System";
import EventOverview from "./event/overview/EventOverview"
import RestEvent from "./event/rest/RestEvent"
import SoapEvent from "./event/soap/SoapEvent"
import GrpcEvent from "./event/grpc/GrpcEvent"
import MqProject from "./project/mq/project/MqProject"
import MqChannel from "./project/mq/channel/MqChannel"
import MqMockResponse from "./project/mq/mockresponse/MqMockResponse"
import MqEvent from "./event/mq/MqEvent"
import axios from "axios";
import AuthenticationContext from "../context/AuthenticationContext"

class MainContainer extends PureComponent {

    constructor(props) {
        super(props);
        this.getUser = this.getUser.bind(this);
    }

    componentDidMount() {
        this.getUser(this.context);
    }

    getUser(context) {
        axios
            .get(process.env.PUBLIC_URL + "/api/rest/core/profile")
            .then(response => {
                if (response.data.passwordChangeRequired === true) {
                    // A login that was left before the new password was chosen: back to the
                    // login page, which asks for it
                    context.updateAuthentication({});
                    this.props.history.push("/web/login");
                    return;
                }
                context.updateAuthentication({
                    username: response.data.username,
                    role: response.data.role
                });
            })
            .catch(error => {
                context.updateAuthentication({})
                this.props.history.push("/web/login");
            });
    }

    render() {
        return (
            <div>
                <Router>
                <Header/>
                <NewMyTestLine/>
                <SwitchedOffNote/>
                <WhatsNewNotice/>
                    <div id="main-body">
                        <Switch>
                            <Route path="/web/rest/project/:projectId/application/:applicationId/resource/:resourceId/method/:methodId/mockresponse/:mockResponseId" component={RestMockResponse} /> } />
                            <Route path="/web/rest/project/:projectId/application/:applicationId/resource/:resourceId/method/:methodId" component={RestMethod} />
                            <Route path="/web/rest/project/:projectId/application/:applicationId/resource/:resourceId" component={RestResource} />
                            <Route path="/web/rest/project/:projectId/application/:applicationId" component={RestApplication} />
                            <Route path="/web/soap/project/:projectId/port/:portId/operation/:operationId/mockresponse/:mockResponseId" component={SoapMockResponse} />
                            <Route path="/web/soap/project/:projectId/port/:portId/operation/:operationId" component={SoapOperation} />
                            <Route path="/web/soap/project/:projectId/port/:portId" component={SoapPort} />
                            <Route path="/web/soap/project/:projectId/resource/:resourceId" component={SoapResource} />
                            <Route path="/web/grpc/project/:projectId/service/:protoServiceId/method/:methodId/mockresponse/:mockResponseId" component={GrpcMockResponse} />
                            <Route path="/web/grpc/project/:projectId/service/:protoServiceId/method/:methodId" component={GrpcMethod} />
                            <Route path="/web/grpc/project/:projectId/service/:protoServiceId" component={GrpcProtoService} />
                            <Route path="/web/grpc/project/:projectId/resource/:resourceId" component={GrpcProtoFile} />
                            <Route path="/web/mq/project/:projectId/channel/:channelId/mockresponse/:mockResponseId" component={MqMockResponse} />
                            <Route path="/web/mq/project/:projectId/channel/:channelId" component={MqChannel} />
                            <Route path="/web/:type(rest|soap|grpc|mq)/project/:projectId/events" component={ReceivedRequests} />
                            <Route path="/web/rest/project/:projectId" component={RestProject} />
                            <Route path="/web/soap/project/:projectId" component={SoapProject} />
                            <Route path="/web/grpc/project/:projectId" component={GrpcProject} />
                            <Route path="/web/mq/project/:projectId" component={MqProject} />
                            <Route path="/web/user/:userId" component={User} />
                            <Route path="/web/user" component={UserOverview} />
                            <Route path="/web/profile" component={Profile} />
                            <Route path="/web/history" component={HistoryPage} />
                            <Route path="/web/owners" component={OwnerPage} />
                            <Route path="/web/backup" component={BackupPage} />
                            <Route path="/web/git" component={GitPage} />
                            <Route path="/web/whatsnew" component={WhatsNewPage} />
                            <Route path="/web/help/:section" component={HelpPage} />
                            <Route path="/web/help" component={HelpPage} />
                            <Route path="/web/system" component={System} />
                            <Route path="/web/rest/event/:eventId" component={RestEvent} />
                            <Route path="/web/soap/event/:eventId" component={SoapEvent} />
                            <Route path="/web/grpc/event/:eventId" component={GrpcEvent} />
                            <Route path="/web/mq/event/:eventId" component={MqEvent} />
                            <Route path="/web/event" component={EventOverview} />
                            <Route path="/web" component={ProjectOverview} />
                            <Route path="/*">
                                <Redirect to="/web" />
                            </Route>
                            <Route path="" >
                                <Redirect to="/web" />
                            </Route>
                        </Switch>
                    </div>
                    <Footer/>
                </Router>
            </div>
    );
    }
}

MainContainer.contextType = AuthenticationContext;
export default MainContainer;