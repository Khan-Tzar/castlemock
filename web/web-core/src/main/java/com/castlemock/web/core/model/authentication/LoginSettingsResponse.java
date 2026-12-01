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

package com.castlemock.web.core.model.authentication;

/**
 * What the login page has to know before anybody is logged in.
 */
public class LoginSettingsResponse {

    private final boolean ldapLogin;
    private final boolean ldapPhoto;
    private final boolean ldapTeam;

    public LoginSettingsResponse(final boolean ldapLogin) {
        this(ldapLogin, false, false);
    }

    public LoginSettingsResponse(final boolean ldapLogin, final boolean ldapPhoto, final boolean ldapTeam) {
        this.ldapLogin = ldapLogin;
        this.ldapPhoto = ldapPhoto;
        this.ldapTeam = ldapTeam;
    }

    /** The users of this installation log in with their LDAP account */
    public boolean isLdapLogin() {
        return ldapLogin;
    }

    /** The photo of a user is read from LDAP, the pages show it */
    public boolean isLdapPhoto() {
        return ldapPhoto;
    }

    /** The team of a user is read from LDAP, the pages show it */
    public boolean isLdapTeam() {
        return ldapTeam;
    }

}
