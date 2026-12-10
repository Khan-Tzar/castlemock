/*
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */


package com.castlemock.web.core.whatsnew;

import java.util.List;

/**
 * What the "What's new" notice of one user shows.
 *
 * @param version The running version
 * @param unseen  The versions the user has not confirmed yet, newest first; empty when there is nothing to show
 * @param all     The notes of every version up to the running one, newest first, for the page "What's new"
 * @param note    The local note of the administrators, empty when there is none
 */
public record WhatsNew(String version, List<Release> unseen, List<Release> all, String note) {

    /**
     * The notes of one version.
     *
     * @param version The version, for example 2.2
     * @param items   What the version brings, a few lines each
     */
    public record Release(String version, List<Item> items) {
    }

    /**
     * One new feature.
     *
     * @param title A few words
     * @param text  A few lines on what it does
     * @param link  The address of a page with an example, or empty
     */
    public record Item(String title, String text, String link) {
    }
}
