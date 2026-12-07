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


package com.castlemock.repository.history;

/**
 * Told about every change of a stored object of a project, so that the history of the changes
 * can be kept. The file repositories call it; the one that keeps the history implements it.
 */
public interface RepositoryChangeListener {

    /**
     * An object as it is stored: the file of the object and, for the few objects that keep a
     * second file (the content of a WSDL), that content.
     */
    record State(String content, String attachment) {
    }

    /**
     * One change. No state before means the object was created, no state after means it was deleted.
     */
    record Change(String type, String id, State before, State after) {
    }

    /** Brings an object back to a stored state */
    interface Restorer {

        void restore(State state);

        boolean exists(String id);

        /**
         * Reads a state as {@link #restore(State)} would, without writing anything, and gives the
         * file that would be stored; throws when it cannot be read.
         */
        default String check(final State state) {
            return state.content();
        }

        /** Deletes the object, for a project that is loaded from git */
        default void delete(final String id) {
            throw new UnsupportedOperationException("This object cannot be deleted here");
        }
    }

    /** Whether the changes of this type of object are kept. The type is the name of the stored class */
    boolean tracks(String type);

    /** The repository of a type makes itself known when it starts */
    void register(String type, Restorer restorer);

    /** An object that was read from the disk at the start */
    void loaded(String type, Object entity);

    void changed(Change change);
}
