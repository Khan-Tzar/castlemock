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



package com.castlemock.repository.backup;

import java.util.Map;

/**
 * Gets every file repository at its start, so that a backup can read the stored files of a
 * type as they are and put them back. There is none in the tests.
 */
public interface RepositoryStores {

    /**
     * The stored objects of one type.
     */
    interface Store {

        /**
         * The content of the file of every object, by the id of the object.
         */
        Map<String, String> all();

        /**
         * Writes an object from the content of its file: a new object, or over the one with the same id.
         */
        void restore(String content);

        /**
         * The content of the second file of an object, for the few types that have one
         * (the content of a WSDL), else null.
         */
        default String attachment(final String id) {
            return null;
        }

    }

    void register(String type, Store store);

}
