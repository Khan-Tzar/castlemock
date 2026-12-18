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

import com.castlemock.web.core.security.DomainAccountException;
import com.castlemock.web.core.security.DomainAccountException.State;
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
import com.castlemock.web.core.security.LdapAccountLinkException;
import com.castlemock.web.core.security.LdapAccountLinkException.Reason;
import com.castlemock.web.core.security.LdapAccountLinker;
import com.unboundid.ldap.listener.InMemoryDirectoryServer;
import com.unboundid.ldap.listener.InMemoryDirectoryServerConfig;
import com.unboundid.ldap.listener.InMemoryListenerConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.ldap.core.support.BaseLdapPathContextSource;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;

/**
 * Runs the LDAP login and the connecting of local users against a real (in memory) LDAP server. Only the storage of the
 * local users is replaced, by a map.
 */
public class LdapUserAuthenticationProviderTest {

    private static final String BASE = "dc=example,dc=com";

    private InMemoryDirectoryServer server;
    private ServiceProcessor serviceProcessor;
    private LdapUserAuthenticationProvider provider;
    private LdapUserLookup lookup;
    private LdapAccountLinkService linker;
    private LdapDirectoryDetails details;
    private LdapProperties properties;
    private BaseLdapPathContextSource contextSource;
    @org.junit.jupiter.api.io.TempDir
    java.nio.file.Path photoDirectory;
    private final Map<String, User> users = new HashMap<>();
    /** The DN of an account and the reason that the directory gives for refusing it */
    private final Map<String, String> refusals = new HashMap<>();
    /** The ids of the users that the user service does not let lose the role ADMIN */
    private final java.util.Set<String> lastAdministrators = new java.util.HashSet<>();

    @BeforeEach
    public void setup() throws Exception {
        final InMemoryDirectoryServerConfig config = new InMemoryDirectoryServerConfig(BASE);
        config.setListenerConfigs(InMemoryListenerConfig.createLDAPConfig("test", 0));
        config.addAdditionalBindCredentials("cn=search,dc=example,dc=com", "search-secret");
        config.setSchema(null);
        // Active Directory names the reason of a refused bind in the text of the error 49
        config.addInMemoryOperationInterceptor(new com.unboundid.ldap.listener.interceptor.InMemoryOperationInterceptor() {
            @Override
            public void processSimpleBindRequest(final com.unboundid.ldap.listener.interceptor.InMemoryInterceptedSimpleBindRequest request)
                    throws com.unboundid.ldap.sdk.LDAPException {
                final String data = refusals.get(request.getRequest().getBindDN());
                if (data != null) {
                    throw new com.unboundid.ldap.sdk.LDAPException(com.unboundid.ldap.sdk.ResultCode.INVALID_CREDENTIALS,
                            "80090308: LdapErr: DSID-0C090446, comment: AcceptSecurityContext error, data " + data + ", v2580");
                }
            }
        });
        server = new InMemoryDirectoryServer(config);
        server.add("dn: dc=example,dc=com", "objectClass: top", "objectClass: domain", "dc: example");
        server.add("dn: ou=people,dc=example,dc=com", "objectClass: organizationalUnit", "ou: people");
        server.add("dn: ou=groups,dc=example,dc=com", "objectClass: organizationalUnit", "ou: groups");
        addPerson("alice", "Alice Admin", "alice@example.com");
        addPerson("bob", "Bob Builder", "bob@example.com");
        addPerson("carol", "Carol Reader", null);
        addPerson("dave", "Dave Nobody", null);
        addGroup("mock-admins", "alice");
        addGroup("mock-editors", "alice", "bob");
        addGroup("mock-readers", "carol");
        addGroup("other", "dave");
        server.startListening();

        properties = new LdapProperties();
        properties.setUrl("ldap://localhost:" + server.getListenPort());
        properties.setBase(BASE);
        properties.getBind().setDn("cn=search,dc=example,dc=com");
        properties.getBind().setPassword("search-secret");
        properties.getUser().setBase("ou=people");
        properties.getGroup().setBase("ou=groups");
        properties.getRole().setAdmin(List.of("mock-admins"));
        properties.getRole().setModifier(List.of("mock-editors"));
        properties.getRole().setReader(List.of("mock-readers"));
        properties.getPhoto().setAttribute("thumbnailPhoto");
        properties.getTeam().setAttribute("department");

        serviceProcessor = Mockito.mock(ServiceProcessor.class);
        Mockito.when(serviceProcessor.process(any(ReadUserByUsernameInput.class))).thenAnswer(invocation -> {
            final ReadUserByUsernameInput input = invocation.getArgument(0);
            return ReadUserByUsernameOutput.builder()
                    .user(users.get(input.getUsername().toLowerCase()))
                    .build();
        });
        Mockito.when(serviceProcessor.process(any(CreateUserInput.class))).thenAnswer(invocation -> {
            final CreateUserInput input = invocation.getArgument(0);
            final User user = User.builder()
                    .id("id-" + input.getUsername())
                    .username(input.getUsername())
                    .password(input.getPassword())
                    .fullName(input.getFullName())
                    .email(input.getEmail())
                    .status(input.getStatus())
                    .role(input.getRole())
                    .ldapLinked(input.getLdapLinked().orElse(null))
                    .roleFromDirectory(input.getRoleFromDirectory().orElse(false))
                    .team(input.getTeam().filter(team -> !team.isBlank()).orElse(null))
                    .created(new Date())
                    .updated(new Date())
                    .build();
            users.put(user.getUsername().toLowerCase(), user);
            return CreateUserOutput.builder().savedUser(user).build();
        });
        Mockito.when(serviceProcessor.process(any(UpdateUserInput.class))).thenAnswer(invocation -> {
            final UpdateUserInput input = invocation.getArgument(0);
            final User existing = users.values().stream()
                    .filter(candidate -> candidate.getId().equals(input.getId()))
                    .findFirst()
                    .orElseThrow();
            if (lastAdministrators.contains(existing.getId()) && !Role.ADMIN.equals(input.getRole())) {
                throw new IllegalArgumentException("Invalid user update. The last admin cannot be deleted");
            }
            final User.Builder builder = existing.toBuilder()
                    .roleFromDirectory(input.getRoleFromDirectory()
                            .orElseGet(() -> existing.isRoleFromDirectory() && existing.getRole().equals(input.getRole())))
                    .username(input.getUsername())
                    .fullName(input.getFullName().orElse(null))
                    .email(input.getEmail().orElse(null))
                    .status(input.getStatus())
                    .role(input.getRole());
            input.getPassword().ifPresent(builder::password);
            input.getLdapLinked().ifPresent(builder::ldapLinked);
            input.getTeam().ifPresent(team -> builder.team(team.isBlank() ? null : team));
            final User user = builder.build();
            users.remove(existing.getUsername().toLowerCase());
            users.put(user.getUsername().toLowerCase(), user);
            return UpdateUserOutput.builder().updatedUser(user).build();
        });

        final LdapSecurityConfig config1 = new LdapSecurityConfig();
        contextSource = config1.castleMockLdapContextSource(properties);
        ((org.springframework.beans.factory.InitializingBean) contextSource).afterPropertiesSet();
        lookup = config1.ldapUserLookup(contextSource, properties);
        details = config1.ldapDirectoryDetails(properties, photoDirectory.toString());
        provider = config1.ldapLogin(contextSource, properties, serviceProcessor, lookup, details).provider();
        linker = config1.ldapAccountLinkService(contextSource, properties, serviceProcessor, lookup, details);
    }

    @AfterEach
    public void tearDown() {
        server.shutDown(true);
    }

    @Test
    public void testFirstLoginCreatesTheLocalUser() {
        final Authentication authentication = login("alice", "alice-secret");

        Assertions.assertNotNull(authentication);
        Assertions.assertTrue(authentication.isAuthenticated());
        Assertions.assertEquals("alice", authentication.getName());
        Assertions.assertEquals("[ADMIN]", authentication.getAuthorities().toString());

        final User user = users.get("alice");
        Assertions.assertEquals(Role.ADMIN, user.getRole());
        Assertions.assertEquals(Status.ACTIVE, user.getStatus());
        Assertions.assertEquals(Optional.of("Alice Admin"), user.getFullName());
        Assertions.assertEquals(Optional.of("alice@example.com"), user.getEmail());
        Assertions.assertTrue(user.getLdapLinked().isPresent());
        // The local password is random, the LDAP password is never stored
        Assertions.assertNotEquals("alice-secret", user.getPassword());
        Assertions.assertTrue(user.getPassword().length() >= 40);
    }

    @Test
    public void testRolesFollowTheGroups() {
        Assertions.assertEquals("[MODIFIER]", login("bob", "bob-secret").getAuthorities().toString());
        Assertions.assertEquals("[READER]", login("carol", "carol-secret").getAuthorities().toString());
        // An entry without an e-mail still gives a complete local user
        Assertions.assertEquals(Optional.of(""), users.get("carol").getEmail());
        Assertions.assertEquals(Optional.of("Carol Reader"), users.get("carol").getFullName());
    }

    @Test
    public void testWrongPasswordIsLeftToTheLocalLogin() {
        Assertions.assertNull(login("alice", "wrong"));
        Assertions.assertNull(login("alice", ""));
        Assertions.assertNull(login("unknown", "secret"));
        Assertions.assertNull(login("*", "alice-secret"));
        Assertions.assertTrue(users.isEmpty());
    }

    @Test
    public void testUserWithoutMappedGroupIsRejected() {
        Assertions.assertThrows(BadCredentialsException.class, () -> login("dave", "dave-secret"));
        Assertions.assertTrue(users.isEmpty());
    }

    @Test
    public void testDefaultRoleForAUserWithoutMappedGroup() {
        withDefaultRole("reader");

        Assertions.assertEquals("[READER]", login("dave", "dave-secret").getAuthorities().toString());
        Assertions.assertEquals(Role.READER, users.get("dave").getRole());
        Assertions.assertTrue(users.get("dave").getLdapLinked().isPresent());
        // LDAP still decides who gets in
        Assertions.assertNull(login("dave", "wrong"));
        Assertions.assertNull(login("unknown", "secret"));
    }

    @Test
    public void testGroupWinsOverTheDefaultRole() {
        withDefaultRole("READER");

        Assertions.assertEquals("[ADMIN]", login("alice", "alice-secret").getAuthorities().toString());
        Assertions.assertEquals("[MODIFIER]", login("bob", "bob-secret").getAuthorities().toString());
    }

    @Test
    public void testDefaultRoleDoesNotChangeAnExistingUser() throws Exception {
        withDefaultRole("READER");
        login("dave", "dave-secret");
        users.put("dave", users.get("dave").toBuilder().role(Role.MODIFIER).build());

        // Not at a later login, and not when the default is changed
        Assertions.assertEquals("[MODIFIER]", login("dave", "dave-secret").getAuthorities().toString());
        withDefaultRole("ADMIN");
        Assertions.assertEquals("[MODIFIER]", login("dave", "dave-secret").getAuthorities().toString());
        Assertions.assertEquals("[ADMIN]", login("alice", "alice-secret").getAuthorities().toString());
        // A user that is removed from LDAP stays out
        server.delete("uid=dave,ou=people,dc=example,dc=com");
        Assertions.assertNull(login("dave", "dave-secret"));
    }

    @Test
    public void testDefaultRoleWithoutAnyGroupSetting() {
        properties.getRole().setAdmin(List.of());
        properties.getRole().setModifier(List.of());
        properties.getRole().setReader(List.of());
        withDefaultRole("MODIFIER");

        Assertions.assertEquals("[MODIFIER]", login("alice", "alice-secret").getAuthorities().toString());
        Assertions.assertEquals("[MODIFIER]", login("dave", "dave-secret").getAuthorities().toString());
    }

    @Test
    public void testUnknownDefaultRoleStopsTheStart() {
        final IllegalArgumentException exception =
                Assertions.assertThrows(IllegalArgumentException.class, () -> withDefaultRole("EDITOR"));
        Assertions.assertTrue(exception.getMessage().contains("CASTLEMOCK_LDAP_DEFAULT_ROLE"));
    }

    private void withDefaultRole(final String role) {
        properties.getDefault().setRole(role);
        provider = new LdapSecurityConfig().ldapLogin(contextSource, properties, serviceProcessor, lookup, details).provider();
    }

    @Test
    public void testLockedExpiredAndDisabledAccountsAreToldApart() {
        final String dave = "uid=dave,ou=people,dc=example,dc=com";
        final Map<String, State> expected = Map.of(
                "775", State.LDAP_ACCOUNT_LOCKED,
                "532", State.LDAP_PASSWORD_EXPIRED,
                "773", State.LDAP_PASSWORD_EXPIRED,
                "533", State.LDAP_ACCOUNT_NOT_ACTIVE,
                "701", State.LDAP_ACCOUNT_NOT_ACTIVE);
        expected.forEach((data, state) -> {
            refusals.put(dave, data);
            // Whatever the password is: the directory answers with the state of the account
            Assertions.assertEquals(state, Assertions.assertThrows(DomainAccountException.class,
                    () -> login("dave", "dave-secret")).getState(), data);
            Assertions.assertEquals(state, Assertions.assertThrows(DomainAccountException.class,
                    () -> login("dave", "wrong")).getState(), data);
        });
        Assertions.assertTrue(users.isEmpty());

        // A wrong password and a reason that is not known stay what they were
        refusals.put(dave, "52e");
        Assertions.assertNull(login("dave", "dave-secret"));
        refusals.put(dave, "530");
        Assertions.assertNull(login("dave", "dave-secret"));
        refusals.clear();
        Assertions.assertNull(login("dave", "wrong"));
        // The other accounts are not touched
        refusals.put(dave, "775");
        Assertions.assertEquals("[ADMIN]", login("alice", "alice-secret").getAuthorities().toString());
    }

    @Test
    public void testLockedAccountWhenALocalUserIsConnected() {
        addLocalUser("bob", "local-secret", Role.MODIFIER);
        refusals.put("uid=bob,ou=people,dc=example,dc=com", "775");

        final LdapAccountLinkException exception = Assertions.assertThrows(LdapAccountLinkException.class,
                () -> linker.link("bob", "local-secret", "bob", "bob-secret"));

        Assertions.assertEquals(LdapAccountLinkException.Reason.LDAP_ACCOUNT_LOCKED, exception.getReason());
        Assertions.assertTrue(users.get("bob").getLdapLinked().isEmpty());
    }

    @Test
    public void testReasonInTheTextOfTheDirectory() {
        Assertions.assertEquals(Optional.of(State.LDAP_ACCOUNT_LOCKED), DomainAccountBindAuthenticator.toState(
                "[LDAP: error code 49 - 80090308: LdapErr: DSID-0C090446, comment: AcceptSecurityContext error, data 775, v2580]"));
        Assertions.assertEquals(Optional.empty(), DomainAccountBindAuthenticator.toState(
                "[LDAP: error code 49 - 80090308: LdapErr: DSID-0C090446, comment: AcceptSecurityContext error, data 52e, v2580]"));
        // Only the answer to a bind counts, not a number in another error
        Assertions.assertEquals(Optional.empty(), DomainAccountBindAuthenticator.toState("[LDAP: error code 32 - data 775]"));
        Assertions.assertEquals(Optional.empty(), DomainAccountBindAuthenticator.toState("[LDAP: error code 49 - Invalid Credentials]"));
        Assertions.assertEquals(Optional.empty(), DomainAccountBindAuthenticator.toState((String) null));
        Assertions.assertEquals(Optional.of(State.LDAP_ACCOUNT_NOT_ACTIVE), DomainAccountBindAuthenticator.toState(
                new RuntimeException("outer", new RuntimeException("[LDAP: error code 49 - x, data 533, v1]"))));
    }

    @Test
    public void testNextLoginFollowsTheGroupsAndTheName() throws Exception {
        login("carol", "carol-secret");
        Assertions.assertEquals(Role.READER, users.get("carol").getRole());
        final String localPassword = users.get("carol").getPassword();

        // The groups are read at every login: a new group gives its role at the next one
        server.modify("cn=mock-editors,ou=groups,dc=example,dc=com",
                new com.unboundid.ldap.sdk.Modification(com.unboundid.ldap.sdk.ModificationType.ADD,
                        "member", "uid=carol,ou=people,dc=example,dc=com"));
        server.modify("uid=carol,ou=people,dc=example,dc=com",
                new com.unboundid.ldap.sdk.Modification(com.unboundid.ldap.sdk.ModificationType.REPLACE,
                        "cn", "Carol Renamed"));

        Assertions.assertEquals("[MODIFIER]", login("Carol", "carol-secret").getAuthorities().toString());
        Assertions.assertEquals(1, users.size());
        Assertions.assertEquals(Role.MODIFIER, users.get("carol").getRole());
        Assertions.assertTrue(users.get("carol").isRoleFromDirectory());
        Assertions.assertEquals(Optional.of("Carol Renamed"), users.get("carol").getFullName());
        Assertions.assertEquals(localPassword, users.get("carol").getPassword());
        Mockito.verify(serviceProcessor, Mockito.times(1)).process(any(CreateUserInput.class));
    }

    @Test
    public void testLocalUserWithTheSameNameIsNotTakenOver() {
        // A local administrator called bob. The LDAP user bob must not get his record
        addLocalUser("bob", "local-secret", Role.ADMIN);

        Assertions.assertNull(login("bob", "bob-secret"));
        Assertions.assertTrue(users.get("bob").getLdapLinked().isEmpty());
        Assertions.assertEquals(Role.ADMIN, users.get("bob").getRole());
        Mockito.verify(serviceProcessor, Mockito.never()).process(any(UpdateUserInput.class));
    }

    @Test
    public void testConnectLocalUserWithAnotherName() {
        // dave is in no group that gives a role: LDAP only confirms who he is
        final User local = addLocalUser("david.old", "local-secret", Role.MODIFIER);
        // LDAP has no "david.old", so the login page has nothing to offer. He can still connect
        Assertions.assertFalse(linker.isLinkOffered("david.old"));
        Assertions.assertFalse(linker.isLinkOffered("unknown"));

        final User linked = linker.link("david.old", "local-secret", "dave", "dave-secret");

        Assertions.assertEquals(local.getId(), linked.getId());
        Assertions.assertEquals("dave", linked.getUsername());
        Assertions.assertEquals(Role.MODIFIER, linked.getRole());
        Assertions.assertEquals(local.getCreated(), linked.getCreated());
        Assertions.assertTrue(linked.getLdapLinked().isPresent());
        Assertions.assertEquals(Optional.of("Dave Nobody"), linked.getFullName());
        Assertions.assertNotEquals(local.getPassword(), linked.getPassword());
        Assertions.assertEquals(1, users.size());

        // From now on he logs in through LDAP, with the role of the local record
        Assertions.assertFalse(linker.isLinkOffered("dave"));
        Assertions.assertEquals("[MODIFIER]", login("dave", "dave-secret").getAuthorities().toString());
        Assertions.assertEquals(1, users.size());
    }

    @Test
    public void testConnectLocalUserWithTheSameName() {
        addLocalUser("bob", "local-secret", Role.ADMIN);

        final User linked = linker.link("bob", "local-secret", "bob", "bob-secret");

        Assertions.assertEquals("bob", linked.getUsername());
        Assertions.assertEquals(Role.ADMIN, linked.getRole());
        // bob is in the group of the editors: at the login the group decides, not the local record
        Assertions.assertEquals("[MODIFIER]", login("bob", "bob-secret").getAuthorities().toString());
    }

    @Test
    public void testConnectIsRefused() {
        addLocalUser("david.old", "local-secret", Role.MODIFIER);
        addLocalUser("carol", "carol-local", Role.READER);
        addLocalUser("admin", "admin-local", Role.ADMIN);

        assertRefused(Reason.LOCAL_CREDENTIALS, "david.old", "wrong", "dave", "dave-secret");
        assertRefused(Reason.LOCAL_CREDENTIALS, "unknown", "local-secret", "dave", "dave-secret");
        assertRefused(Reason.LDAP_CREDENTIALS, "david.old", "local-secret", "dave", "wrong");
        assertRefused(Reason.LDAP_CREDENTIALS, "david.old", "local-secret", "dave", "");
        assertRefused(Reason.LDAP_CREDENTIALS, "david.old", "local-secret", "unknown", "secret");
        // The LDAP name is the name of another user of Castle Mock
        assertRefused(Reason.USERNAME_TAKEN, "david.old", "local-secret", "carol", "carol-secret");
        // admin keeps the local login (castlemock.ldap.local.users) and is never connected
        Assertions.assertFalse(linker.isLinkOffered("admin"));
        assertRefused(Reason.LOCAL_CREDENTIALS, "admin", "admin-local", "dave", "dave-secret");

        users.put("david.old", users.get("david.old").toBuilder().status(Status.LOCKED).build());
        assertRefused(Reason.LOCAL_CREDENTIALS, "david.old", "local-secret", "dave", "dave-secret");

        Mockito.verify(serviceProcessor, Mockito.never()).process(any(UpdateUserInput.class));
    }

    @Test
    public void testConnectWhenTheServerIsDown() {
        addLocalUser("david.old", "local-secret", Role.MODIFIER);
        server.shutDown(true);

        Assertions.assertFalse(linker.isLinkOffered("david.old"));
        assertRefused(Reason.LDAP_UNAVAILABLE, "david.old", "local-secret", "dave", "dave-secret");
    }

    @Test
    public void testNothingIsWrittenWhenTheUserIsUpToDate() {
        login("bob", "bob-secret");
        login("bob", "bob-secret");
        Mockito.verify(serviceProcessor, Mockito.times(1)).process(any(CreateUserInput.class));
        Mockito.verify(serviceProcessor, Mockito.never()).process(any(UpdateUserInput.class));
    }

    @Test
    public void testLocalUserWithTheSameMailboxIsConnected() {
        // Another domain of the same mailbox, and other capitals
        final User local = addLocalUser("bob", "local-secret", Role.ADMIN, "Bob@example.org");

        // The group of bob gives the role, the role of the local record does not count any more
        Assertions.assertEquals("[MODIFIER]", login("bob", "bob-secret").getAuthorities().toString());
        final User connected = users.get("bob");
        Assertions.assertTrue(connected.getLdapLinked().isPresent());
        Assertions.assertEquals(local.getId(), connected.getId());
        Assertions.assertEquals(Role.MODIFIER, connected.getRole());
        Assertions.assertEquals(Status.ACTIVE, connected.getStatus());
        Assertions.assertEquals(Optional.of("Bob Builder"), connected.getFullName());
        Assertions.assertEquals(Optional.of("bob@example.com"), connected.getEmail());
        // The old local password is gone
        Assertions.assertNotEquals(local.getPassword(), connected.getPassword());
        Mockito.verify(serviceProcessor, Mockito.never()).process(any(CreateUserInput.class));

        // The next login is the login of a connected user: nothing is stored again
        Assertions.assertEquals("[MODIFIER]", login("bob", "bob-secret").getAuthorities().toString());
        // One update connected the user, one gave it the role of its group
        Mockito.verify(serviceProcessor, Mockito.times(2)).process(any(UpdateUserInput.class));
    }

    @Test
    public void testLocalUserIsNotConnectedWithoutTheSameMailbox() {
        // Another mailbox
        addLocalUser("bob", "local-secret", Role.ADMIN, "robert@example.com");
        Assertions.assertNull(login("bob", "bob-secret"));
        // The LDAP account has no e-mail
        addLocalUser("carol", "local-secret", Role.ADMIN, "carol@example.com");
        Assertions.assertNull(login("carol", "carol-secret"));
        // The local user has no e-mail
        addLocalUser("alice", "local-secret", Role.READER, "");
        Assertions.assertNull(login("alice", "alice-secret"));

        Assertions.assertTrue(users.values().stream().allMatch(user -> user.getLdapLinked().isEmpty()));
        Mockito.verify(serviceProcessor, Mockito.never()).process(any(UpdateUserInput.class));
    }

    @Test
    public void testLocalUserIsNotConnectedWithAWrongPassword() {
        addLocalUser("bob", "local-secret", Role.ADMIN, "bob@example.com");
        Assertions.assertNull(login("bob", "wrong"));
        Assertions.assertNull(login("bob", "local-secret"));
        Assertions.assertTrue(users.get("bob").getLdapLinked().isEmpty());
    }

    @Test
    public void testLocalUserThatIsNotActiveIsNotConnected() {
        final User local = addLocalUser("bob", "local-secret", Role.ADMIN, "bob@example.com");
        users.put("bob", local.toBuilder().status(Status.LOCKED).build());
        Assertions.assertNull(login("bob", "bob-secret"));
        Assertions.assertTrue(users.get("bob").getLdapLinked().isEmpty());
    }

    @Test
    public void testLocalAccountChosenOnTheLoginPageDoesNotAskLdap() {
        addLocalUser("bob", "local-secret", Role.ADMIN, "bob@example.com");
        final UsernamePasswordAuthenticationToken token =
                UsernamePasswordAuthenticationToken.unauthenticated("bob", "bob-secret");
        token.setDetails(LdapAccountLinker.LOCAL_ACCOUNT);
        Assertions.assertNull(provider.authenticate(token));
        Assertions.assertTrue(users.get("bob").getLdapLinked().isEmpty());

        token.setDetails(LdapAccountLinker.DOMAIN_ACCOUNT);
        Assertions.assertNotNull(provider.authenticate(token));
        Assertions.assertTrue(users.get("bob").getLdapLinked().isPresent());
    }

    @Test
    public void testUserWithALocalLoginIsNeverConnected() throws Exception {
        // "admin" is in the list of the users that keep their local login
        addPerson("admin", "Domain Admin", "admin@example.com");
        addLocalUser("admin", "local-secret", Role.ADMIN, "admin@example.com");
        Assertions.assertNull(login("admin", "admin-secret"));
        Assertions.assertTrue(users.get("admin").getLdapLinked().isEmpty());
        Assertions.assertTrue(linker.isLocalUser("Admin"));
        Assertions.assertFalse(linker.isLocalUser("bob"));
    }

    @Test
    public void testLocalUserWithoutAnLdapAccountIsLeftToTheLocalLogin() {
        // LDAP has no "erin". No password is sent to the server for her
        addLocalUser("erin", "local-secret", Role.MODIFIER, "erin@example.com");
        Assertions.assertNull(login("erin", "local-secret"));
        Assertions.assertTrue(users.get("erin").getLdapLinked().isEmpty());
        Assertions.assertEquals(LdapUserLookup.Result.NOT_FOUND, lookup.find("Erin"));
        Assertions.assertEquals(LdapUserLookup.Result.FOUND, lookup.find("bob"));
        Assertions.assertEquals(LdapUserLookup.Result.NOT_FOUND, lookup.find(" "));
        Assertions.assertEquals(LdapUserLookup.Result.NOT_FOUND, lookup.find("*"));
    }

    @Test
    public void testConnectedUserWithoutAGroupKeepsTheLocalRole() {
        // dave is in no group that gives a role. That only matters for a user that LDAP creates
        addLocalUser("dave", "local-secret", Role.ADMIN, "dave@example.com");
        Assertions.assertNull(login("dave", "dave-secret"));
        users.put("dave", users.get("dave").toBuilder().ldapLinked(new Date()).build());

        Assertions.assertEquals("[ADMIN]", login("dave", "dave-secret").getAuthorities().toString());
        Assertions.assertEquals(Role.ADMIN, users.get("dave").getRole());
    }

    @Test
    public void testLookupWhenTheServerIsDown() {
        Assertions.assertEquals(LdapUserLookup.Result.FOUND, lookup.find("alice"));
        server.shutDown(true);
        // What was answered a moment ago is remembered, a new name cannot be asked
        Assertions.assertEquals(LdapUserLookup.Result.FOUND, lookup.find("alice"));
        Assertions.assertEquals(LdapUserLookup.Result.UNAVAILABLE, lookup.find("bob"));
        addLocalUser("bob", "local-secret", Role.ADMIN, "bob@example.com");
        Assertions.assertNull(login("bob", "bob-secret"));
        Assertions.assertTrue(users.get("bob").getLdapLinked().isEmpty());
    }

    @Test
    public void testConnectingIsOfferedToALocalUserWhoseNameIsInLdap() throws Exception {
        addLocalUser("bob", "local-secret", Role.ADMIN);
        addLocalUser("erin", "local-secret", Role.READER);
        addPerson("admin", "Domain Admin", "admin@example.com");
        addLocalUser("admin", "local-secret", Role.ADMIN);

        Assertions.assertTrue(linker.isLinkOffered("bob"));
        Assertions.assertTrue(linker.isLinkOffered(" Bob "));
        // No account in LDAP, a user with a local login, no user at all
        Assertions.assertFalse(linker.isLinkOffered("erin"));
        Assertions.assertFalse(linker.isLinkOffered("admin"));
        Assertions.assertFalse(linker.isLinkOffered("unknown"));
        Assertions.assertFalse(linker.isLinkOffered(null));

        // Not offered any more once the user is connected, and not to a user that is locked
        linker.link("bob", "local-secret", "bob", "bob-secret");
        Assertions.assertFalse(linker.isLinkOffered("bob"));
        addLocalUser("carol", "local-secret", Role.READER);
        Assertions.assertTrue(linker.isLinkOffered("carol"));
        users.put("carol", users.get("carol").toBuilder().status(Status.LOCKED).build());
        Assertions.assertFalse(linker.isLinkOffered("carol"));
    }

    @Test
    public void testSameMailbox() {
        Assertions.assertTrue(LdapUserAuthenticationProvider.sameMailbox("john.doe@example.com", "John.Doe@example.org"));
        Assertions.assertTrue(LdapUserAuthenticationProvider.sameMailbox(" john@example.com ", "john"));
        Assertions.assertFalse(LdapUserAuthenticationProvider.sameMailbox("john@example.com", "johnny@example.com"));
        Assertions.assertFalse(LdapUserAuthenticationProvider.sameMailbox("", ""));
        Assertions.assertFalse(LdapUserAuthenticationProvider.sameMailbox("@example.com", "@example.com"));
        Assertions.assertFalse(LdapUserAuthenticationProvider.sameMailbox(null, "john@example.com"));
    }

    @Test
    public void testLockedLocalUserIsRejected() {
        login("bob", "bob-secret");
        users.put("bob", users.get("bob").toBuilder().status(Status.LOCKED).build());
        Assertions.assertThrows(LockedException.class, () -> login("bob", "bob-secret"));
    }

    @Test
    public void testServerDownIsLeftToTheLocalLogin() {
        server.shutDown(true);
        Assertions.assertNull(login("alice", "alice-secret"));
    }

    private void assertRefused(final Reason reason, final String username, final String password,
                               final String ldapUsername, final String ldapPassword) {
        final LdapAccountLinkException exception = Assertions.assertThrows(LdapAccountLinkException.class,
                () -> linker.link(username, password, ldapUsername, ldapPassword));
        Assertions.assertEquals(reason, exception.getReason());
    }

    private User addLocalUser(final String username, final String password, final Role role) {
        return addLocalUser(username, password, role, null);
    }

    private User addLocalUser(final String username, final String password, final Role role, final String email) {
        final User user = User.builder()
                .email(email)
                .id("id-" + username)
                .username(username)
                .password(new BCryptPasswordEncoder(4).encode(password))
                .status(Status.ACTIVE)
                .role(role)
                .created(new Date(1000))
                .updated(new Date(1000))
                .build();
        users.put(username.toLowerCase(), user);
        return user;
    }

    @Test
    public void testTheTeamAndThePhotoComeFromTheDirectory() throws Exception {
        server.modify("dn: uid=alice,ou=people,dc=example,dc=com", "changetype: modify",
                "add: department", "department: DevOps", "-",
                "add: thumbnailPhoto", "thumbnailPhoto:: " + java.util.Base64.getEncoder().encodeToString(picture(400, 300)));

        Assertions.assertNotNull(login("alice", "alice-secret"));

        final User alice = users.get("alice");
        Assertions.assertEquals(Optional.of("DevOps"), alice.getTeam());
        final byte[] photo = details.findPhoto(alice.getId()).orElseThrow();
        final java.awt.image.BufferedImage stored = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(photo));
        Assertions.assertEquals(UserPhotoStore.SIZE, stored.getWidth());
        Assertions.assertEquals(96, stored.getHeight());

        // A user without them has no team and no photo, and logs in all the same
        Assertions.assertNotNull(login("carol", "carol-secret"));
        Assertions.assertEquals(Optional.empty(), users.get("carol").getTeam());
        Assertions.assertTrue(details.findPhoto(users.get("carol").getId()).isEmpty());
    }

    @Test
    public void testTheTeamAndThePhotoFollowTheDirectoryAtEveryLogin() throws Exception {
        server.modify("dn: uid=alice,ou=people,dc=example,dc=com", "changetype: modify",
                "add: department", "department: DevOps", "-",
                "add: thumbnailPhoto", "thumbnailPhoto:: " + java.util.Base64.getEncoder().encodeToString(picture(64, 64)));
        login("alice", "alice-secret");
        final String id = users.get("alice").getId();
        Assertions.assertTrue(details.findPhoto(id).isPresent());

        server.modify("dn: uid=alice,ou=people,dc=example,dc=com", "changetype: modify",
                "replace: department", "department: Support");
        login("alice", "alice-secret");
        Assertions.assertEquals(Optional.of("Support"), users.get("alice").getTeam());

        server.modify("dn: uid=alice,ou=people,dc=example,dc=com", "changetype: modify",
                "delete: department", "-", "delete: thumbnailPhoto");
        login("alice", "alice-secret");
        Assertions.assertEquals(Optional.empty(), users.get("alice").getTeam());
        Assertions.assertTrue(details.findPhoto(id).isEmpty());
    }

    @Test
    public void testAValueThatIsNotAPictureIsNoPhotoAndNoError() throws Exception {
        server.modify("dn: uid=alice,ou=people,dc=example,dc=com", "changetype: modify",
                "add: thumbnailPhoto", "thumbnailPhoto:: " + java.util.Base64.getEncoder().encodeToString(new byte[]{1, 2, 3, 4}));

        Assertions.assertNotNull(login("alice", "alice-secret"));
        Assertions.assertTrue(details.findPhoto(users.get("alice").getId()).isEmpty());
    }

    @Test
    public void testALocalUserThatIsConnectedGetsTheTeamAndThePhoto() throws Exception {
        server.modify("dn: uid=bob,ou=people,dc=example,dc=com", "changetype: modify",
                "add: department", "department: Builders", "-",
                "add: thumbnailPhoto", "thumbnailPhoto:: " + java.util.Base64.getEncoder().encodeToString(picture(64, 64)));
        users.put("bob", User.builder()
                .id("id-bob")
                .username("bob")
                .password("old")
                .email("bob@example.com")
                .status(Status.ACTIVE)
                .role(Role.READER)
                .created(new Date())
                .updated(new Date())
                .build());
        Assertions.assertEquals(Optional.empty(), users.get("bob").getTeam());

        Assertions.assertNotNull(login("bob", "bob-secret"));

        Assertions.assertEquals(Optional.of("Builders"), users.get("bob").getTeam());
        Assertions.assertTrue(details.findPhoto("id-bob").isPresent());
    }

    private static byte[] picture(final int width, final int height) throws Exception {
        final java.awt.image.BufferedImage image =
                new java.awt.image.BufferedImage(width, height, java.awt.image.BufferedImage.TYPE_INT_RGB);
        final java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(image, "jpg", output);
        return output.toByteArray();
    }

    private Authentication login(final String username, final String password) {
        return provider.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(username, password));
    }

    private void addPerson(final String uid, final String name, final String mail) throws Exception {
        final java.util.List<String> lines = new java.util.ArrayList<>(List.of(
                "dn: uid=" + uid + ",ou=people,dc=example,dc=com",
                "objectClass: inetOrgPerson",
                "uid: " + uid,
                "cn: " + name,
                "sn: " + name,
                "userPassword: " + uid + "-secret"));
        if (mail != null) {
            lines.add("mail: " + mail);
        }
        server.add(lines.toArray(new String[0]));
    }

    private void leaveGroup(final String group, final String uid) throws Exception {
        server.modify("cn=" + group + ",ou=groups,dc=example,dc=com",
                new com.unboundid.ldap.sdk.Modification(com.unboundid.ldap.sdk.ModificationType.DELETE,
                        "member", "uid=" + uid + ",ou=people,dc=example,dc=com"));
    }

    /** CASTLEMOCK-0062: a user removed from the group of the administrators does not stay ADMIN */
    @Test
    public void testUserRemovedFromTheAdminGroupLosesTheRole() throws Exception {
        Assertions.assertEquals("[ADMIN]", login("alice", "alice-secret").getAuthorities().toString());
        Assertions.assertTrue(users.get("alice").isRoleFromDirectory());

        leaveGroup("mock-admins", "alice");

        // alice is still an editor
        Assertions.assertEquals("[MODIFIER]", login("alice", "alice-secret").getAuthorities().toString());
        Assertions.assertEquals(Role.MODIFIER, users.get("alice").getRole());
    }

    @Test
    public void testUserRemovedFromEveryGroupIsRefusedAndLosesTheRole() throws Exception {
        login("alice", "alice-secret");
        leaveGroup("mock-admins", "alice");
        leaveGroup("mock-editors", "alice");

        Assertions.assertThrows(BadCredentialsException.class, () -> login("alice", "alice-secret"));
        // A login that is still open reads the stored role, so it is no administrator any more
        Assertions.assertEquals(Role.READER, users.get("alice").getRole());
        // Not let in at the next try either
        Assertions.assertThrows(BadCredentialsException.class, () -> login("alice", "alice-secret"));
    }

    @Test
    public void testUserRemovedFromEveryGroupGetsTheDefaultRole() throws Exception {
        withDefaultRole("READER");
        login("alice", "alice-secret");
        leaveGroup("mock-admins", "alice");
        leaveGroup("mock-editors", "alice");

        Assertions.assertEquals("[READER]", login("alice", "alice-secret").getAuthorities().toString());
        Assertions.assertEquals(Role.READER, users.get("alice").getRole());
        Assertions.assertFalse(users.get("alice").isRoleFromDirectory());
    }

    @Test
    public void testRoleSetByHandIsKeptWithoutAGroupAndReplacedByAGroup() throws Exception {
        withDefaultRole("READER");
        login("dave", "dave-secret");
        // An administrator raises dave by hand: no group gives dave a role, so it stays
        users.put("dave", users.get("dave").toBuilder().role(Role.ADMIN).build());
        Assertions.assertEquals("[ADMIN]", login("dave", "dave-secret").getAuthorities().toString());

        // Once a group gives dave a role, the group decides
        addGroup("mock-readers-2", "dave");
        properties.getRole().setReader(List.of("mock-readers", "mock-readers-2"));
        final LdapSecurityConfig config = new LdapSecurityConfig();
        provider = config.ldapLogin(contextSource, properties, serviceProcessor, lookup, details).provider();
        Assertions.assertEquals("[READER]", login("dave", "dave-secret").getAuthorities().toString());
        Assertions.assertTrue(users.get("dave").isRoleFromDirectory());
    }

    @Test
    public void testTheLastAdministratorKeepsTheRole() throws Exception {
        login("alice", "alice-secret");
        lastAdministrators.add(users.get("alice").getId());
        leaveGroup("mock-admins", "alice");

        // Otherwise nobody could set a role any more
        Assertions.assertEquals("[ADMIN]", login("alice", "alice-secret").getAuthorities().toString());
        Assertions.assertEquals(Role.ADMIN, users.get("alice").getRole());
    }

    @Test
    public void testRolesAreSetByHandWhenNoGroupGivesARole() throws Exception {
        login("alice", "alice-secret");
        properties.getRole().setAdmin(List.of());
        properties.getRole().setModifier(List.of());
        properties.getRole().setReader(List.of());
        withDefaultRole("READER");

        Assertions.assertEquals("[ADMIN]", login("alice", "alice-secret").getAuthorities().toString());
    }

    private void addGroup(final String name, final String... members) throws Exception {
        final java.util.List<String> lines = new java.util.ArrayList<>(List.of(
                "dn: cn=" + name + ",ou=groups,dc=example,dc=com",
                "objectClass: groupOfNames",
                "cn: " + name));
        for (String member : members) {
            lines.add("member: uid=" + member + ",ou=people,dc=example,dc=com");
        }
        server.add(lines.toArray(new String[0]));
    }

}
