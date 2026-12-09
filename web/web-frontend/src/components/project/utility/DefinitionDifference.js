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
import validateErrorResponse from "../../../utility/HttpResponseValidator";

/**
 * What a newer definition file would change, before it is uploaded: the operations (or methods)
 * that it adds, the ones of the project that it does not have, the ones that it describes
 * differently, and the mock responses that do not match it. The comparison changes nothing.
 *
 * Props: url (the comparison of the project), file (the chosen file) or files (several chosen
 * files, sent together), fields (other form fields), things ("operations" or "methods"),
 * name ("WSDL" or "definition"), scope (a suffix of the ids).
 */
class DefinitionDifference extends PureComponent {

    constructor(props) {
        super(props);
        this.compare = this.compare.bind(this);
        this.state = {difference: null, message: null, comparing: false, compared: null};
    }

    componentDidUpdate(previous) {
        if (previous.file !== this.props.file || previous.files !== this.props.files) {
            // Another file: what is shown belongs to the one before
            this.setState({difference: null, message: null, compared: null});
        }
    }

    compare() {
        const files = this.chosen();
        let data = new FormData();
        files.forEach(file => data.append("file", file));
        Object.keys(this.props.fields || {}).forEach(field => data.append(field, this.props.fields[field]));
        this.setState({comparing: true, message: null});
        axios
            .post(this.props.url, data, {})
            .then(response => {
                this.setState({difference: response.data, comparing: false, compared: files.map(file => file.name).join(", ")});
            })
            .catch(error => {
                this.setState({difference: null, comparing: false});
                if (error.response && error.response.status === 400 && error.response.data && error.response.data.message) {
                    this.setState({message: error.response.data.message});
                    return;
                }
                validateErrorResponse(error);
            });
    }

    /** The chosen files: the one of the prop file, or the ones of the prop files */
    chosen() {
        if (this.props.files) {
            return this.props.files;
        }
        return this.props.file ? [this.props.file] : [];
    }

    /** Several of these can be on one page, each in its own dialog: scope keeps their ids apart */
    id(name) {
        return name + (this.props.scope || "");
    }

    list(title, id, names) {
        if (names.length === 0) {
            return null;
        }
        return (
            <div id={this.id(id)}>
                <strong>{title} ({names.length})</strong>
                <ul>{names.map((name, index) => <li key={index}>{name}</li>)}</ul>
            </div>
        );
    }

    result() {
        const difference = this.state.difference;
        const things = this.props.things || "operations";
        const name = this.props.name || "definition";
        const worse = difference.responsesChecked ? difference.responses.filter(response => !response.before) : [];
        const already = difference.responsesChecked ? difference.responses.filter(response => response.before) : [];
        const nothing = difference.added.length === 0 && difference.removed.length === 0 && difference.changed.length === 0
            && difference.responsesChecked && difference.responses.length === 0;
        return (
            <div className="definition-difference" id={this.id("definitionDifference")}>
                <p className="text-muted">Compared with {this.state.compared}. Nothing was changed. The upload adds
                    the new {things}; it deletes nothing and changes no mock response.</p>
                {nothing && <p className="text-success" id={this.id("definitionDifferenceNone")}>The file adds, removes and changes
                    no {things}, and every mock response matches it.</p>}
                {this.list("Added " + things + ": the upload creates them", "definitionAdded", difference.added)}
                {this.list("Not in the file any more: they stay in the project until you delete them", "definitionRemoved", difference.removed)}
                {difference.changed.length > 0 &&
                    <div id={this.id("definitionChanged")}>
                        <strong>Described differently ({difference.changed.length})</strong>
                        <ul>
                            {difference.changed.map((changed, index) =>
                                <li key={index}>{changed.name}
                                    <ul>{changed.changes.map((change, at) => <li key={at}>{change}</li>)}</ul>
                                </li>)}
                        </ul>
                    </div>}
                {difference.notCompared > 0 &&
                    <p className="text-muted" id={this.id("definitionNotCompared")}>{difference.notCompared} of the {things} of the project
                        could not be compared: the {name} that the project keeps does not describe them.</p>}
                {!difference.responsesChecked &&
                    <p className="text-muted" id={this.id("definitionResponsesNotChecked")}>The mock responses were not checked
                        against the file: {difference.responsesReason}</p>}
                {this.responses("Mock responses that would not match any more", "definitionResponses", worse)}
                {this.responses("Mock responses that do not match now either", "definitionResponsesBefore", already)}
                {difference.responsesMore > 0 && <p className="text-muted">... and {difference.responsesMore} more mock responses that do not match</p>}
                {difference.responsesChecked && difference.responses.length === 0 && !nothing &&
                    <p className="text-success" id={this.id("definitionResponsesMatch")}>All {difference.responsesTotal} mock responses match the file.</p>}
            </div>
        );
    }

    responses(title, id, responses) {
        if (responses.length === 0) {
            return null;
        }
        return (
            <div id={this.id(id)}>
                <strong>{title} ({responses.length})</strong>
                <ul>
                    {responses.map((response, index) =>
                        <li key={index}>
                            <a href={"#" + response.link} target="_blank" rel="noopener noreferrer">{response.name}</a>
                            <ul>
                                {response.problems.map((problem, at) => <li key={at}>{problem}</li>)}
                                {response.more > 0 && <li>... and {response.more} more</li>}
                            </ul>
                        </li>)}
                </ul>
            </div>
        );
    }

    render() {
        return (
            <div className="definition-difference-box">
                <button className="btn btn-outline-primary" type="button" id={this.id("compareDefinitionButton")}
                        disabled={this.chosen().length === 0 || this.state.comparing} onClick={this.compare}>
                    {this.state.comparing ? "Comparing ..." : "Compare with the project"}
                </button>
                <small className="form-text text-muted">Shows what the file would add and which mock responses would
                    not match it. Nothing is changed until you upload.</small>
                {this.state.message && <div className="alert alert-warning" role="alert" style={{whiteSpace: "pre-line"}} id={this.id("definitionDifferenceMessage")}>{this.state.message}</div>}
                {this.state.difference && this.result()}
            </div>
        );
    }
}

export default DefinitionDifference;
