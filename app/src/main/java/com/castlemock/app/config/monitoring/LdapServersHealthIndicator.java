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


package com.castlemock.app.config.monitoring;

import com.castlemock.app.config.ldap.LdapEnabledCondition;
import com.castlemock.app.config.ldap.LdapProperties;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.context.annotation.Conditional;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Says for each LDAP server whether it can be reached. It is information only: the answer is
 * always UP, because the mocks and the local users work without LDAP, and a restart of Castle
 * Mock does not bring an LDAP server back.
 */
@Component("ldapServers")
@Conditional(LdapEnabledCondition.class)
public class LdapServersHealthIndicator implements HealthIndicator {

    private static final int CONNECT_TIMEOUT_MILLIS = 2000;
    /** The monitoring asks often, the servers are asked once in this time */
    private static final long KEPT_MILLIS = 30_000L;

    private final List<String> servers;
    private Map<String, String> last = Map.of();
    private long lastChecked;

    public LdapServersHealthIndicator(final Environment environment) {
        this.servers = LdapProperties.toUrls(environment.getProperty(LdapEnabledCondition.URL_PROPERTY, ""));
    }

    @Override
    public synchronized Health health() {
        final long now = System.currentTimeMillis();
        if (last.isEmpty() || now - lastChecked > KEPT_MILLIS) {
            final Map<String, String> states = new LinkedHashMap<>();
            for (final String server : servers) {
                states.put(address(server), reach(server));
            }
            last = states;
            lastChecked = now;
        }
        final Health.Builder health = Health.up();
        last.forEach(health::withDetail);
        health.withDetail("reachable", last.values().stream().filter("UP"::equals).count() + " of " + last.size());
        return health.build();
    }

    private static String reach(final String server) {
        try {
            final URI uri = URI.create(address(server));
            final int port = uri.getPort() > 0 ? uri.getPort() : ("ldaps".equalsIgnoreCase(uri.getScheme()) ? 636 : 389);
            try (Socket socket = new Socket()) {
                socket.connect(new InetSocketAddress(uri.getHost(), port), CONNECT_TIMEOUT_MILLIS);
            }
            return "UP";
        } catch (Exception exception) {
            return "DOWN: " + exception.getClass().getSimpleName();
        }
    }

    /** The address without the base DN */
    private static String address(final String server) {
        final int scheme = server.indexOf("://");
        final int path = server.indexOf('/', scheme < 0 ? 0 : scheme + 3);
        return path < 0 ? server : server.substring(0, path);
    }

}
