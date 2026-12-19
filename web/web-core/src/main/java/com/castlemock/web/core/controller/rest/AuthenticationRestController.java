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
import com.castlemock.service.core.user.input.ReadUserByUsernameInput;
import com.castlemock.service.core.user.output.ReadUserByUsernameOutput;
import com.castlemock.web.core.config.JWTEncoderDecoder;
import com.castlemock.web.core.model.authentication.AuthenticationFailureResponse;
import com.castlemock.web.core.model.authentication.AuthenticationRequest;
import com.castlemock.web.core.model.authentication.AuthenticationResponse;
import com.castlemock.web.core.model.authentication.LinkLdapAccountRequest;
import com.castlemock.web.core.model.authentication.LoginSettingsResponse;
import com.castlemock.web.core.monitoring.MockMetrics;
import com.castlemock.web.core.security.DomainAccountException;
import com.castlemock.web.core.security.LdapAccountLinkException;
import com.castlemock.web.core.security.LdapAccountLinker;
import com.castlemock.web.core.security.UserDirectoryDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

@Controller
@RequestMapping("/api/rest/core")
@Tag(name="Core - Authentication", description="REST Operations for Castle Mock Core")
public class AuthenticationRestController extends AbstractRestController {

    private static final Logger LOGGER = LoggerFactory.getLogger(AuthenticationRestController.class);
    private MockMetrics mockMetrics;

    private final AuthenticationManager authenticationManager;
    private final JWTEncoderDecoder jwtEncoderDecoder;
    private final ObjectProvider<LdapAccountLinker> ldapAccountLinker;
    // The photo and the team from the directory, only there while the LDAP login is switched on
    private final ObjectProvider<UserDirectoryDetails> userDirectoryDetails;

    @Autowired
    public AuthenticationRestController(final ServiceProcessor serviceProcessor,
                                        final AuthenticationManager authenticationManager,
                                        final JWTEncoderDecoder jwtEncoderDecoder,
                                        final ObjectProvider<LdapAccountLinker> ldapAccountLinker,
                                        final ObjectProvider<UserDirectoryDetails> userDirectoryDetails){
        super(serviceProcessor);
        this.ldapAccountLinker = Objects.requireNonNull(ldapAccountLinker, "ldapAccountLinker");
        this.userDirectoryDetails = Objects.requireNonNull(userDirectoryDetails, "userDirectoryDetails");
        this.authenticationManager = Objects.requireNonNull(authenticationManager, "authenticationManager");
        this.jwtEncoderDecoder = Objects.requireNonNull(jwtEncoderDecoder, "jwtEncoderDecoder");
    }

    /**
     * Authenticate user
     * @return Token upon successfully authenticating the user.
     */
    @Operation(summary =  "Login", description = "Authenticate user")
    @RequestMapping(method = RequestMethod.POST, value = "/login")
    public @ResponseBody ResponseEntity<?> login(@RequestBody final AuthenticationRequest request, final HttpServletResponse httpServletResponse) {
        // The account type is read without regard to upper and lower case. A value that is not
        // known is refused here, before any password is sent anywhere
        final String accountType = request.getAccountType()
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .map(value -> value.toUpperCase(java.util.Locale.ROOT))
                .orElse(null);
        if (accountType != null && !LdapAccountLinker.LOCAL_ACCOUNT.equals(accountType)
                && !LdapAccountLinker.DOMAIN_ACCOUNT.equals(accountType)) {
            LOGGER.warn("Login refused for the user {}: the account type is not known", printable(request.getUsername()));
            return ResponseEntity.badRequest()
                    .body(java.util.Map.of("message", "Unknown accountType. Allowed values: "
                            + LdapAccountLinker.LOCAL_ACCOUNT + ", " + LdapAccountLinker.DOMAIN_ACCOUNT));
        }
        final Authentication authentication;
        try {
            final UsernamePasswordAuthenticationToken token =
                    new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword());
            // The choice of the login page, "LOCAL" keeps the password away from the LDAP server
            token.setDetails(accountType);
            authentication = authenticationManager.authenticate(token);
        } catch (AuthenticationException exception) {
            final LdapAccountLinker linker = ldapAccountLinker.getIfAvailable();
            if (mockMetrics != null) {
                // A refused login is counted where it was tried: against LDAP or against the local users
                final boolean ldap = linker != null && !linker.isLocalUser(request.getUsername())
                        && !LdapAccountLinker.LOCAL_ACCOUNT.equals(accountType);
                mockMetrics.recordLogin(ldap ? "ldap" : "local", false);
            }
            if (linker == null) {
                LOGGER.warn("Login refused for the user {}: {}", printable(request.getUsername()), printable(exception.getMessage()));
                throw exception;
            }
            if (exception instanceof DomainAccountException domainAccount) {
                // The LDAP login has written the reason in the line before this one
                LOGGER.warn("Login refused for the user {}: {}", printable(request.getUsername()), domainAccount.getState().getText());
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(new AuthenticationFailureResponse(true, domainAccount.getState().name()));
            }
            if (linker.isLocalUser(request.getUsername())) {
                LOGGER.warn("Login refused for the user {}: it has a local login and the local password is wrong", printable(request.getUsername()));
            } else if (LdapAccountLinker.LOCAL_ACCOUNT.equals(accountType)) {
                LOGGER.warn("Login refused for the user {}: \"Local account\" was chosen, so LDAP was not asked, and the local password is wrong, the user does not exist or it is connected to a domain account",
                        printable(request.getUsername()));
            } else {
                // The LDAP login has written the reason in the line before this one
                LOGGER.warn("Login refused for the user {}: {}", printable(request.getUsername()), printable(exception.getMessage()));
            }
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new AuthenticationFailureResponse(true, null));
        }
        if(authentication.isAuthenticated()){
            final ReadUserByUsernameOutput output = serviceProcessor.process(ReadUserByUsernameInput.builder()
                    .username(request.getUsername())
                    .build());

            if (output.getUser().isEmpty()) {
                return ResponseEntity.notFound().build();
            }

            final User user = output.getUser().get();
            LOGGER.info("The user {} logged in", user.getUsername());
            if (mockMetrics != null) {
                mockMetrics.recordLogin(user.getLdapLinked().isPresent() ? "ldap" : "local", true);
            }
            // A local user whose name is also in LDAP: the login page offers to connect the two.
            // The user is logged in already, the offer can be passed by
            final LdapAccountLinker linker = ldapAccountLinker.getIfAvailable();
            final boolean linkOffered = linker != null && linker.isLinkOffered(user.getUsername());
            return ResponseEntity.ok(createSession(user, httpServletResponse, linkOffered));
        }

        LOGGER.warn("Login refused for the user {}", printable(request.getUsername()));
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }

    /**
     * What the login page has to know before anybody is logged in.
     * @return Whether the users log in with their LDAP account.
     */
    @Operation(summary =  "Login settings", description = "Tells the login page whether the LDAP login is switched on")
    @RequestMapping(method = RequestMethod.GET, value = "/login/settings")
    public @ResponseBody ResponseEntity<LoginSettingsResponse> loginSettings() {
        final UserDirectoryDetails details = userDirectoryDetails.getIfAvailable();
        return ResponseEntity.ok(new LoginSettingsResponse(ldapAccountLinker.getIfAvailable() != null,
                details != null && details.isPhotoEnabled(), details != null && details.isTeamEnabled()));
    }

    /**
     * Connect a local user to an LDAP account and log the user in.
     * @return Token upon successfully connecting the user.
     */
    @Operation(summary =  "Connect LDAP account",
            description = "Connect a local user to an LDAP account and log in. Only available while the LDAP login is switched on.")
    @RequestMapping(method = RequestMethod.POST, value = "/login/link")
    public @ResponseBody ResponseEntity<?> linkLdapAccount(@RequestBody final LinkLdapAccountRequest request, final HttpServletResponse httpServletResponse) {
        final LdapAccountLinker linker = ldapAccountLinker.getIfAvailable();
        if (linker == null) {
            return ResponseEntity.notFound().build();
        }

        try {
            final User user = linker.link(request.getUsername(), request.getPassword(),
                    request.getLdapUsername(), request.getLdapPassword());
            return ResponseEntity.ok(createSession(user, httpServletResponse, false));
        } catch (LdapAccountLinkException exception) {
            LOGGER.warn("The local user {} was not connected to the LDAP account {}: {} ({})",
                    printable(request.getUsername()), printable(request.getLdapUsername()),
                    printable(exception.getMessage()), exception.getReason());
            final HttpStatus status = switch (exception.getReason()) {
                case LOCAL_CREDENTIALS, LDAP_CREDENTIALS, LDAP_ACCOUNT_LOCKED, LDAP_PASSWORD_EXPIRED,
                     LDAP_ACCOUNT_NOT_ACTIVE -> HttpStatus.UNAUTHORIZED;
                case LDAP_UNAVAILABLE -> HttpStatus.SERVICE_UNAVAILABLE;
                case USERNAME_TAKEN -> HttpStatus.CONFLICT;
            };
            return ResponseEntity.status(status)
                    .body(new AuthenticationFailureResponse(true, exception.getReason().name()));
        }
    }

    /** The numbers for the monitoring. Not set in tests that build the controller by hand */
    @Autowired(required = false)
    public void setMockMetrics(final MockMetrics mockMetrics) {
        this.mockMetrics = mockMetrics;
    }

    /**
     * Text that comes from the login page, made safe for a line of the log
     */
    private static String printable(final String value) {
        if (value == null) {
            return "";
        }
        final String cleaned = value.replaceAll("[\\p{Cntrl}]", "?");
        return cleaned.length() > 200 ? cleaned.substring(0, 200) + "..." : cleaned;
    }

    private AuthenticationResponse createSession(final User user, final HttpServletResponse httpServletResponse,
                                                 final boolean linkOffered) {
        final Map<String, String> claims = new HashMap<>();
        claims.put("userId", user.getId());
        final String token = jwtEncoderDecoder.createToken(claims);

        final Cookie tokenCookie = new Cookie("token",token);
        tokenCookie.setMaxAge(jwtEncoderDecoder.getLoginSeconds());
        tokenCookie.setHttpOnly(true);
        tokenCookie.setPath("/");
        httpServletResponse.addCookie(tokenCookie);

        return AuthenticationResponse.builder()
                .token(token)
                .username(user.getUsername())
                .role(user.getRole())
                .ldapLinkOffered(linkOffered ? Boolean.TRUE : null)
                .passwordChangeRequired(user.isPasswordChangeRequired() ? Boolean.TRUE : null)
                .build();
    }

    /**
     * Logout user
     * @return Token upon successfully logout the user.
     */
    @Operation(summary =  "Logout", description = "Logout user")
    @RequestMapping(method = RequestMethod.GET, value = "/logout")
    public @ResponseBody ResponseEntity<Void> logout(final HttpServletResponse httpServletResponse) {
        final Cookie tokenCookie = new Cookie("token",null);
        tokenCookie.setMaxAge(0);
        tokenCookie.setHttpOnly(true);
        tokenCookie.setPath("/");
        httpServletResponse.addCookie(tokenCookie);

        final Cookie sessionCookie = new Cookie("JSESSIONID",null);
        sessionCookie.setMaxAge(0);
        sessionCookie.setHttpOnly(true);
        sessionCookie.setPath("/");
        httpServletResponse.addCookie(sessionCookie);

        return ResponseEntity.ok().build();
    }
}
