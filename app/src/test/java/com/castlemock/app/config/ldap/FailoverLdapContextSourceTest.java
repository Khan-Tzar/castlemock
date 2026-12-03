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

import com.unboundid.ldap.listener.InMemoryDirectoryServer;
import com.unboundid.ldap.listener.InMemoryDirectoryServerConfig;
import com.unboundid.ldap.listener.InMemoryListenerConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ldap.AuthenticationException;
import org.springframework.ldap.CommunicationException;

import javax.naming.directory.DirContext;
import java.net.ServerSocket;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

public class FailoverLdapContextSourceTest {

    private static final String BASE = "dc=example,dc=com";

    private InMemoryDirectoryServer first;
    private InMemoryDirectoryServer second;
    private String deadUrl;
    /** A server that takes a connection and closes it at once, and counts how often it was tried */
    private ServerSocket broken;
    private final AtomicInteger brokenTried = new AtomicInteger();
    private final AtomicLong now = new AtomicLong(1_000_000L);

    @BeforeEach
    public void setup() throws Exception {
        first = server();
        second = server();
        // A port that nothing listens on
        try (ServerSocket socket = new ServerSocket(0)) {
            deadUrl = "ldap://localhost:" + socket.getLocalPort();
        }
        broken = new ServerSocket(0);
        final Thread thread = new Thread(() -> {
            while (!broken.isClosed()) {
                try {
                    broken.accept().close();
                    brokenTried.incrementAndGet();
                } catch (Exception exception) {
                    return;
                }
            }
        });
        thread.setDaemon(true);
        thread.start();
    }

    @AfterEach
    public void tearDown() throws Exception {
        first.shutDown(true);
        second.shutDown(true);
        broken.close();
    }

    @Test
    public void testFirstServerIsUsedWhileItAnswers() throws Exception {
        final FailoverLdapContextSource source = source(url(first), brokenUrl());

        read(source);
        read(source);

        Assertions.assertEquals(0, brokenTried.get());
    }

    @Test
    public void testNextServerWhenTheFirstDoesNotAnswer() throws Exception {
        read(source(deadUrl, url(second)));
        read(source(brokenUrl(), url(second)));
        Assertions.assertEquals(1, brokenTried.get());
    }

    @Test
    public void testServerThatDoesNotAnswerIsLeftOutForATimeAndThenTriedAgain() throws Exception {
        final FailoverLdapContextSource source = source(brokenUrl(), url(second));

        read(source);
        read(source);
        read(source);
        Assertions.assertEquals(1, brokenTried.get());

        now.addAndGet(FailoverLdapContextSource.SKIP_MILLIS + 1);
        read(source);
        Assertions.assertEquals(2, brokenTried.get());
        read(source);
        Assertions.assertEquals(2, brokenTried.get());
    }

    @Test
    public void testRefusedPasswordIsNotSentToTheNextServer() {
        final FailoverLdapContextSource source = source(url(first), brokenUrl());

        Assertions.assertThrows(AuthenticationException.class,
                () -> source.getContext("cn=search,dc=example,dc=com", "wrong"));

        Assertions.assertEquals(0, brokenTried.get());
    }

    @Test
    public void testAllServersDown() {
        final FailoverLdapContextSource source = source(deadUrl, deadUrl.replace("localhost", "127.0.0.1"));

        Assertions.assertThrows(CommunicationException.class, source::getReadOnlyContext);
        // Left out or not, they are all tried again at the next login
        Assertions.assertThrows(CommunicationException.class, source::getReadOnlyContext);
    }

    @Test
    public void testBaseDnInsideEachAddress() throws Exception {
        final FailoverLdapContextSource source =
                new FailoverLdapContextSource(deadUrl + "/" + BASE + " " + url(second) + "/" + BASE);
        prepare(source);

        read(source);

        Assertions.assertEquals(BASE, source.getBaseLdapPathAsString());
    }

    @Test
    public void testAddressesOfTheSetting() {
        Assertions.assertEquals(List.of("ldap://a:389"), LdapProperties.toUrls(" ldap://a:389 "));
        Assertions.assertEquals(List.of("ldap://a:389", "ldaps://b:636"), LdapProperties.toUrls("ldap://a:389 ldaps://b:636"));
        Assertions.assertEquals(List.of("ldap://a:389", "ldaps://b:636", "ldap://c"), LdapProperties.toUrls("ldap://a:389,ldaps://b:636 , ldap://c"));
        // A comma inside a base DN does not split
        Assertions.assertEquals(List.of("ldap://a/dc=example,dc=com", "ldap://b/dc=example,dc=com"),
                LdapProperties.toUrls("ldap://a/dc=example,dc=com ldap://b/dc=example,dc=com"));
        Assertions.assertEquals(List.of("ldap://a/dc=example,dc=com", "ldap://b/dc=example,dc=com"),
                LdapProperties.toUrls("ldap://a/dc=example,dc=com,ldap://b/dc=example,dc=com"));
        Assertions.assertEquals(List.of(), LdapProperties.toUrls("  "));
        Assertions.assertEquals(List.of(), LdapProperties.toUrls(null));
    }

    private FailoverLdapContextSource source(final String... urls) {
        final FailoverLdapContextSource source = new FailoverLdapContextSource(List.of(urls), BASE);
        prepare(source);
        return source;
    }

    private void prepare(final FailoverLdapContextSource source) {
        source.setUserDn("cn=search,dc=example,dc=com");
        source.setPassword("search-secret");
        source.setClock(now::get);
        source.afterPropertiesSet();
    }

    private static void read(final FailoverLdapContextSource source) throws Exception {
        final DirContext context = source.getReadOnlyContext();
        Assertions.assertNotNull(context.getAttributes(""));
        context.close();
    }

    private String brokenUrl() {
        return "ldap://localhost:" + broken.getLocalPort();
    }

    private static String url(final InMemoryDirectoryServer server) {
        return "ldap://localhost:" + server.getListenPort();
    }

    private static InMemoryDirectoryServer server() throws Exception {
        final InMemoryDirectoryServerConfig config = new InMemoryDirectoryServerConfig(BASE);
        config.setListenerConfigs(InMemoryListenerConfig.createLDAPConfig("test", 0));
        config.addAdditionalBindCredentials("cn=search,dc=example,dc=com", "search-secret");
        config.setSchema(null);
        final InMemoryDirectoryServer server = new InMemoryDirectoryServer(config);
        server.add("dn: dc=example,dc=com", "objectClass: top", "objectClass: domain", "dc: example");
        server.startListening();
        return server;
    }

}
