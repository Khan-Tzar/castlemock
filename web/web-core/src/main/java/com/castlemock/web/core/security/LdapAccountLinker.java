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

import com.castlemock.model.core.user.User;

/**
 * Connects a local user to an LDAP account. It only exists while the LDAP login is switched on.
 * <p>
 * A local user that is not connected yet cannot log in any more. The user proves who they are
 * with the local name and password, gives the name and password of the LDAP account, and the
 * local record is renamed to the LDAP name. The record itself, its role and its status stay.
 */
public interface LdapAccountLinker {

    /** The choice "Domain account" of the login page */
    String DOMAIN_ACCOUNT = "DOMAIN";

    /** The choice "Local account" of the login page. LDAP is not asked for such a login */
    String LOCAL_ACCOUNT = "LOCAL";

    /**
     * @return true when the name is one of the users that keep their local login
     */
    boolean isLocalUser(String username);

    /**
     * @return true when the name and password belong to an active local user that still has to
     * be connected to an LDAP account
     */
    boolean isLinkRequired(String username, String password);

    /**
     * Connects the local user to the LDAP account.
     *
     * @return The user after the change, with the LDAP name as username
     * @throws LdapAccountLinkException When the user cannot be connected
     */
    User link(String username, String password, String ldapUsername, String ldapPassword);

}
