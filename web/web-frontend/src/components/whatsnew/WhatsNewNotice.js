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
import WhatsNewList, {WHATS_NEW_API} from "./WhatsNewList";

/**
 * After login: what the versions bring that the user has not confirmed yet. "Got it" closes it
 * until a newer version runs; the cross closes it for now, it comes again with the next page load.
 */
class WhatsNewNotice extends PureComponent {

    constructor(props) {
        super(props);
        this.state = {whatsNew: null, open: false};
        this.onGotItClick = this.onGotItClick.bind(this);
    }

    componentDidMount() {
        axios
            .get(WHATS_NEW_API)
            .then(response => {
                const whatsNew = response.data;
                this.setState({whatsNew: whatsNew, open: !!(whatsNew && whatsNew.unseen && whatsNew.unseen.length > 0)});
            })
            .catch(() => {
                // Not logged in yet, or an older server: there is no notice
            });
    }

    onGotItClick() {
        this.setState({open: false});
        axios
            .post(WHATS_NEW_API + "/seen")
            .catch(() => {
                // Shown again at the next login, nothing else is lost
            });
    }

    render() {
        if (!this.state.open) {
            return null;
        }
        return (
            <div>
                <div className="modal fade show" id="whatsNewModal" tabIndex="-1" role="dialog" style={{display: "block"}}
                     aria-labelledby="whatsNewModalLabel" aria-modal="true">
                    <div className="modal-dialog modal-dialog-centered modal-dialog-scrollable modal-lg" role="document">
                        <div className="modal-content">
                            <div className="modal-header">
                                <h5 className="modal-title" id="whatsNewModalLabel">What's new in Castle Mock</h5>
                                <button type="button" className="close" aria-label="Close" id="whatsNewClose"
                                        onClick={() => this.setState({open: false})}>
                                    <span aria-hidden="true">&times;</span>
                                </button>
                            </div>
                            <div className="modal-body">
                                <WhatsNewList releases={this.state.whatsNew.unseen} note={this.state.whatsNew.note}/>
                            </div>
                            <div className="modal-footer">
                                <small className="mr-auto text-muted">You can open it again from the menu, What's new.</small>
                                <button className="btn btn-success" id="whatsNewGotIt" onClick={this.onGotItClick}>Got it</button>
                            </div>
                        </div>
                    </div>
                </div>
                <div className="modal-backdrop fade show"/>
            </div>
        );
    }
}

export default WhatsNewNotice;
