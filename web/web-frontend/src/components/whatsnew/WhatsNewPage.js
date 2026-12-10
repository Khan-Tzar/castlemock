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
import WhatsNewList, {WHATS_NEW_API} from "./WhatsNewList";

/** The notes of every version up to the running one, opened from the menu */
class WhatsNewPage extends PureComponent {

    constructor(props) {
        super(props);
        this.state = {whatsNew: null};
    }

    componentDidMount() {
        axios
            .get(WHATS_NEW_API)
            .then(response => this.setState({whatsNew: response.data}))
            .catch(error => validateErrorResponse(error));
    }

    render() {
        const whatsNew = this.state.whatsNew;
        return (
            <div>
                <section>
                    <div className="navigation">
                    </div>
                    <div className="content-top">
                        <div className="title">
                            <h1>What's new</h1>
                        </div>
                    </div>
                    <div className="content-summary" id="whatsNewPage">
                        {whatsNew && whatsNew.all.length === 0 && !whatsNew.note &&
                            <p>There are no notes for this version.</p>
                        }
                        {whatsNew &&
                            <WhatsNewList releases={whatsNew.all} note={whatsNew.note}/>
                        }
                    </div>
                </section>
            </div>
        );
    }
}

export default WhatsNewPage;
