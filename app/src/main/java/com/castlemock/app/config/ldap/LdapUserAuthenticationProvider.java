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

import com.castlemock.model.core.ServiceProcessor;
import com.castlemock.model.core.user.Role;
import com.castlemock.model.core.user.Status;
import com.castlemock.model.core.user.User;
import com.castlemock.service.core.user.input.CreateUserInput;
import com.castlemock.service.core.user.input.ReadUserByUsernameInput;
import com.castlemock.service.core.user.input.UpdateUserInput;
import com.castlemock.service.core.user.output.CreateUserOutput;
import com.castlemock.service.core.user.output.ReadUserByUsernameOutput;
import com.castlemock.service.core.user.output.UpdateUserOutput;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ldap.core.DirContextOperations;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.ldap.authentication.LdapAuthenticator;
import org.springframework.security.ldap.userdetails.LdapAuthoritiesPopulator;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Logs a user in against LDAP: binds with the name and password that were given, reads the
 * groups of the user and turns them into a role.
 * <p>
 * Castle Mock keeps a local record for every user (the session token and the permissions are
 * based on it), so a user that logs in through LDAP gets one: it is created on the first login
 * and its role, name and e-mail follow LDAP on every login after that. The record gets a random
 * password that nobody knows, so it cannot be used to log in locally.
 * <p>
 * When the name or password is wrong, the user has no group that gives a role, or the LDAP
 * server cannot be reached, the provider steps aside (it returns null) and the local login
 * decides.
 */
public class LdapUserAuthenticationProvider implements AuthenticationProvider {

    private static final Logger LOGGER = LoggerFactory.getLogger(LdapUserAuthenticationProvider.class);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String FULL_NAME_ATTRIBUTE = "cn";
    private static final String DISPLAY_NAME_ATTRIBUTE = "displayName";
    private static final String EMAIL_ATTRIBUTE = "mail";

    private final LdapAuthenticator authenticator;
    private final LdapAuthoritiesPopulator authoritiesPopulator;
    private final LdapRoleMapper roleMapper;
    private final ServiceProcessor serviceProcessor;

    public LdapUserAuthenticationProvider(final LdapAuthenticator authenticator,
                                          final LdapAuthoritiesPopulator authoritiesPopulator,
                                          final LdapRoleMapper roleMapper,
                                          final ServiceProcessor serviceProcessor) {
        this.authenticator = Objects.requireNonNull(authenticator, "authenticator");
        this.authoritiesPopulator = Objects.requireNonNull(authoritiesPopulator, "authoritiesPopulator");
        this.roleMapper = Objects.requireNonNull(roleMapper, "roleMapper");
        this.serviceProcessor = Objects.requireNonNull(serviceProcessor, "serviceProcessor");
    }

    @Override
    public boolean supports(final Class<?> authentication) {
        return UsernamePasswordAuthenticationToken.class.isAssignableFrom(authentication);
    }

    @Override
    public Authentication authenticate(final Authentication authentication) throws AuthenticationException {
        final String username = Optional.ofNullable(authentication.getName())
                .map(String::trim)
                .orElse("");
        final String password = authentication.getCredentials() instanceof String value ? value : "";
        // A bind with an empty password is an anonymous bind and succeeds on many servers
        if (username.isEmpty() || password.isEmpty()) {
            return null;
        }

        final Role role;
        final DirContextOperations entry;
        try {
            entry = authenticator.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(username, password));
            final List<String> groups = authoritiesPopulator.getGrantedAuthorities(entry, username)
                    .stream()
                    .map(GrantedAuthority::getAuthority)
                    .toList();
            role = roleMapper.toRole(groups).orElse(null);
        } catch (AuthenticationException exception) {
            // Unknown in LDAP or a wrong password
            LOGGER.debug("LDAP did not accept the user {}: {}", username, exception.getMessage());
            return null;
        } catch (RuntimeException exception) {
            LOGGER.warn("The LDAP login is not available: {}", exception.toString());
            return null;
        }

        if (role == null) {
            LOGGER.warn("The LDAP user {} is in no group that gives a Castle Mock role", username);
            throw new BadCredentialsException("The user has no role in Castle Mock");
        }

        final User user = synchronize(username, role, entry);
        if (Status.LOCKED.equals(user.getStatus())) {
            throw new LockedException("The user is locked");
        } else if (!Status.ACTIVE.equals(user.getStatus())) {
            throw new DisabledException("The user is not active");
        }

        final List<GrantedAuthority> authorities = List.of(new SimpleGrantedAuthority(user.getRole().name()));
        final org.springframework.security.core.userdetails.User principal =
                new org.springframework.security.core.userdetails.User(user.getUsername(), "", authorities);
        return UsernamePasswordAuthenticationToken.authenticated(principal, null, authorities);
    }

    /**
     * Creates the local record of the user on the first login and brings it in line with LDAP afterwards.
     */
    private User synchronize(final String username, final Role role, final DirContextOperations entry) {
        // A local user is stored with a name and an e-mail, so an entry without them gets empty ones
        final String fullName = Optional.ofNullable(entry.getStringAttribute(DISPLAY_NAME_ATTRIBUTE))
                .or(() -> Optional.ofNullable(entry.getStringAttribute(FULL_NAME_ATTRIBUTE)))
                .orElse(username);
        final String email = Optional.ofNullable(entry.getStringAttribute(EMAIL_ATTRIBUTE))
                .orElse("");

        final ReadUserByUsernameOutput readOutput = serviceProcessor.process(ReadUserByUsernameInput.builder()
                .username(username)
                .build());
        final User existing = readOutput.getUser().orElse(null);

        if (existing == null) {
            final CreateUserOutput createOutput = serviceProcessor.process(CreateUserInput.builder()
                    .username(username)
                    .password(randomPassword())
                    .fullName(fullName)
                    .email(email)
                    .status(Status.ACTIVE)
                    .role(role)
                    .build());
            LOGGER.info("Created the user {} from LDAP with the role {}", username, role);
            return createOutput.getSavedUser();
        }

        final boolean upToDate = role.equals(existing.getRole())
                && fullName.equals(existing.getFullName().orElse(""))
                && email.equals(existing.getEmail().orElse(""));
        if (upToDate) {
            return existing;
        }

        try {
            final UpdateUserOutput updateOutput = serviceProcessor.process(UpdateUserInput.builder()
                    .id(existing.getId())
                    .username(existing.getUsername())
                    .fullName(fullName)
                    .email(email)
                    .status(existing.getStatus())
                    .role(role)
                    .build());
            return updateOutput.getUpdatedUser().orElse(existing);
        } catch (IllegalArgumentException exception) {
            // For example the last administrator cannot lose the role. The local record stays as it is.
            LOGGER.warn("Unable to bring the user {} in line with LDAP: {}", username, exception.getMessage());
            return existing;
        }
    }

    private static String randomPassword() {
        final byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

}
