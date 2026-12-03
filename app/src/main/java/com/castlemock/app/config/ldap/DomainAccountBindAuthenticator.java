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


package com.castlemock.app.config.ldap;

import com.castlemock.web.core.security.DomainAccountException;
import com.castlemock.web.core.security.DomainAccountException.State;
import org.springframework.ldap.core.support.BaseLdapPathContextSource;
import org.springframework.security.ldap.authentication.BindAuthenticator;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A bind authenticator that keeps the reason of a refused bind. Active Directory answers every
 * refused bind with the error 49, and names the reason in the text of the error:
 * <pre>[LDAP: error code 49 - 80090308: LdapErr: DSID-0C090446, comment: AcceptSecurityContext error, data 775, v2580]</pre>
 * A locked, expired or disabled account is told apart from a wrong password, so that the login
 * page can say what to do. Every other refusal stays what it was: a wrong name or password.
 */
public class DomainAccountBindAuthenticator extends BindAuthenticator {

    private static final Pattern DATA = Pattern.compile("\\bdata\\s+([0-9a-fA-F]{3,4})\\b");

    public DomainAccountBindAuthenticator(final BaseLdapPathContextSource contextSource) {
        super(contextSource);
    }

    @Override
    protected void handleBindException(final String userDn, final String username, final Throwable cause) {
        final Optional<State> state = toState(cause);
        if (state.isPresent()) {
            throw new DomainAccountException(state.get());
        }
        super.handleBindException(userDn, username, cause);
    }

    /**
     * @return The state of the account that the error of the directory names, or empty for a
     * wrong password and for everything that is not known
     */
    static Optional<State> toState(final Throwable error) {
        for (Throwable current = error; current != null; current = current.getCause()) {
            final Optional<State> state = toState(current.getMessage());
            if (state.isPresent()) {
                return state;
            }
            if (current.getCause() == current) {
                break;
            }
        }
        return Optional.empty();
    }

    static Optional<State> toState(final String message) {
        if (message == null || !message.contains("error code 49")) {
            return Optional.empty();
        }
        final Matcher matcher = DATA.matcher(message);
        if (!matcher.find()) {
            return Optional.empty();
        }
        return switch (matcher.group(1).toLowerCase()) {
            case "775" -> Optional.of(State.LDAP_ACCOUNT_LOCKED);
            case "532", "773" -> Optional.of(State.LDAP_PASSWORD_EXPIRED);
            case "533", "701" -> Optional.of(State.LDAP_ACCOUNT_NOT_ACTIVE);
            default -> Optional.empty();
        };
    }

}
