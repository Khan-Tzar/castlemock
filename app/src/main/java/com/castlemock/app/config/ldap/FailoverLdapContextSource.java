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

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.ldap.DefaultSpringSecurityContextSource;

import javax.naming.CommunicationException;
import javax.naming.Context;
import javax.naming.NamingException;
import javax.naming.ServiceUnavailableException;
import javax.naming.directory.DirContext;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/**
 * A context source for a list of LDAP servers. The servers are tried in the given order and the
 * next one is used only when the one before it does not answer.
 * <p>
 * Java tries the addresses of a provider URL in order by itself, but it waits for the whole connect
 * timeout of a dead server at every connection and it does not say which server it left out. Here
 * each connection is opened to one server: a server that did not answer is skipped for a short
 * time, and the log names it.
 * <p>
 * Only a server that cannot be reached moves the connection to the next one. An answer of a
 * server, a refused password among them, is final: a wrong password is not sent to every server.
 */
public class FailoverLdapContextSource extends DefaultSpringSecurityContextSource {

    private static final Logger LOGGER = LoggerFactory.getLogger(FailoverLdapContextSource.class);

    /** How long a server that did not answer is left out, in milliseconds */
    static final long SKIP_MILLIS = 60_000L;

    private final Map<String, Long> skippedUntil = new ConcurrentHashMap<>();
    private LongSupplier clock = System::currentTimeMillis;

    /**
     * @param providerUrl One or more addresses separated by a space, each with its base DN
     */
    public FailoverLdapContextSource(final String providerUrl) {
        super(providerUrl);
    }

    /**
     * @param urls   The addresses of the servers, in the order in which they are tried
     * @param baseDn The base DN, it is added to each address
     */
    public FailoverLdapContextSource(final List<String> urls, final String baseDn) {
        super(urls, baseDn);
    }

    void setClock(final LongSupplier clock) {
        this.clock = clock;
    }

    @Override
    protected DirContext getDirContextInstance(final Hashtable<String, Object> environment) throws NamingException {
        final List<String> servers = List.of(String.valueOf(environment.get(Context.PROVIDER_URL)).trim().split("\\s+"));
        if (servers.size() < 2) {
            return super.getDirContextInstance(environment);
        }
        final long now = clock.getAsLong();
        final List<String> order = new ArrayList<>();
        servers.stream().filter(server -> skippedUntil.getOrDefault(server, 0L) <= now).forEach(order::add);
        // When every server is left out, all of them are tried again
        servers.stream().filter(server -> !order.contains(server)).forEach(order::add);

        NamingException last = null;
        for (final String server : order) {
            final Hashtable<String, Object> single = new Hashtable<>(environment);
            single.put(Context.PROVIDER_URL, server);
            try {
                final DirContext context = super.getDirContextInstance(single);
                if (skippedUntil.remove(server) != null) {
                    LOGGER.info("The LDAP server {} answers again", withoutPath(server));
                }
                if (last != null) {
                    LOGGER.warn("The LDAP login is served by {}", withoutPath(server));
                }
                return context;
            } catch (NamingException exception) {
                if (!isNoAnswer(exception)) {
                    throw exception;
                }
                skippedUntil.put(server, clock.getAsLong() + SKIP_MILLIS);
                LOGGER.warn("The LDAP server {} does not answer, it is left out for {} seconds: {}",
                        withoutPath(server), SKIP_MILLIS / 1000, exception.toString());
                last = exception;
            }
        }
        throw last;
    }

    /**
     * A server that cannot be reached, or that takes the connection and then stays silent. Java
     * reports the second case, a read timeout, as a plain NamingException.
     */
    private static boolean isNoAnswer(final NamingException exception) {
        if (exception instanceof CommunicationException || exception instanceof ServiceUnavailableException) {
            return true;
        }
        if (exception.getRootCause() instanceof IOException) {
            return true;
        }
        return exception.getClass() == NamingException.class
                && String.valueOf(exception.getMessage()).contains("timed out");
    }

    /** The address without the base DN, as it is written in the setting */
    private static String withoutPath(final String url) {
        final int scheme = url.indexOf("://");
        final int path = url.indexOf('/', scheme < 0 ? 0 : scheme + 3);
        return path < 0 ? url : url.substring(0, path);
    }

}
