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


package com.castlemock.web.core.security;

import org.springframework.security.authentication.BadCredentialsException;

import java.io.Serial;
import java.util.Objects;

/**
 * The directory refused the login of a domain account for a reason that the user can do
 * something about, and that is not a wrong password.
 */
public class DomainAccountException extends BadCredentialsException {

    @Serial
    private static final long serialVersionUID = 6140325790184172633L;

    public enum State {
        /** Locked after too many wrong passwords */
        LDAP_ACCOUNT_LOCKED("the domain account is locked"),
        /** The password has expired or must be changed before the next login */
        LDAP_PASSWORD_EXPIRED("the domain password has expired or must be changed"),
        /** The account is disabled or has expired */
        LDAP_ACCOUNT_NOT_ACTIVE("the domain account is disabled or has expired");

        private final String text;

        State(final String text) {
            this.text = text;
        }

        /** For a line of the log */
        public String getText() {
            return text;
        }
    }

    private final State state;

    public DomainAccountException(final State state) {
        super("The login was refused: " + Objects.requireNonNull(state, "state").getText());
        this.state = state;
    }

    public State getState() {
        return state;
    }

}
