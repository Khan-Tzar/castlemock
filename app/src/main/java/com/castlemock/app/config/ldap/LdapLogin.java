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

import java.util.Objects;

/**
 * The LDAP login, for the security configuration, which puts its provider into the authentication
 * manager of Castle Mock itself. It is not published as an AuthenticationProvider bean on purpose:
 * Spring Security would put such a bean into its global authentication manager as well, which
 * Castle Mock does not use, and warn about it at every start.
 */
public record LdapLogin(LdapUserAuthenticationProvider provider) {

    public LdapLogin {
        Objects.requireNonNull(provider, "provider");
    }
}
