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

import java.util.Objects;
import java.util.function.Predicate;

/**
 * The local login while the LDAP login is switched on. Every local user signs in with the local
 * password, whether or not LDAP has an account with the same name: the same name does not prove
 * the same person, and some local users (shared, technical) have nobody to be connected to.
 * <p>
 * A user that is connected to LDAP is not a local user here and goes on to LDAP. Its local password
 * is normally one that nobody knows, but an administrator can have set one while LDAP was switched
 * off, and that one must not be a second way in.
 * <p>
 * A name that is not a user is answered with {@link UsernameNotFoundException}, so that the login
 * goes on to LDAP instead of ending as an internal error.
 */
public class LocalFallbackUserDetailsService implements UserDetailsService {

    private final UserDetailsService delegate;
    private final Predicate<String> connected;

    /**
     * @param connected Says whether the user with this name is connected to an LDAP account
     */
    public LocalFallbackUserDetailsService(final UserDetailsService delegate, final Predicate<String> connected) {
        this.delegate = Objects.requireNonNull(delegate, "delegate");
        this.connected = Objects.requireNonNull(connected, "connected");
    }

    @Override
    public UserDetails loadUserByUsername(final String username) {
        if (username == null) {
            throw new UsernameNotFoundException("No username");
        }
        if (connected.test(username)) {
            throw new UsernameNotFoundException("Connected to a domain account: " + username);
        }
        try {
            return delegate.loadUserByUsername(username);
        } catch (IllegalArgumentException exception) {
            throw new UsernameNotFoundException("Not a local user: " + username);
        }
    }

}
