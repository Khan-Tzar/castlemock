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
import com.castlemock.model.core.user.Status;
import com.castlemock.model.core.user.User;
import com.castlemock.service.core.user.input.ReadUserByUsernameInput;
import com.castlemock.service.core.user.input.UpdateUserInput;
import com.castlemock.service.core.user.output.ReadUserByUsernameOutput;
import com.castlemock.service.core.user.output.UpdateUserOutput;
import com.castlemock.web.core.security.DomainAccountException;
import com.castlemock.web.core.security.LdapAccountLinkException;
import com.castlemock.web.core.security.LdapAccountLinkException.Reason;
import com.castlemock.web.core.security.LdapAccountLinker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ldap.core.DirContextOperations;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.ldap.authentication.LdapAuthenticator;

import java.util.Collection;
import java.util.Date;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * Moves a local user to an LDAP account, when the user asks for it. The user gives the local name and password and the
 * name and password of the LDAP account. When both are right the local record is renamed to
 * the LDAP name and marked as connected: the record, its role and its status stay, the local
 * password is replaced by a random one and from then on the user logs in through LDAP.
 * <p>
 * The users that keep their local login (<code>castlemock.ldap.local.users</code>) are never connected.
 */
public class LdapAccountLinkService implements LdapAccountLinker {

    private static final Logger LOGGER = LoggerFactory.getLogger(LdapAccountLinkService.class);

    private final LdapAuthenticator authenticator;
    private final ServiceProcessor serviceProcessor;
    private final PasswordEncoder passwordEncoder;
    private final LdapUserLookup userLookup;
    private final LdapDirectoryDetails directoryDetails;
    private final Set<String> localUsers = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

    public LdapAccountLinkService(final LdapAuthenticator authenticator,
                                  final ServiceProcessor serviceProcessor,
                                  final PasswordEncoder passwordEncoder,
                                  final LdapUserLookup userLookup,
                                  final LdapDirectoryDetails directoryDetails,
                                  final Collection<String> localUsers) {
        this.authenticator = Objects.requireNonNull(authenticator, "authenticator");
        this.serviceProcessor = Objects.requireNonNull(serviceProcessor, "serviceProcessor");
        this.passwordEncoder = Objects.requireNonNull(passwordEncoder, "passwordEncoder");
        this.userLookup = Objects.requireNonNull(userLookup, "userLookup");
        this.directoryDetails = Objects.requireNonNull(directoryDetails, "directoryDetails");
        localUsers.stream()
                .map(String::trim)
                .filter(username -> !username.isEmpty())
                .forEach(this.localUsers::add);
    }

    @Override
    public boolean isLocalUser(final String username) {
        return username != null && localUsers.contains(username.trim());
    }

    @Override
    public boolean isLinkOffered(final String username) {
        if (username == null || username.isBlank() || localUsers.contains(username.trim())) {
            return false;
        }
        return findUser(username.trim())
                .filter(user -> user.getLdapLinked().isEmpty())
                .filter(user -> Status.ACTIVE.equals(user.getStatus()))
                .filter(user -> userLookup.find(user.getUsername()) == LdapUserLookup.Result.FOUND)
                .isPresent();
    }

    @Override
    public User link(final String username, final String password,
                     final String ldapUsername, final String ldapPassword) {
        final User user = findUserToLink(username, password)
                .orElseThrow(() -> new LdapAccountLinkException(Reason.LOCAL_CREDENTIALS,
                        "The local name or password is wrong"));

        final String ldapName = ldapUsername == null ? "" : ldapUsername.trim();
        // A bind with an empty password is an anonymous bind and succeeds on many servers
        if (ldapName.isEmpty() || ldapPassword == null || ldapPassword.isEmpty()) {
            throw new LdapAccountLinkException(Reason.LDAP_CREDENTIALS, "The LDAP name and password are needed");
        }
        if (localUsers.contains(ldapName)) {
            throw new LdapAccountLinkException(Reason.USERNAME_TAKEN, "The name belongs to a user with a local login");
        }

        final DirContextOperations entry;
        try {
            entry = authenticator.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(ldapName, ldapPassword));
        } catch (DomainAccountException exception) {
            throw new LdapAccountLinkException(Reason.valueOf(exception.getState().name()),
                    "LDAP refused the account: " + exception.getState().getText());
        } catch (AuthenticationException exception) {
            LOGGER.debug("LDAP did not accept the user {}: {}", ldapName, exception.getMessage());
            throw new LdapAccountLinkException(Reason.LDAP_CREDENTIALS, "LDAP did not accept the name and password");
        } catch (RuntimeException exception) {
            LOGGER.warn("The LDAP login is not available: {}", exception.toString());
            throw new LdapAccountLinkException(Reason.LDAP_UNAVAILABLE, "The LDAP server cannot be reached");
        }

        final Optional<User> sameName = findUser(ldapName);
        if (sameName.isPresent() && !sameName.get().getId().equals(user.getId())) {
            throw new LdapAccountLinkException(Reason.USERNAME_TAKEN,
                    "Another user already has the name " + ldapName);
        }

        try {
            final UpdateUserOutput output = serviceProcessor.process(UpdateUserInput.builder()
                    .id(user.getId())
                    .username(ldapName)
                    // Nobody knows the new password, the local one does not work any more
                    .password(LdapUserAuthenticationProvider.randomPassword())
                    .fullName(user.getFullName()
                            .filter(value -> !value.isBlank())
                            .orElseGet(() -> LdapUserAuthenticationProvider.fullName(entry, ldapName)))
                    .email(user.getEmail()
                            .filter(value -> !value.isBlank())
                            .orElseGet(() -> LdapUserAuthenticationProvider.email(entry)))
                    .status(user.getStatus())
                    .role(user.getRole())
                    .ldapLinked(new Date())
                    .team(directoryDetails.team(entry).orElse(null))
                    .build());
            final User linked = output.getUpdatedUser()
                    .orElseThrow(() -> new LdapAccountLinkException(Reason.LOCAL_CREDENTIALS, "The user does not exist any more"));
            directoryDetails.refreshPhoto(linked.getId(), entry);
            LOGGER.info("Connected the local user {} to the LDAP account {}", user.getUsername(), ldapName);
            return linked;
        } catch (IllegalArgumentException exception) {
            // The name was taken in the meantime
            throw new LdapAccountLinkException(Reason.USERNAME_TAKEN, exception.getMessage());
        }
    }

    /**
     * @return The active local user with this name and password, when it still has to be connected
     */
    private Optional<User> findUserToLink(final String username, final String password) {
        if (username == null || username.isBlank() || password == null || password.isEmpty()
                || localUsers.contains(username.trim())) {
            return Optional.empty();
        }
        return findUser(username.trim())
                .filter(user -> user.getLdapLinked().isEmpty())
                .filter(user -> Status.ACTIVE.equals(user.getStatus()))
                .filter(user -> passwordEncoder.matches(password, user.getPassword()));
    }

    private Optional<User> findUser(final String username) {
        final ReadUserByUsernameOutput output = serviceProcessor.process(ReadUserByUsernameInput.builder()
                .username(username)
                .build());
        return output.getUser();
    }

}
