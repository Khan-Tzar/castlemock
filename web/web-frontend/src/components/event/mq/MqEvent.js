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
import {Link} from "react-router-dom";
import Tabs from "react-bootstrap/Tabs";
import Tab from "react-bootstrap/Tab";
import {mqWhatHappened} from "../../project/mq/utility/MqFormatter";

/** The headers of a message as a table; nothing when it has none */
function Headers(props) {
    const headers = props.headers || [];
    if (headers.length === 0) {
        return <p className="text-muted">No headers or properties</p>;
    }
    return (
        <table className="table table-striped table-sm" id={props.id}>
            <thead><tr><th>Name</th><th>Value</th></tr></thead>
            <tbody>
            {headers.slice().sort((a, b) => String(a.name).localeCompare(String(b.name))).map((header, index) =>
                <tr key={index}><td>{header.name}</td><td style={{wordBreak: "break-all"}}>{header.value}</td></tr>)}
            </tbody>
        </table>
    );
}

class MqEvent extends PureComponent {

    constructor(props) {
        super(props);
        this.getEvent = this.getEvent.bind(this);

        this.state = {
            eventId: this.props.match.params.eventId,
            event: {
                request: {
                    httpHeaders: []
                },
                response: null
            }
        };

        this.getEvent();
    }

    getEvent() {
        axios
            .get(process.env.PUBLIC_URL + "/api/rest/mq/event/" + this.state.eventId)
            .then(response => {
                this.setState({
                    event: response.data
                });
            })
            .catch(error => {
                validateErrorResponse(error)
            });
    }

    render() {
        const event = this.state.event;
        const received = !!(event.request && event.request.uri);
        const response = event.response;
        return (
            <div>
                <section>
                    <div className="navigation">
                        <nav aria-label="breadcrumb">
                            <ol className="breadcrumb breadcrumb-custom">
                                <li className="breadcrumb-item"><Link to={"/web"}>Home</Link></li>
                                <li className="breadcrumb-item"><Link to={"/web/event"}>Log</Link></li>
                                <li className="breadcrumb-item"><Link to={"/web/mq/event/" + this.state.eventId}>{this.state.eventId}</Link></li>
                            </ol>
                        </nav>
                    </div>
                    <div className="content-top">
                        <div className="title">
                            <h1>Message: {event.id}</h1>
                        </div>
                    </div>
                    <div className="content-summary">
                        <dl className="row">
                            <dt className="col-sm-3 content-title">What happened</dt>
                            <dd className="col-sm-9" id="eventWhat">{mqWhatHappened(event)}</dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-3 content-title">Project</dt>
                            <dd className="col-sm-9"><Link to={"/web/mq/project/" + event.projectId}>{event.projectId}</Link></dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-3 content-title">Channel</dt>
                            <dd className="col-sm-9"><Link to={"/web/mq/project/" + event.projectId + "/channel/" + event.channelId} id="eventChannelName">{event.resourceName || event.channelId}</Link></dd>
                        </dl>
                        <dl className="row">
                            <dt className="col-sm-3 content-title">Time</dt>
                            <dd className="col-sm-9">{event.startDate ? new Date(event.startDate).toLocaleString() : ""}</dd>
                        </dl>
                        {response && response.mockResponseName &&
                            <dl className="row">
                                <dt className="col-sm-3 content-title">Mock response</dt>
                                <dd className="col-sm-9" id="eventMockResponse">{response.mockResponseName}</dd>
                            </dl>
                        }
                    </div>
                    <div>
                        <Tabs defaultActiveKey={received ? "request" : "response"}>
                            {received &&
                            <Tab eventKey="request" title="Read message">
                                <h2>Body</h2>
                                <textarea className="form-control" id="requestBody" rows="10" value={event.request.body || ""} disabled={true}/>
                                <h2>Headers</h2>
                                <Headers id="requestHeaders" headers={event.request.httpHeaders}/>
                            </Tab>
                            }
                            {response &&
                            <Tab eventKey="response" title="Sent message">
                                <h2>Body</h2>
                                <textarea className="form-control" id="responseBody" rows="10" value={response.body || ""} disabled={true}/>
                                <h2>Headers</h2>
                                <Headers id="responseHeaders" headers={response.httpHeaders}/>
                            </Tab>
                            }
                        </Tabs>
                    </div>
                </section>
            </div>
        )
    }

}

export default MqEvent;
