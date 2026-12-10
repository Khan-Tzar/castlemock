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

import React from 'react'
import {helpAddress} from "../help/HelpMarkdown";

export const WHATS_NEW_API = process.env.PUBLIC_URL + "/api/rest/core/whatsnew";

/**
 * The notes of the versions, newest first, and the local note of the administrators.
 * Everything is shown as text: a note cannot add markup to the page.
 */
export default function WhatsNewList({releases, note}) {
    return (
        <div className="whats-new-list">
            {(releases || []).map(release => (
                <div key={release.version} className="whats-new-release">
                    <h5>Castle Mock {release.version}</h5>
                    <ul>
                        {release.items.map((item, index) => (
                            <li key={index}>
                                <strong>{item.title}</strong>
                                <div>{item.text}</div>
                                {/* The link is the id of a section of the help of this version */}
                                {item.link && /^[a-z0-9-]+$/.test(item.link) &&
                                    <a href={helpAddress(item.link)} target="_blank" rel="noopener noreferrer">See an example</a>
                                }
                            </li>
                        ))}
                    </ul>
                </div>
            ))}
            {note &&
                <div className="alert alert-info whats-new-note" id="whatsNewNote">
                    <strong>From the team that runs Castle Mock</strong>
                    <div style={{whiteSpace: "pre-line"}}>{note}</div>
                </div>
            }
        </div>
    );
}
