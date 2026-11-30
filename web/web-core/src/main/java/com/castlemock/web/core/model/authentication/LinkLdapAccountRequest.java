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

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * The local name and password of a user together with the name and password of the LDAP
 * account that the user is connected to.
 */
public class LinkLdapAccountRequest {

    private final String username;
    private final String password;
    private final String ldapUsername;
    private final String ldapPassword;

    @JsonCreator
    public LinkLdapAccountRequest(@JsonProperty("username") final String username,
                                  @JsonProperty("password") final String password,
                                  @JsonProperty("ldapUsername") final String ldapUsername,
                                  @JsonProperty("ldapPassword") final String ldapPassword) {
        this.username = username;
        this.password = password;
        this.ldapUsername = ldapUsername;
        this.ldapPassword = ldapPassword;
    }

    public String getUsername() {
        return username;
    }

    public String getPassword() {
        return password;
    }

    public String getLdapUsername() {
        return ldapUsername;
    }

    public String getLdapPassword() {
        return ldapPassword;
    }

}
