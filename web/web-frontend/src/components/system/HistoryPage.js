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
import {Link} from "react-router-dom";
import HistoryPanel from "../project/utility/HistoryPanel";

/**
 * The latest changes of all projects, for administrators.
 */
class HistoryPage extends PureComponent {

    render() {
        return (
            <div>
                <section>
                    <div className="navigation">
                        <nav aria-label="breadcrumb">
                            <ol className="breadcrumb breadcrumb-custom">
                                <li className="breadcrumb-item"><Link to={"/web/system"}>System</Link></li>
                                <li className="breadcrumb-item">History of the changes</li>
                            </ol>
                        </nav>
                    </div>
                    <div className="content-top">
                        <div className="title">
                            <h1>History of the changes</h1>
                        </div>
                    </div>
                    <div className="content-summary">
                        <p>Who changed what and when, in all projects. A deleted project, port, service, operation, method or response is brought back with <em>Restore</em> on the line that deleted it.</p>
                    </div>
                    <HistoryPanel scope="all"/>
                </section>
            </div>
        );
    }
}

export default HistoryPage;
