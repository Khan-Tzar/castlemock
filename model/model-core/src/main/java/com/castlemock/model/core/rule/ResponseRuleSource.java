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

package com.castlemock.model.core.rule;

/**
 * Where a rule reads the value of a request.
 */
public enum ResponseRuleSource {
    /** An element or attribute of an XML body, by an XPath */
    XPATH,
    /** A field of a JSON body, by a JSON path */
    JSON_PATH,
    /** A query parameter, by its name */
    QUERY_PARAMETER
}
