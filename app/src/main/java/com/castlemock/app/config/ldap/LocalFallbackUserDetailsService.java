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

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Collection;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * The local login while the LDAP login is switched on. A local password is accepted for:
 * <ul>
 * <li>the listed local users (<code>castlemock.ldap.local.users</code>), whatever LDAP says. They are
 * the way in when the LDAP server cannot be reached;</li>
 * <li>the other local users, as long as LDAP has no account with their name. They existed before
 * LDAP was switched on and have nothing to move to.</li>
 * </ul>
 * A local user whose name is in LDAP signs in with the domain account instead. When the LDAP server
 * does not answer it is not known whether the name is there, and the local password is accepted.
 * <p>
 * A user that is connected to LDAP has a local password that nobody knows, so this login never
 * succeeds for it.
 */
public class LocalFallbackUserDetailsService implements UserDetailsService {

    private final UserDetailsService delegate;
    private final LdapUserLookup userLookup;
    private final Set<String> localUsers = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

    public LocalFallbackUserDetailsService(final UserDetailsService delegate, final Collection<String> localUsers,
                                           final LdapUserLookup userLookup) {
        this.delegate = Objects.requireNonNull(delegate, "delegate");
        this.userLookup = Objects.requireNonNull(userLookup, "userLookup");
        localUsers.stream()
                .map(String::trim)
                .filter(username -> !username.isEmpty())
                .forEach(this.localUsers::add);
    }

    @Override
    public UserDetails loadUserByUsername(final String username) {
        if (username == null) {
            throw new UsernameNotFoundException("No username");
        }
        if (localUsers.contains(username.trim())) {
            return delegate.loadUserByUsername(username);
        }
        // First the local user: LDAP is not asked about names that are not users here
        final UserDetails user;
        try {
            user = delegate.loadUserByUsername(username);
        } catch (IllegalArgumentException exception) {
            throw new UsernameNotFoundException("Not a local user: " + username);
        }
        if (userLookup.find(username) == LdapUserLookup.Result.FOUND) {
            throw new UsernameNotFoundException("The user has an account in LDAP and signs in with it: " + username);
        }
        return user;
    }

}
