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

import React, {PureComponent} from 'react'
import axios from "axios";
import validateErrorResponse from "../../utility/HttpResponseValidator";
import HelpMarkdown, {helpAddress} from "./HelpMarkdown";
import '../../css/Help.css';

/**
 * The help that comes with the running version: a table of contents, a search field that keeps
 * the sections with all the typed words, and one address per section (/web/help/{id}).
 */
class HelpPage extends PureComponent {

    constructor(props) {
        super(props);
        this.state = {help: null, search: ""};
        this.show = this.show.bind(this);
    }

    componentDidMount() {
        axios
            .get(process.env.PUBLIC_URL + "/api/rest/core/help")
            .then(response => this.setState({help: response.data}, this.show))
            .catch(error => validateErrorResponse(error));
    }

    componentDidUpdate(previous) {
        if (previous.match.params.section !== this.props.match.params.section) {
            // A link to a section that the search hides must still arrive
            this.setState({search: ""}, this.show);
        }
    }

    show() {
        const section = this.props.match.params.section;
        const element = section ? document.getElementById("help-" + section) : null;
        if (element) {
            element.scrollIntoView();
        } else {
            window.scrollTo(0, 0);
        }
    }

    found() {
        const sections = this.state.help ? this.state.help.sections : [];
        const words = this.state.search.toLowerCase().split(/\s+/).filter(word => word !== "");
        if (words.length === 0) {
            return sections;
        }
        return sections.filter(section => {
            const text = (section.title + " " + section.group + " " + section.keywords + " " + section.markdown).toLowerCase();
            return words.every(word => text.includes(word));
        });
    }

    render() {
        const found = this.found();
        const all = this.state.help ? this.state.help.sections.length : 0;
        const groups = [];
        found.forEach(section => {
            if (groups.length === 0 || groups[groups.length - 1].name !== section.group) {
                groups.push({name: section.group, sections: []});
            }
            groups[groups.length - 1].sections.push(section);
        });
        return (
            <div>
                <section>
                    <div className="navigation">
                    </div>
                    <div className="content-top">
                        <div className="title">
                            <h1>Help</h1>
                        </div>
                    </div>
                    <div className="content-summary help-page" id="helpPage">
                        <div className="help-contents" id="helpContents">
                            <input type="search" className="form-control" id="helpSearch" placeholder="Search the help"
                                   aria-label="Search the help" value={this.state.search}
                                   onChange={event => this.setState({search: event.target.value})}/>
                            {this.state.search.trim() !== "" &&
                                <small className="text-muted d-block mt-1" id="helpSearchCount">
                                    {found.length === 0 ? "No section has these words" : found.length + " of " + all + " sections"}
                                </small>
                            }
                            {groups.map(group => (
                                <div key={group.name} className="help-contents-group">
                                    {group.name && <div className="help-contents-title">{group.name}</div>}
                                    <ul>
                                        {group.sections.map(section => (
                                            <li key={section.id}>
                                                {/* The same address again does not change the page, so it is scrolled here */}
                                                <a href={helpAddress(section.id)} onClick={() => {
                                                    const element = document.getElementById("help-" + section.id);
                                                    if (element) {
                                                        element.scrollIntoView();
                                                    }
                                                }}>{section.title}</a>
                                            </li>
                                        ))}
                                    </ul>
                                </div>
                            ))}
                        </div>
                        <div className="help-sections" id="helpSections">
                            {this.state.help && all === 0 &&
                                <p>This version comes without help.</p>
                            }
                            {found.map(section => (
                                <div key={section.id} className="help-section" id={"help-" + section.id}>
                                    <h2>
                                        {section.title}
                                        <a className="help-anchor" href={helpAddress(section.id)} title="The address of this section">#</a>
                                    </h2>
                                    <HelpMarkdown markdown={section.markdown} idPrefix={section.id}/>
                                </div>
                            ))}
                        </div>
                    </div>
                </section>
            </div>
        );
    }
}

export default HelpPage;
