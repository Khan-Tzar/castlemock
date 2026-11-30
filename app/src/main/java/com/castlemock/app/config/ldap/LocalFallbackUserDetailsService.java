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
 * While the LDAP login is switched on, only the listed local users can log in with their
 * local password. They are the way in when the LDAP server cannot be reached.
 */
public class LocalFallbackUserDetailsService implements UserDetailsService {

    private final UserDetailsService delegate;
    private final Set<String> localUsers = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

    public LocalFallbackUserDetailsService(final UserDetailsService delegate, final Collection<String> localUsers) {
        this.delegate = Objects.requireNonNull(delegate, "delegate");
        localUsers.stream()
                .map(String::trim)
                .filter(username -> !username.isEmpty())
                .forEach(this.localUsers::add);
    }

    @Override
    public UserDetails loadUserByUsername(final String username) {
        if (username == null || !localUsers.contains(username.trim())) {
            throw new UsernameNotFoundException("Not a local user: " + username);
        }
        return delegate.loadUserByUsername(username);
    }

}
