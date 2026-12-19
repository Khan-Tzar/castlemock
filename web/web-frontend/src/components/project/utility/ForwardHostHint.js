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

const WAIT_MILLIS = 400;

/**
 * Stands below a forwarded endpoint. While the installation limits the hosts that mocks may
 * forward to (CASTLEMOCK_FORWARD_HOSTS), it names the allowed hosts and says at once, while
 * the user types, when the address is not one of them. Without the limit it shows nothing.
 *
 * The address is saved either way: the list is asked when the mock is called.
 */
class ForwardHostHint extends PureComponent {

    constructor(props) {
        super(props);
        this.state = {hosts: [], message: null, checked: ""};
        this.timer = null;
        this.unmounted = false;
    }

    componentDidMount() {
        this.check(0);
    }

    componentDidUpdate(previous) {
        if (previous.endpoint !== this.props.endpoint) {
            this.check(WAIT_MILLIS);
        }
    }

    componentWillUnmount() {
        this.unmounted = true;
        clearTimeout(this.timer);
    }

    check(wait) {
        clearTimeout(this.timer);
        const endpoint = (this.props.endpoint || "").trim();
        this.timer = setTimeout(() => {
            axios
                .get(process.env.PUBLIC_URL + "/api/rest/core/mock/forward/check", {params: {endpoint: endpoint}})
                .then(response => {
                    // An answer for an address that was typed over in the meantime is not shown
                    if (this.unmounted || endpoint !== (this.props.endpoint || "").trim()) {
                        return;
                    }
                    this.setState({
                        hosts: response.data.hosts || [],
                        message: response.data.allowed === false ? response.data.message : null,
                        checked: endpoint
                    });
                })
                .catch(() => {
                    // An older server or no answer: the page stays as it was
                });
        }, wait);
    }

    render() {
        const hosts = this.state.hosts;
        if (hosts.length === 0) {
            return null;
        }
        const everyHost = hosts.indexOf("*") >= 0;
        return (
            <div className="forward-host-hint">
                {this.state.message !== null &&
                    <div className="alert alert-warning mt-2 mb-1" role="alert" data-forward-refused="true">
                        <strong>This address will not be called.</strong> {this.state.message}
                        {this.props.saved !== true &&
                            <span> You can still save it; the mock answers with this message until the host is allowed.</span>}
                    </div>}
                {!this.props.short &&
                    <small className="form-text text-muted" data-forward-hosts="true">
                        {everyHost
                            ? <span>This Castle Mock may forward to every host.</span>
                            : <span>This Castle Mock forwards only to: <code>{hosts.join(", ")}</code>. </span>}
                        {!everyHost &&
                            <span><code>host</code> allows every port, <code>host:8080</code> one port, <code>*.example.com</code> everything
                                under a domain. The team that runs Castle Mock changes the list (<code>CASTLEMOCK_FORWARD_HOSTS</code>).</span>}
                    </small>}
            </div>
        );
    }
}

export default ForwardHostHint;
