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
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Logs a user in against LDAP: binds with the name and password that were given.
 * <p>
 * Castle Mock keeps a local record for every user (the session token and the permissions are
 * based on it). What happens after the bind depends on that record:
 * <ul>
 * <li>No record: the groups of the user are turned into a role and the record is created. A user
 * in no group that gives a role is refused. The record gets a random password that nobody knows,
 * so it cannot be used to log in locally.</li>
 * <li>A record that is connected to LDAP: the user is logged in with the role of the record.
 * The role is managed in Castle Mock from then on, the name and e-mail follow LDAP.</li>
 * <li>A record that is not connected (a local user): the provider steps aside without asking
 * LDAP. The owner of the record has to connect it first, see {@link LdapAccountLinkService}.
 * Otherwise anybody with the same name in LDAP would get the role of the local user.</li>
 * </ul>
 * When the name or password is wrong or the LDAP server cannot be reached, the provider steps
 * aside as well (it returns null) and the local login decides.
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

        final User existing = findUser(username);
        if (existing != null && existing.getLdapLinked().isEmpty()) {
            LOGGER.debug("The user {} is a local user that is not connected to LDAP", username);
            return null;
        }

        Role role = null;
        final DirContextOperations entry;
        try {
            entry = authenticator.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(username, password));
            if (existing == null) {
                final List<String> groups = authoritiesPopulator.getGrantedAuthorities(entry, username)
                        .stream()
                        .map(GrantedAuthority::getAuthority)
                        .toList();
                role = roleMapper.toRole(groups).orElse(null);
            }
        } catch (AuthenticationException exception) {
            // Unknown in LDAP or a wrong password
            LOGGER.debug("LDAP did not accept the user {}: {}", username, exception.getMessage());
            return null;
        } catch (RuntimeException exception) {
            LOGGER.warn("The LDAP login is not available: {}", exception.toString());
            return null;
        }

        final User user;
        if (existing != null) {
            user = synchronize(existing, entry);
        } else if (role != null) {
            user = create(username, role, entry);
        } else {
            LOGGER.warn("The LDAP user {} is in no group that gives a Castle Mock role", username);
            throw new BadCredentialsException("The user has no role in Castle Mock");
        }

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

    private User findUser(final String username) {
        final ReadUserByUsernameOutput readOutput = serviceProcessor.process(ReadUserByUsernameInput.builder()
                .username(username)
                .build());
        return readOutput.getUser().orElse(null);
    }

    /**
     * Creates the local record on the first login of a user that only exists in LDAP.
     */
    private User create(final String username, final Role role, final DirContextOperations entry) {
        final CreateUserOutput createOutput = serviceProcessor.process(CreateUserInput.builder()
                .username(username)
                .password(randomPassword())
                .fullName(fullName(entry, username))
                .email(email(entry))
                .status(Status.ACTIVE)
                .role(role)
                .ldapLinked(new Date())
                .build());
        LOGGER.info("Created the user {} from LDAP with the role {}", username, role);
        return createOutput.getSavedUser();
    }

    /**
     * Brings the name and e-mail of a connected user in line with LDAP. The role stays as it is.
     */
    private User synchronize(final User existing, final DirContextOperations entry) {
        final String fullName = fullName(entry, existing.getUsername());
        // An entry without an e-mail does not wipe the one that is stored
        final String email = Optional.of(email(entry))
                .filter(value -> !value.isBlank())
                .orElseGet(() -> existing.getEmail().orElse(""));
        final boolean upToDate = fullName.equals(existing.getFullName().orElse(""))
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
                    .role(existing.getRole())
                    .build());
            return updateOutput.getUpdatedUser().orElse(existing);
        } catch (IllegalArgumentException exception) {
            LOGGER.warn("Unable to bring the user {} in line with LDAP: {}", existing.getUsername(), exception.getMessage());
            return existing;
        }
    }

    // A local user is stored with a name and an e-mail, so an entry without them gets empty ones
    static String fullName(final DirContextOperations entry, final String username) {
        return Optional.ofNullable(entry.getStringAttribute(DISPLAY_NAME_ATTRIBUTE))
                .or(() -> Optional.ofNullable(entry.getStringAttribute(FULL_NAME_ATTRIBUTE)))
                .orElse(username);
    }

    static String email(final DirContextOperations entry) {
        return Optional.ofNullable(entry.getStringAttribute(EMAIL_ATTRIBUTE))
                .orElse("");
    }

    static String randomPassword() {
        final byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

}
