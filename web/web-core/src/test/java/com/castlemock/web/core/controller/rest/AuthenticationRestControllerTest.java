/*
 * Copyright 2020 Karl Dahlgren
 *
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

package com.castlemock.web.core.controller.rest;

import com.castlemock.model.core.ServiceProcessor;
import com.castlemock.model.core.user.User;
import com.castlemock.model.core.user.UserTestBuilder;
import com.castlemock.service.core.user.input.ReadUserByUsernameInput;
import com.castlemock.service.core.user.output.ReadUserByUsernameOutput;
import com.castlemock.web.core.config.JWTEncoderDecoder;
import com.castlemock.web.core.model.authentication.AuthenticationRequestTestBuilder;
import com.castlemock.web.core.model.authentication.AuthenticationRequest;
import com.castlemock.web.core.model.authentication.AuthenticationFailureResponse;
import com.castlemock.web.core.model.authentication.AuthenticationResponse;
import com.castlemock.web.core.model.authentication.LinkLdapAccountRequest;
import com.castlemock.web.core.security.LdapAccountLinkException;
import com.castlemock.web.core.security.LdapAccountLinker;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * @author Karl Dahlgren
 * @since 1.52
 */
class AuthenticationRestControllerTest {

    private ServiceProcessor serviceProcessor;
    private AuthenticationManager authenticationManager;
    private JWTEncoderDecoder jwtEncoderDecoder;
    private AuthenticationRestController authenticationRestController;
    private LdapAccountLinker ldapAccountLinker;
    private ObjectProvider<LdapAccountLinker> ldapAccountLinkerProvider;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setup(){
        this.serviceProcessor = mock(ServiceProcessor.class);
        this.authenticationManager = mock(AuthenticationManager.class);
        this.jwtEncoderDecoder = mock(JWTEncoderDecoder.class);
        this.ldapAccountLinker = mock(LdapAccountLinker.class);
        this.ldapAccountLinkerProvider = mock(ObjectProvider.class);
        this.authenticationRestController = new AuthenticationRestController(serviceProcessor, authenticationManager, jwtEncoderDecoder, ldapAccountLinkerProvider, mock(ObjectProvider.class));

    }

    @Test
    @DisplayName("Login")
    void testLogin(){
        final AuthenticationRequest request = AuthenticationRequestTestBuilder.builder().build();
        final HttpServletResponse httpServletResponse = mock(HttpServletResponse.class);
        final Authentication authentication = mock(Authentication.class);
        final String token = "token";
        final User user = UserTestBuilder.builder().build();

        when(authentication.isAuthenticated()).thenReturn(true);
        when(authenticationManager.authenticate(any())).thenReturn(authentication);
        when(serviceProcessor.process(any())).thenReturn(ReadUserByUsernameOutput.builder()
                .user(user)
                .build());
        when(jwtEncoderDecoder.createToken(any())).thenReturn(token);

        final ResponseEntity<?> responseEntity = authenticationRestController.login(request, httpServletResponse);

        assertNotNull(responseEntity);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        final AuthenticationResponse response = (AuthenticationResponse) responseEntity.getBody();

        assertNotNull(response);
        assertEquals(user.getUsername(), response.getUsername());
        assertEquals(user.getRole(), response.getRole());
        assertEquals(token, response.getToken());

        verify(authentication, times(1)).isAuthenticated();
        verify(authenticationManager, times(1)).authenticate(any());
        verify(serviceProcessor, times(1)).process(any(ReadUserByUsernameInput.class));
        verify(jwtEncoderDecoder, times(1)).createToken(any());
    }

    @Test
    @DisplayName("The login page is told whether the LDAP login is on")
    void testLoginSettings(){
        when(ldapAccountLinkerProvider.getIfAvailable()).thenReturn(null);
        assertFalse(authenticationRestController.loginSettings().getBody().isLdapLogin());
        when(ldapAccountLinkerProvider.getIfAvailable()).thenReturn(ldapAccountLinker);
        assertTrue(authenticationRestController.loginSettings().getBody().isLdapLogin());
    }

    @Test
    @DisplayName("Refused login without LDAP is left to Spring Security")
    void testLoginRefusedWithoutLdap(){
        final AuthenticationRequest request = AuthenticationRequestTestBuilder.builder().build();
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("Bad credentials"));
        when(ldapAccountLinkerProvider.getIfAvailable()).thenReturn(null);

        assertThrows(BadCredentialsException.class,
                () -> authenticationRestController.login(request, mock(HttpServletResponse.class)));
    }

    @Test
    @DisplayName("The account type is read without regard to upper and lower case")
    void testLoginAccountTypeLowerCase(){
        final AuthenticationRequest request = AuthenticationRequestTestBuilder.builder().accountType(" local ").build();
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("Bad credentials"));
        when(ldapAccountLinkerProvider.getIfAvailable()).thenReturn(ldapAccountLinker);

        final ResponseEntity<?> responseEntity = authenticationRestController.login(request, mock(HttpServletResponse.class));

        assertEquals(HttpStatus.UNAUTHORIZED, responseEntity.getStatusCode());
        final org.mockito.ArgumentCaptor<org.springframework.security.core.Authentication> token =
                org.mockito.ArgumentCaptor.forClass(org.springframework.security.core.Authentication.class);
        verify(authenticationManager).authenticate(token.capture());
        assertEquals(LdapAccountLinker.LOCAL_ACCOUNT, token.getValue().getDetails());
    }

    @Test
    @DisplayName("An account type that is not known is refused before anybody is asked")
    void testLoginAccountTypeUnknown(){
        final AuthenticationRequest request = AuthenticationRequestTestBuilder.builder().accountType("internal").build();

        final ResponseEntity<?> responseEntity = authenticationRestController.login(request, mock(HttpServletResponse.class));

        assertEquals(HttpStatus.BAD_REQUEST, responseEntity.getStatusCode());
        assertTrue(String.valueOf(responseEntity.getBody()).contains("LOCAL, DOMAIN"));
        verify(authenticationManager, never()).authenticate(any());
    }

    @Test
    @DisplayName("Refused login with LDAP tells the login page that LDAP is on")
    void testLoginRefusedWithLdap(){
        final AuthenticationRequest request = AuthenticationRequestTestBuilder.builder().build();
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("Bad credentials"));
        when(ldapAccountLinkerProvider.getIfAvailable()).thenReturn(ldapAccountLinker);

        final ResponseEntity<?> responseEntity = authenticationRestController.login(request, mock(HttpServletResponse.class));

        assertEquals(HttpStatus.UNAUTHORIZED, responseEntity.getStatusCode());
        final AuthenticationFailureResponse response = (AuthenticationFailureResponse) responseEntity.getBody();
        assertNotNull(response);
        assertTrue(response.isLdapLogin());
        verify(jwtEncoderDecoder, never()).createToken(any());
    }

    @Test
    @DisplayName("Login of a local user whose name is in LDAP: logged in, connecting is offered")
    void testLoginOffersToConnect(){
        final AuthenticationRequest request = AuthenticationRequestTestBuilder.builder().build();
        final User user = UserTestBuilder.builder().username(request.getUsername()).build();
        final Authentication authentication = mock(Authentication.class);
        when(authentication.isAuthenticated()).thenReturn(true);
        when(authenticationManager.authenticate(any())).thenReturn(authentication);
        when(serviceProcessor.process(any())).thenReturn(ReadUserByUsernameOutput.builder().user(user).build());
        when(jwtEncoderDecoder.createToken(any())).thenReturn("token");
        when(ldapAccountLinkerProvider.getIfAvailable()).thenReturn(ldapAccountLinker);
        when(ldapAccountLinker.isLinkOffered(user.getUsername())).thenReturn(true);

        final ResponseEntity<?> offered = authenticationRestController.login(request, mock(HttpServletResponse.class));
        assertEquals(HttpStatus.OK, offered.getStatusCode());
        assertEquals("token", ((AuthenticationResponse) offered.getBody()).getToken());
        assertEquals(Boolean.TRUE, ((AuthenticationResponse) offered.getBody()).getLdapLinkOffered());

        when(ldapAccountLinker.isLinkOffered(user.getUsername())).thenReturn(false);
        final ResponseEntity<?> notOffered = authenticationRestController.login(request, mock(HttpServletResponse.class));
        assertEquals(HttpStatus.OK, notOffered.getStatusCode());
        assertNull(((AuthenticationResponse) notOffered.getBody()).getLdapLinkOffered());
    }

    @Test
    @DisplayName("Connect LDAP account")
    void testLinkLdapAccount(){
        final User user = UserTestBuilder.builder().username("ldap.name").build();
        when(ldapAccountLinkerProvider.getIfAvailable()).thenReturn(ldapAccountLinker);
        when(ldapAccountLinker.link("local", "local-secret", "ldap.name", "ldap-secret")).thenReturn(user);
        when(jwtEncoderDecoder.createToken(any())).thenReturn("token");

        final ResponseEntity<?> responseEntity = authenticationRestController.linkLdapAccount(
                new LinkLdapAccountRequest("local", "local-secret", "ldap.name", "ldap-secret"), mock(HttpServletResponse.class));

        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());
        final AuthenticationResponse response = (AuthenticationResponse) responseEntity.getBody();
        assertNotNull(response);
        assertEquals("ldap.name", response.getUsername());
        assertEquals(user.getRole(), response.getRole());
        assertEquals("token", response.getToken());
    }

    @Test
    @DisplayName("Connect LDAP account refused")
    void testLinkLdapAccountRefused(){
        when(ldapAccountLinkerProvider.getIfAvailable()).thenReturn(ldapAccountLinker);
        final LinkLdapAccountRequest request = new LinkLdapAccountRequest("local", "local-secret", "ldap.name", "ldap-secret");

        when(ldapAccountLinker.link(any(), any(), any(), any()))
                .thenThrow(new LdapAccountLinkException(LdapAccountLinkException.Reason.LDAP_CREDENTIALS, "refused"))
                .thenThrow(new LdapAccountLinkException(LdapAccountLinkException.Reason.USERNAME_TAKEN, "refused"))
                .thenThrow(new LdapAccountLinkException(LdapAccountLinkException.Reason.LDAP_UNAVAILABLE, "refused"));

        ResponseEntity<?> responseEntity = authenticationRestController.linkLdapAccount(request, mock(HttpServletResponse.class));
        assertEquals(HttpStatus.UNAUTHORIZED, responseEntity.getStatusCode());
        assertEquals("LDAP_CREDENTIALS", ((AuthenticationFailureResponse) responseEntity.getBody()).getReason());
        assertEquals(HttpStatus.CONFLICT, authenticationRestController.linkLdapAccount(request, mock(HttpServletResponse.class)).getStatusCode());
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, authenticationRestController.linkLdapAccount(request, mock(HttpServletResponse.class)).getStatusCode());
        verify(jwtEncoderDecoder, never()).createToken(any());
    }

    @Test
    @DisplayName("Connect LDAP account without LDAP")
    void testLinkLdapAccountWithoutLdap(){
        when(ldapAccountLinkerProvider.getIfAvailable()).thenReturn(null);
        final ResponseEntity<?> responseEntity = authenticationRestController.linkLdapAccount(
                new LinkLdapAccountRequest("local", "local-secret", "ldap.name", "ldap-secret"), mock(HttpServletResponse.class));
        assertEquals(HttpStatus.NOT_FOUND, responseEntity.getStatusCode());
    }

    @Test
    @DisplayName("Logout")
    void testLogout(){
        final HttpServletResponse httpServletResponse = mock(HttpServletResponse.class);
        final ResponseEntity<Void> responseEntity = authenticationRestController.logout(httpServletResponse);
        assertNotNull(responseEntity);
        assertEquals(HttpStatus.OK, responseEntity.getStatusCode());

        verify(httpServletResponse, times(2)).addCookie(any());
    }

}
