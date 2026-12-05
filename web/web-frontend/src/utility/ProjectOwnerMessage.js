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

import axios from "axios";

/**
 * A change that was refused because only the owner team changes the project is answered 403 with
 * a message that names the owner team. The message is shown at the top of the page, whichever
 * page and button the change was made with.
 */
function show(message) {
    let box = document.getElementById("projectOwnerMessage");
    if (!box) {
        box = document.createElement("div");
        box.id = "projectOwnerMessage";
        box.className = "alert alert-danger project-owner-message";
        box.setAttribute("role", "alert");
        document.body.appendChild(box);
    }
    box.textContent = message;
    const close = document.createElement("button");
    close.type = "button";
    close.className = "close";
    close.setAttribute("aria-label", "Close");
    close.textContent = "×";
    close.onclick = () => box.remove();
    box.appendChild(close);
    window.clearTimeout(show.timer);
    show.timer = window.setTimeout(() => box.remove(), 20000);
}

function installProjectOwnerMessage() {
    axios.interceptors.response.use(response => response, error => {
        const response = error && error.response;
        if (response && response.status === 403 && response.data && response.data.code === "PROJECT_OWNER") {
            show(response.data.message);
        }
        return Promise.reject(error);
    });
}

export default installProjectOwnerMessage;
