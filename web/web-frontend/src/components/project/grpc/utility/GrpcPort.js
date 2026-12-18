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

// Where the mocks of all gRPC projects are called: the port that the server says it has open.
// With an example of a call when the full name of a method is given
class GrpcPort extends PureComponent {

    constructor(props) {
        super(props);
        this.state = {port: undefined, tls: false};
    }

    componentDidMount() {
        axios
            .get(process.env.PUBLIC_URL + "/api/rest/grpc/server")
            .then(response => this.setState({port: response.data.port, tls: response.data.tls === true}))
            .catch(() => this.setState({port: undefined}));
    }

    render() {
        const port = this.state.port;
        if (port === 0) {
            return (
                <span id="grpcPortOff" className="text-danger">The gRPC mocks are off on this server: it has no gRPC port open.
                    The administrator of the server sets the port with CASTLEMOCK_GRPC_PORT.</span>
            );
        }
        return (
            <span>
                <span id="grpcPort">The gRPC port of the server{port === undefined ? "" : ": " + port}, {this.state.tls ? "with TLS" : "plain text"}. </span>
                {this.props.children}
                {this.props.fullName !== undefined && port !== undefined &&
                    <div><code id="grpcMethodExample" style={{userSelect: "all"}}>{"grpcurl " + (this.state.tls ? "" : "-plaintext ") + "-d '{}' " + window.location.hostname + ":" + port + " " + this.props.fullName}</code></div>
                }
            </span>
        );
    }
}

export default GrpcPort;
