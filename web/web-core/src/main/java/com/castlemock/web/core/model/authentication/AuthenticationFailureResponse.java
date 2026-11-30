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

package com.castlemock.web.core.model.authentication;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * The answer to a refused login while the LDAP login is switched on.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AuthenticationFailureResponse {

    private final boolean ldapLogin;
    private final boolean ldapLinkRequired;
    private final String reason;

    public AuthenticationFailureResponse(final boolean ldapLogin, final boolean ldapLinkRequired, final String reason) {
        this.ldapLogin = ldapLogin;
        this.ldapLinkRequired = ldapLinkRequired;
        this.reason = reason;
    }

    /** The users of this installation log in with their LDAP account */
    public boolean isLdapLogin() {
        return ldapLogin;
    }

    /** The local name and password were right, the user has to be connected to an LDAP account first */
    public boolean isLdapLinkRequired() {
        return ldapLinkRequired;
    }

    /** Why the user could not be connected to the LDAP account */
    public String getReason() {
        return reason;
    }

}
