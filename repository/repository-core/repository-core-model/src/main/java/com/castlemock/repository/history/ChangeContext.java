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

import java.util.UUID;

/**
 * What is being done in the current thread while objects are saved and deleted: the name of the
 * service that was asked and one id for everything that it changes. The history uses it to tell
 * an import from a manual change and to know which objects were deleted together.
 */
public final class ChangeContext {

    public record Call(String operation, String batch, boolean restore) {
    }

    private static final ThreadLocal<Call> CURRENT = new ThreadLocal<>();

    private ChangeContext() {
    }

    /**
     * Starts a call when none is going on. A service that is asked by another service stays
     * inside the call of the first one.
     *
     * @return true when the call was started here and has to be ended by the caller
     */
    public static boolean begin(final String operation, final boolean restore) {
        if (CURRENT.get() != null) {
            return false;
        }
        CURRENT.set(new Call(operation, UUID.randomUUID().toString(), restore));
        return true;
    }

    public static void end() {
        CURRENT.remove();
    }

    /** The call that is going on, or null */
    public static Call current() {
        return CURRENT.get();
    }
}
