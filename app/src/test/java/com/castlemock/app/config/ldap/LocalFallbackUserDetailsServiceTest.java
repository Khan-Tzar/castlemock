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

public class LocalFallbackUserDetailsServiceTest {

    @Test
    public void testEveryLocalUserIsLoaded() {
        final UserDetailsService delegate = Mockito.mock(UserDetailsService.class);
        final UserDetails bob = Mockito.mock(UserDetails.class);
        Mockito.when(delegate.loadUserByUsername("bob")).thenReturn(bob);

        Assertions.assertSame(bob, new LocalFallbackUserDetailsService(delegate, name -> false).loadUserByUsername("bob"));
    }

    @Test
    public void testANameThatIsNotAUserIsNotAnInternalError() {
        final UserDetailsService delegate = Mockito.mock(UserDetailsService.class);
        Mockito.when(delegate.loadUserByUsername("john")).thenThrow(new IllegalArgumentException("Unable to find the following user: john"));
        final LocalFallbackUserDetailsService service = new LocalFallbackUserDetailsService(delegate, name -> false);

        Assertions.assertThrows(UsernameNotFoundException.class, () -> service.loadUserByUsername("john"));
        Assertions.assertThrows(UsernameNotFoundException.class, () -> service.loadUserByUsername(null));
    }

    @Test
    public void testAConnectedUserIsNotALocalUser() {
        final UserDetailsService delegate = Mockito.mock(UserDetailsService.class);
        Mockito.when(delegate.loadUserByUsername("bob")).thenReturn(Mockito.mock(UserDetails.class));
        final LocalFallbackUserDetailsService service = new LocalFallbackUserDetailsService(delegate, "bob"::equals);

        Assertions.assertThrows(UsernameNotFoundException.class, () -> service.loadUserByUsername("bob"));
        Mockito.verify(delegate, Mockito.never()).loadUserByUsername("bob");
    }

}
