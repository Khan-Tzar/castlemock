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

/*
 * The notice is shown once per login until "Got it": a mark in the browser says that it was shown
 * since the last login, so a new tab (a link "See an example", a page opened again) does not show it
 * once more. The mark is removed at every login, so the notice comes again at the next one.
 * The localStorage of the browser is shared by its tabs; sessionStorage is not, for a tab opened
 * with a link that has rel="noopener".
 */
const KEY = "castlemock.whatsNew.shown";

function read() {
    try {
        return JSON.parse(window.localStorage.getItem(KEY) || "null");
    } catch (error) {
        return null;
    }
}

/** A login has happened: the notice may be shown again */
export function forgetWhatsNewShown() {
    try {
        window.localStorage.removeItem(KEY);
    } catch (error) {
        // Without a storage the notice is shown on every page load, as before
    }
}

export function wasWhatsNewShown(version) {
    const mark = read();
    return !!mark && mark.version === version;
}

export function markWhatsNewShown(version) {
    try {
        window.localStorage.setItem(KEY, JSON.stringify({version: version}));
    } catch (error) {
        // See forgetWhatsNewShown
    }
}
