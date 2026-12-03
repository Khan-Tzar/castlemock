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

import java.util.Objects;

public class LdapAccountLinkException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public enum Reason {
        /** The local name or password is wrong, or the user does not have to be connected */
        LOCAL_CREDENTIALS,
        /** LDAP did not accept the name and password of the LDAP account */
        LDAP_CREDENTIALS,
        /** The LDAP account is locked after too many wrong passwords */
        LDAP_ACCOUNT_LOCKED,
        /** The password of the LDAP account has expired or must be changed */
        LDAP_PASSWORD_EXPIRED,
        /** The LDAP account is disabled or has expired */
        LDAP_ACCOUNT_NOT_ACTIVE,
        /** The LDAP server cannot be reached */
        LDAP_UNAVAILABLE,
        /** Another user of Castle Mock already has the name of the LDAP account */
        USERNAME_TAKEN
    }

    private final Reason reason;

    public LdapAccountLinkException(final Reason reason, final String message) {
        super(message);
        this.reason = Objects.requireNonNull(reason, "reason");
    }

    public Reason getReason() {
        return reason;
    }

}
