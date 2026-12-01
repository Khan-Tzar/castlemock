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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.List;

public class LocalFallbackUserDetailsServiceTest {

    private UserDetailsService delegate;
    private LdapUserLookup lookup;
    private LocalFallbackUserDetailsService service;

    @BeforeEach
    public void setup() {
        delegate = Mockito.mock(UserDetailsService.class);
        lookup = Mockito.mock(LdapUserLookup.class);
        service = new LocalFallbackUserDetailsService(delegate, List.of("admin"), lookup);
    }

    @Test
    public void testListedUserIsLoadedWithoutAskingLdap() {
        final UserDetails admin = Mockito.mock(UserDetails.class);
        Mockito.when(delegate.loadUserByUsername("Admin")).thenReturn(admin);

        Assertions.assertSame(admin, service.loadUserByUsername("Admin"));
        Mockito.verifyNoInteractions(lookup);
    }

    @Test
    public void testLocalUserWithoutAnLdapAccountIsLoaded() {
        final UserDetails carl = Mockito.mock(UserDetails.class);
        Mockito.when(delegate.loadUserByUsername("carl")).thenReturn(carl);
        Mockito.when(lookup.find("carl")).thenReturn(LdapUserLookup.Result.NOT_FOUND);

        Assertions.assertSame(carl, service.loadUserByUsername("carl"));
    }

    @Test
    public void testLocalUserWithAnLdapAccountIsRefused() {
        Mockito.when(delegate.loadUserByUsername("bob")).thenReturn(Mockito.mock(UserDetails.class));
        Mockito.when(lookup.find("bob")).thenReturn(LdapUserLookup.Result.FOUND);

        Assertions.assertThrows(UsernameNotFoundException.class, () -> service.loadUserByUsername("bob"));
    }

    @Test
    public void testLocalUserIsLoadedWhenLdapDoesNotAnswer() {
        final UserDetails bob = Mockito.mock(UserDetails.class);
        Mockito.when(delegate.loadUserByUsername("bob")).thenReturn(bob);
        Mockito.when(lookup.find("bob")).thenReturn(LdapUserLookup.Result.UNAVAILABLE);

        Assertions.assertSame(bob, service.loadUserByUsername("bob"));
    }

    @Test
    public void testLdapIsNotAskedAboutANameThatIsNotAUser() {
        Mockito.when(delegate.loadUserByUsername("john")).thenThrow(new IllegalArgumentException("Unable to find the following user: john"));

        Assertions.assertThrows(UsernameNotFoundException.class, () -> service.loadUserByUsername("john"));
        Assertions.assertThrows(UsernameNotFoundException.class, () -> service.loadUserByUsername(null));
        Mockito.verifyNoInteractions(lookup);
    }

}
