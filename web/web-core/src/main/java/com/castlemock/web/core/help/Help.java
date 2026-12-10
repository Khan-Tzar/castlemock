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


package com.castlemock.web.core.help;

import java.util.List;

/**
 * The help of the running version, as the Help page shows it.
 *
 * @param version  The running version
 * @param sections The sections in the order of the help file
 */
public record Help(String version, List<Section> sections) {

    /**
     * One section of the help.
     *
     * @param id       The anchor of the section, the last part of the address /web/help/{id}
     * @param title    The title
     * @param group    The group of the table of contents the section belongs to
     * @param keywords More words the search finds the section by
     * @param markdown The text, in the small subset of markdown that the Help page shows
     */
    public record Section(String id, String title, String group, String keywords, String markdown) {
    }
}
