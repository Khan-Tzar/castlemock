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

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.List;

public class LocalFallbackUserDetailsServiceTest {

    @Test
    public void testOnlyListedUsersAreLoaded() {
        final UserDetailsService delegate = Mockito.mock(UserDetailsService.class);
        final UserDetails admin = Mockito.mock(UserDetails.class);
        Mockito.when(delegate.loadUserByUsername("Admin")).thenReturn(admin);

        final LocalFallbackUserDetailsService service = new LocalFallbackUserDetailsService(delegate, List.of("admin"));

        Assertions.assertSame(admin, service.loadUserByUsername("Admin"));
        Assertions.assertThrows(UsernameNotFoundException.class, () -> service.loadUserByUsername("john"));
        Assertions.assertThrows(UsernameNotFoundException.class, () -> service.loadUserByUsername(null));
        Mockito.verify(delegate, Mockito.never()).loadUserByUsername("john");
    }

}
