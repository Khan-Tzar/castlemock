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
 * What of a saved mock response does not match the definition of the project. It is information:
 * the response is saved and answered as it is.
 *
 * Props: url (the check of the mock response), version (changes when the response was saved),
 * name (WSDL), onChecked (gets the answer of the check).
 */
class DefinitionProblems extends PureComponent {

    constructor(props) {
        super(props);
        this.state = {check: null};
    }

    componentDidMount() {
        this.load();
    }

    componentDidUpdate(previous) {
        if (previous.version !== this.props.version || previous.url !== this.props.url) {
            this.load();
        }
    }

    load() {
        axios
            .get(this.props.url)
            .then(response => {
                this.setState({check: response.data});
                if (this.props.onChecked) {
                    this.props.onChecked(response.data);
                }
            })
            .catch(() => {
                if (this.props.onChecked) {
                    this.props.onChecked(null);
                }
            });
    }

    render() {
        const check = this.state.check;
        const name = this.props.name || "definition";
        if (!check) {
            return null;
        }
        if (!check.checked && check.none) {
            // A project without a definition file: there is nothing to say on every mock response
            return null;
        }
        if (!check.checked) {
            return <p className="text-muted definition-problems" id="definitionProblems">Not checked against the {name}: {check.reason}</p>;
        }
        if (check.problems.length === 0) {
            return <p className="text-success definition-problems" id="definitionProblems">The saved response matches the {name}.</p>;
        }
        return (
            <div className="alert alert-warning definition-problems" role="alert" id="definitionProblems">
                <strong>The saved response does not match the {name}.</strong> It is answered as it is.
                <ul>
                    {check.problems.map((problem, index) => <li key={index}>{problem}</li>)}
                    {check.more > 0 && <li>... and {check.more} more</li>}
                </ul>
            </div>
        );
    }
}

export default DefinitionProblems;
