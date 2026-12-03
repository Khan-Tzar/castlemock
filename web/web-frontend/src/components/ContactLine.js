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

/**
 * The contact of the team that runs Castle Mock: "Contact: DevOps, devops@example.com".
 * Nothing is shown while no contact is set. The address is text that can be copied, the
 * envelope next to it opens the mail program.
 */
class ContactLine extends PureComponent {

    constructor(props) {
        super(props);
        this.state = {
            name: "",
            email: ""
        };
    }

    componentDidMount() {
        axios
            .get(process.env.PUBLIC_URL + "/api/rest/core/contact")
            .then(response => {
                this.setState({
                    name: response.data.name || "",
                    email: response.data.email || ""
                });
            })
            .catch(() => {
                // The page works without a contact
            });
    }

    render() {
        if (this.state.name === "" && this.state.email === "") {
            return null;
        }
        return (
            <span className="contact-line" id={this.props.id}>
                Contact: {this.state.name}{this.state.name !== "" && this.state.email !== "" ? ", " : ""}
                {this.state.email !== "" &&
                    <span>
                        <span className="contact-email">{this.state.email}</span>
                        {" "}<a href={"mailto:" + this.state.email} title="Write an e-mail" className="contact-mail">&#9993;</a>
                    </span>
                }
                {this.props.role === "READER" &&
                    <span className="contact-rights">. To get more rights, write to the contact above</span>
                }
            </span>
        );
    }
}

export default ContactLine;
