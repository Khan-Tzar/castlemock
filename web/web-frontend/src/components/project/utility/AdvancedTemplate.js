/*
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
import {helpAddress} from "../../help/HelpMarkdown";

/** The reason of a save that was refused because the advanced template cannot be read, or null */
export function templateRefused(error) {
    const response = error && error.response;
    if (response && response.status === 400 && response.data && typeof response.data.message === "string"
        && response.data.message.indexOf("advanced template") >= 0) {
        return response.data.message;
    }
    return null;
}

/** Lines of the form name=value (or name: value) as an object; the first of a name counts */
function pairs(text) {
    const result = {};
    (text || "").split("\n").forEach(line => {
        const at = line.search(/[=:]/);
        if (at > 0) {
            const name = line.substring(0, at).trim();
            if (name && !(name in result)) {
                result[name] = line.substring(at + 1).trim();
            }
        }
    });
    return result;
}

/**
 * The switch "Advanced template" of a mock response, with what it means and, after a save
 * that was refused, the line and the reason.
 */
export class AdvancedTemplateLine extends PureComponent {

    render() {
        return (
            <dl className="row" id="advancedTemplateLine">
                <dt className="col-sm-3 content-title">Advanced template</dt>
                <dd className="col-sm-9">
                    <input type="checkbox" id="usingAdvancedTemplate" aria-label="Advanced template" checked={!!this.props.checked} onChange={this.props.onChange}/>
                    {this.props.checked &&
                        <small className="text-muted d-block" id="advancedTemplateHint">The body is read as a template: <code>{"{{if condition}} … {{else}} … {{end}}"}</code>, <code>{this.props.kind === "grpc" ? "{{for item in jsonPathList('…')}} … {{end}}" : "{{for item in xpathList('…')}} … {{end}}"}</code> and <code>{"{{expression}}"}</code>. It is checked when the response is saved; <em>Try the template</em> shows its answer for a request. See <a href={helpAddress("advanced-templates")} target="_blank" rel="noopener noreferrer">Advanced templates</a> in the Help.</small>}
                    {this.props.error &&
                        <div className="alert alert-danger mt-2" role="alert" id="advancedTemplateError">{this.props.error}</div>}
                </dd>
            </dl>
        );
    }
}

/**
 * Tries the advanced template that is in the page, saved or not, with a request that the
 * user writes: nothing is saved and no mock is called.
 */
export class TryTemplateModal extends PureComponent {

    constructor(props) {
        super(props);
        this.state = {body: "", query: "", path: "", headers: "", answer: null, error: null, working: false};
        this.onTry = this.onTry.bind(this);
    }

    onTry() {
        this.setState({working: true, error: null, answer: null});
        axios
            .post(process.env.PUBLIC_URL + "/api/rest/core/template/try", {
                template: this.props.template || "",
                usingExpressions: !!this.props.usingExpressions,
                body: this.state.body,
                queryParameters: pairs(this.state.query),
                pathParameters: pairs(this.state.path),
                headers: pairs(this.state.headers),
                url: window.location.origin + "/mock"
            })
            .then(response => this.setState({working: false, answer: response.data.answer}))
            .catch(error => {
                const data = error.response && error.response.data;
                this.setState({working: false, error: (data && data.message) || "The template could not be tried"});
            });
    }

    render() {
        const rest = this.props.kind === "rest";
        // The request of a gRPC call is shown as JSON and has metadata, no query or path parameters
        const grpc = this.props.kind === "grpc";
        return (
            <div className="modal fade" id="tryTemplateModal" tabIndex="-1" role="dialog" aria-labelledby="tryTemplateModalLabel" aria-hidden="true">
                <div className="modal-dialog modal-dialog-centered modal-lg" role="document">
                    <div className="modal-content">
                        <div className="modal-header">
                            <h5 className="modal-title" id="tryTemplateModalLabel">Try the template</h5>
                            <button type="button" className="close" data-dismiss="modal" aria-label="Close">
                                <span aria-hidden="true">&times;</span>
                            </button>
                        </div>
                        <div className="modal-body">
                            <p>The answer that the body of this page gives for the request below, as it is now, saved or not. Nothing is saved and the mock is not called.</p>
                            <label htmlFor="tryTemplateBody">{grpc ? "Body of the request, as JSON" : "Body of the request"}</label>
                            <textarea className="form-control" id="tryTemplateBody" rows="8" value={this.state.body}
                                      onChange={event => this.setState({body: event.target.value})}/>
                            {rest && <div className="row mt-2">
                                <div className="col-sm-6">
                                    <label htmlFor="tryTemplateQuery">Query parameters, one <code>name=value</code> per line</label>
                                    <textarea className="form-control" id="tryTemplateQuery" rows="2" value={this.state.query}
                                              onChange={event => this.setState({query: event.target.value})}/>
                                </div>
                                <div className="col-sm-6">
                                    <label htmlFor="tryTemplatePath">Path parameters, one <code>name=value</code> per line</label>
                                    <textarea className="form-control" id="tryTemplatePath" rows="2" value={this.state.path}
                                              onChange={event => this.setState({path: event.target.value})}/>
                                </div>
                            </div>}
                            <label htmlFor="tryTemplateHeaders" className="mt-2">{grpc ? "Metadata" : "Headers"}, one <code>{grpc ? "name: value" : "Name: value"}</code> per line</label>
                            <textarea className="form-control" id="tryTemplateHeaders" rows="2" value={this.state.headers}
                                      onChange={event => this.setState({headers: event.target.value})}/>
                            <hr/>
                            {this.state.error && <div className="alert alert-danger" role="alert" id="tryTemplateError">{this.state.error}</div>}
                            {this.state.answer !== null && <div>
                                <label htmlFor="tryTemplateAnswer">Answer</label>
                                <textarea className="form-control" id="tryTemplateAnswer" rows="10" readOnly value={this.state.answer}/>
                            </div>}
                        </div>
                        <div className="modal-footer">
                            <button className="btn btn-success" id="tryTemplateButton" onClick={this.onTry} disabled={this.state.working}>Try</button>
                            <button className="btn btn-primary" data-dismiss="modal">Close</button>
                        </div>
                    </div>
                </div>
            </div>
        );
    }
}
