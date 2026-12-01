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

package com.castlemock.web.core.model.user;

/**
 * The answer to a request to create a user while the LDAP login is switched on.
 */
public class CreateUserRefusedResponse {

    public static final String LDAP_MESSAGE = "The LDAP login is switched on, the users come from LDAP. "
            + "A new user appears at the first login with the domain account.";

    private final boolean ldapLogin;
    private final String message;

    public CreateUserRefusedResponse(final boolean ldapLogin, final String message) {
        this.ldapLogin = ldapLogin;
        this.message = message;
    }

    /** The users of this installation log in with their LDAP account */
    public boolean isLdapLogin() {
        return ldapLogin;
    }

    public String getMessage() {
        return message;
    }

}
