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

/**
 * The local login while the LDAP login is switched on. Every local user signs in with the local
 * password, whether or not LDAP has an account with the same name: the same name does not prove
 * the same person, and some local users (shared, technical) have nobody to be connected to.
 * <p>
 * A user that is connected to LDAP has a local password that nobody knows, so this login never
 * succeeds for it.
 * <p>
 * A name that is not a user is answered with {@link UsernameNotFoundException}, so that the login
 * goes on to LDAP instead of ending as an internal error.
 */
public class LocalFallbackUserDetailsService implements UserDetailsService {

    private final UserDetailsService delegate;

    public LocalFallbackUserDetailsService(final UserDetailsService delegate) {
        this.delegate = Objects.requireNonNull(delegate, "delegate");
    }

    @Override
    public UserDetails loadUserByUsername(final String username) {
        if (username == null) {
            throw new UsernameNotFoundException("No username");
        }
        try {
            return delegate.loadUserByUsername(username);
        } catch (IllegalArgumentException exception) {
            throw new UsernameNotFoundException("Not a local user: " + username);
        }
    }

}
