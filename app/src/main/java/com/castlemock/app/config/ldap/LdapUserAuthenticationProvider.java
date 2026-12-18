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
import com.castlemock.web.core.security.DomainAccountException;
import com.castlemock.model.core.user.Status;
import com.castlemock.model.core.user.User;
import com.castlemock.service.core.user.input.CreateUserInput;
import com.castlemock.service.core.user.input.ReadUserByUsernameInput;
import com.castlemock.service.core.user.input.UpdateUserInput;
import com.castlemock.service.core.user.output.CreateUserOutput;
import com.castlemock.service.core.user.output.ReadUserByUsernameOutput;
import com.castlemock.service.core.user.output.UpdateUserOutput;
import com.castlemock.web.core.security.LdapAccountLinker;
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
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.ldap.authentication.LdapAuthenticator;
import org.springframework.security.ldap.userdetails.LdapAuthoritiesPopulator;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * Logs a user in against LDAP: binds with the name and password that were given.
 * <p>
 * Castle Mock keeps a local record for every user (the session token and the permissions are
 * based on it). What happens after the bind depends on that record:
 * <ul>
 * <li>No record: the groups of the user are turned into a role and the record is created. A user
 * in no group that gives a role gets the default role, and is refused when none is set. The record gets a random password that nobody knows,
 * so it cannot be used to log in locally.</li>
 * <li>A record that is connected to LDAP: the user is logged in with the role of the record.
 * The role is managed in Castle Mock from then on, the name and e-mail follow LDAP.</li>
 * <li>A record that is not connected (a local user) whose name is not in LDAP: the provider
 * steps aside.</li>
 * <li>A record that is not connected whose name is in LDAP: after the bind the record is connected,
 * when the e-mail says that it is the same person. Otherwise the owner of the record can connect it
 * with the local password, see {@link LdapAccountLinkService}. Anybody with the same name in LDAP
 * would get the role of the local user without this condition.</li>
 * </ul>
 * The local login is asked before this provider. A local user with the right local password is
 * already logged in then, and this provider only sees what the local login did not accept.
 * When the name or password is wrong or the LDAP server cannot be reached, the provider steps
 * aside as well (it returns null) and the local login decides.
 */
public class LdapUserAuthenticationProvider implements AuthenticationProvider {

    private static final Logger LOGGER = LoggerFactory.getLogger(LdapUserAuthenticationProvider.class);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String FULL_NAME_ATTRIBUTE = "cn";
    private static final String DISPLAY_NAME_ATTRIBUTE = "displayName";
    private static final String EMAIL_ATTRIBUTE = "mail";
    private static final String NOT_CONNECTED = ". It is a local user that is not connected to LDAP";

    private final LdapAuthenticator authenticator;
    private final LdapAuthoritiesPopulator authoritiesPopulator;
    private final LdapRoleMapper roleMapper;
    private final ServiceProcessor serviceProcessor;
    private final LdapDirectoryDetails directoryDetails;
    private final LdapUserLookup userLookup;
    private final Set<String> localUsers = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

    public LdapUserAuthenticationProvider(final LdapAuthenticator authenticator,
                                          final LdapAuthoritiesPopulator authoritiesPopulator,
                                          final LdapRoleMapper roleMapper,
                                          final ServiceProcessor serviceProcessor,
                                          final LdapUserLookup userLookup,
                                          final LdapDirectoryDetails directoryDetails,
                                          final Collection<String> localUsers) {
        this.authenticator = Objects.requireNonNull(authenticator, "authenticator");
        this.authoritiesPopulator = Objects.requireNonNull(authoritiesPopulator, "authoritiesPopulator");
        this.roleMapper = Objects.requireNonNull(roleMapper, "roleMapper");
        this.serviceProcessor = Objects.requireNonNull(serviceProcessor, "serviceProcessor");
        this.userLookup = Objects.requireNonNull(userLookup, "userLookup");
        this.directoryDetails = Objects.requireNonNull(directoryDetails, "directoryDetails");
        localUsers.stream()
                .map(String::trim)
                .filter(username -> !username.isEmpty())
                .forEach(this.localUsers::add);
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

        // The login page tells when the user chose the local account. LDAP is not asked then,
        // so a local password is never sent to the LDAP server as a failed login
        if (LdapAccountLinker.LOCAL_ACCOUNT.equals(authentication.getDetails())) {
            return null;
        }
        // These users keep their local login and are never connected to an LDAP account
        if (localUsers.contains(username)) {
            LOGGER.debug("The user {} has a local login, LDAP is not asked", username);
            return null;
        }

        final User existing = findUser(username);
        final boolean notConnected = existing != null && existing.getLdapLinked().isEmpty();
        if (notConnected && !Status.ACTIVE.equals(existing.getStatus())) {
            LOGGER.warn("The local user {} is not connected to LDAP and is not active ({})", username, existing.getStatus());
            return null;
        }
        // A local user without an account in LDAP keeps the local login. LDAP is not sent a
        // password for a name that it does not have
        if (notConnected && userLookup.find(username) != LdapUserLookup.Result.FOUND) {
            LOGGER.debug("The local user {} has no account in LDAP, the local login decides", username);
            return null;
        }

        Role role = null;
        Role groupRole = null;
        boolean defaultRole = false;
        final DirContextOperations entry;
        try {
            entry = authenticator.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(username, password));
            // The groups are read at every login, so a user that left a group loses its role (CASTLEMOCK-0062).
            // Without a group that gives a role there is nothing to read the groups for
            final List<String> groups = !roleMapper.hasGroups() ? List.of()
                    : authoritiesPopulator.getGrantedAuthorities(entry, username)
                    .stream()
                    .map(GrantedAuthority::getAuthority)
                    .toList();
            groupRole = roleMapper.toRole(groups).orElse(null);
            if (existing == null) {
                role = groupRole;
                if (role == null) {
                    // A group that gives a role wins, the default is for the user that has none
                    role = roleMapper.getDefaultRole().orElse(null);
                    defaultRole = role != null;
                }
            }
        } catch (DomainAccountException exception) {
            // Not a wrong password: the login page tells the user what to do
            LOGGER.warn("LDAP refused the user {}: {}{}", username, exception.getState().getText(), notConnected ? NOT_CONNECTED : "");
            throw exception;
        } catch (UsernameNotFoundException exception) {
            LOGGER.warn("The user {} was not found in LDAP{}", username, notConnected ? NOT_CONNECTED : "");
            return null;
        } catch (AuthenticationException exception) {
            LOGGER.warn("LDAP did not accept the password of the user {}{}", username, notConnected ? NOT_CONNECTED : "");
            LOGGER.debug("The answer of LDAP for the user {}: {}", username, exception.getMessage());
            return null;
        } catch (RuntimeException exception) {
            LOGGER.warn("The LDAP login is not available: {}", exception.toString());
            return null;
        }

        final User user;
        if (notConnected) {
            // LDAP confirmed who this is. The local user with the same name is connected without its
            // old password, but only when the mailbox says that it is the same person
            if (!sameMailbox(existing.getEmail().orElse(""), email(entry))) {
                LOGGER.warn("The local user {} is not connected to LDAP and was not connected now: "
                        + "the e-mail of the local user and of the LDAP account do not have the same name before the @. "
                        + "The user can connect with the local password, or an administrator sets the e-mail", username);
                return null;
            }
            final User connected = connect(existing, entry);
            if (connected == null) {
                return null;
            }
            user = followGroups(connected, groupRole);
        } else if (existing != null) {
            user = followGroups(synchronize(existing, entry), groupRole);
        } else if (role != null) {
            user = create(username, role, defaultRole, entry);
        } else {
            LOGGER.warn("The LDAP user {} is in no group that gives a Castle Mock role, and no default role is set", username);
            throw new BadCredentialsException("The user has no role in Castle Mock");
        }

        // The photo follows the directory at every login, like the name, the e-mail and the team
        directoryDetails.refreshPhoto(user.getId(), entry);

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
    private User create(final String username, final Role role, final boolean defaultRole, final DirContextOperations entry) {
        final CreateUserOutput createOutput = serviceProcessor.process(CreateUserInput.builder()
                .username(username)
                .password(randomPassword())
                .fullName(fullName(entry, username))
                .email(email(entry))
                .status(Status.ACTIVE)
                .role(role)
                .ldapLinked(new Date())
                .roleFromDirectory(!defaultRole)
                .team(directoryDetails.team(entry).orElse(null))
                .build());
        LOGGER.info("Created the user {} from LDAP with the role {}{}", username, role,
                defaultRole ? ", the default role: no group gives the user a role" : "");
        return createOutput.getSavedUser();
    }

    /**
     * Connects a local user to the LDAP account with the same name. The id, the role and the
     * status stay, the local password is replaced by one that nobody knows.
     */
    private User connect(final User existing, final DirContextOperations entry) {
        try {
            final UpdateUserOutput updateOutput = serviceProcessor.process(UpdateUserInput.builder()
                    .id(existing.getId())
                    .username(existing.getUsername())
                    .password(randomPassword())
                    .fullName(fullName(entry, existing.getUsername()))
                    .email(Optional.of(email(entry))
                            .filter(value -> !value.isBlank())
                            .orElseGet(() -> existing.getEmail().orElse("")))
                    .status(existing.getStatus())
                    .role(existing.getRole())
                    .ldapLinked(new Date())
                    .team(directoryDetails.team(entry).orElse(null))
                    .build());
            final User connected = updateOutput.getUpdatedUser().orElse(null);
            if (connected != null) {
                LOGGER.info("Connected the local user {} to the LDAP account with the same name and e-mail", existing.getUsername());
            }
            return connected;
        } catch (IllegalArgumentException exception) {
            LOGGER.warn("Unable to connect the local user {} to LDAP: {}", existing.getUsername(), exception.getMessage());
            return null;
        }
    }

    /**
     * Brings the name, the e-mail and the team of a connected user in line with LDAP. The role follows in followGroups.
     */
    private User synchronize(final User existing, final DirContextOperations entry) {
        final String fullName = fullName(entry, existing.getUsername());
        // An entry without an e-mail does not wipe the one that is stored
        final String email = Optional.of(email(entry))
                .filter(value -> !value.isBlank())
                .orElseGet(() -> existing.getEmail().orElse(""));
        // No value when the team is not read from the directory: the stored one is left alone
        final Optional<String> team = directoryDetails.team(entry);
        final boolean upToDate = fullName.equals(existing.getFullName().orElse(""))
                && email.equals(existing.getEmail().orElse(""))
                && team.map(value -> value.equals(existing.getTeam().orElse(""))).orElse(true);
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
                    .team(team.orElse(null))
                    .build());
            return updateOutput.getUpdatedUser().orElse(existing);
        } catch (IllegalArgumentException exception) {
            LOGGER.warn("Unable to bring the user {} in line with LDAP: {}", existing.getUsername(), exception.getMessage());
            return existing;
        }
    }

    /**
     * Brings the role of a connected user in line with its LDAP groups, at every login:
     * a group that gives a role decides. When no group gives one, a role that an earlier login took
     * from a group is taken away, and a role that somebody set by hand stays.
     *
     * @param groupRole The role that the groups of the user give now, null when they give none
     * @throws BadCredentialsException When the groups gave the role, give none now and no default role is set
     */
    private User followGroups(final User user, final Role groupRole) {
        if (!roleMapper.hasGroups()) {
            // No group gives a role: the roles are set by hand
            return user;
        }
        if (groupRole != null) {
            if (groupRole.equals(user.getRole()) && user.isRoleFromDirectory()) {
                return user;
            }
            final User updated = setRole(user, groupRole, true);
            if (updated != user && !groupRole.equals(user.getRole())) {
                LOGGER.info("The role of the user {} is now {} (it was {}): the LDAP groups of the user give this role",
                        user.getUsername(), groupRole, user.getRole());
            }
            return updated;
        }
        if (!user.isRoleFromDirectory()) {
            return user;
        }
        final Role defaultRole = roleMapper.getDefaultRole().orElse(null);
        if (defaultRole != null) {
            final User updated = setRole(user, defaultRole, false);
            if (updated != user) {
                LOGGER.info("The role of the user {} is now {}, the default role (it was {}): no LDAP group gives the user a role any more",
                        user.getUsername(), defaultRole, user.getRole());
            }
            return updated;
        }
        // The lowest role is stored, so a login that is still open loses the old role at once
        final User updated = setRole(user, Role.READER, true);
        if (updated == user && !Role.READER.equals(user.getRole())) {
            // The role could not be taken away (the last administrator): the login goes on with it
            return user;
        }
        LOGGER.warn("The LDAP user {} is in no group that gives a Castle Mock role any more (the role was {}), and no default role is set",
                user.getUsername(), user.getRole());
        throw new BadCredentialsException("The user has no role in Castle Mock");
    }

    /**
     * @return The stored user with the role, or the given user when it could not be stored
     */
    private User setRole(final User user, final Role role, final boolean fromDirectory) {
        if (role.equals(user.getRole()) && fromDirectory == user.isRoleFromDirectory()) {
            return user;
        }
        try {
            final UpdateUserOutput updateOutput = serviceProcessor.process(UpdateUserInput.builder()
                    .id(user.getId())
                    .username(user.getUsername())
                    .fullName(user.getFullName().orElse(null))
                    .email(user.getEmail().orElse(null))
                    .status(user.getStatus())
                    .role(role)
                    .roleFromDirectory(fromDirectory)
                    .build());
            return updateOutput.getUpdatedUser().orElse(user);
        } catch (IllegalArgumentException exception) {
            // The last administrator keeps the role, otherwise nobody could set the roles any more
            LOGGER.warn("The role of the user {} stays {} although the LDAP groups say {}: {}",
                    user.getUsername(), user.getRole(), role, exception.getMessage());
            return user;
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

    /**
     * @return true when both addresses have the same name before the @. The domain is not compared,
     * one mailbox often has addresses in several domains. An empty name never matches.
     */
    static boolean sameMailbox(final String first, final String second) {
        final String name = mailboxName(first);
        return !name.isEmpty() && name.equalsIgnoreCase(mailboxName(second));
    }

    private static String mailboxName(final String email) {
        final String value = email == null ? "" : email.trim();
        final int at = value.indexOf('@');
        return at < 0 ? value : value.substring(0, at);
    }

    static String randomPassword() {
        final byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

}
