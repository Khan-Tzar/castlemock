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

package com.castlemock.web.core.forward;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The hosts that a mock may forward to. A REST method, a SOAP operation and a gRPC method can
 * send the calls they get on to a real system (the statuses "Forwarded", "Recording" and
 * "Record once", and the automatic forward when no mock response matches). Whoever may change
 * a project names that system, so without a limit a mock can be made to call any address that
 * the server reaches, an internal one included.
 * <p>
 * The setting CASTLEMOCK_FORWARD_HOSTS names the allowed hosts. While it is empty, which it is
 * until somebody sets it, every host is allowed and nothing changes. An address is always
 * saved as the user wrote it; the list is asked at the moment of the call, so a change of the
 * list counts at once for every project.
 */
@Component
public final class ForwardHosts {

    /** A call that is not forwarded because its host is not allowed; the message is written for the caller */
    public static final class RefusedException extends RuntimeException {

        private static final long serialVersionUID = 1L;

        public RefusedException(final String message) {
            super(message);
        }
    }

    /** The name of the setting as the team that runs Castle Mock sets it */
    public static final String SETTING = "CASTLEMOCK_FORWARD_HOSTS";

    private static final Logger LOGGER = LoggerFactory.getLogger(ForwardHosts.class);
    private static final java.util.regex.Pattern AUTHORITY = java.util.regex.Pattern.compile("([A-Za-z0-9._-]+)(?::(\\d{1,5}))?");

    private final List<String> hosts;

    /** No limit: every host is allowed */
    public ForwardHosts() {
        this("", false);
    }

    /**
     * @param hosts the hosts that mocks may forward to, with commas between them: a name or an
     *              address, with a port (host:8080) to allow that port only, a name that starts
     *              with *. for everything under a domain, or * alone for every host. Empty: no limit
     */
    @Autowired
    public ForwardHosts(@Value("${castlemock.forward.hosts:}") final String hosts) {
        this(hosts, true);
    }

    /** @param said false for the stand-in of a class that has not got the one of the installation yet: it says nothing in the log */
    private ForwardHosts(final String hosts, final boolean said) {
        final List<String> allowed = new ArrayList<>();
        for (String host : (hosts == null ? "" : hosts).split("[,;\\s]+")) {
            if (!host.isBlank()) {
                allowed.add(host.trim().toLowerCase(Locale.ROOT));
            }
        }
        this.hosts = List.copyOf(allowed);
        if (!said) {
            return;
        }
        if (this.hosts.isEmpty()) {
            LOGGER.info("Mocks may forward to every host ({} is not set)", SETTING);
        } else {
            LOGGER.info("Mocks forward only to these hosts ({}): {}", SETTING, String.join(", ", this.hosts));
        }
    }

    /** The allowed hosts as they are set; empty when there is no limit */
    public List<String> getHosts() {
        return hosts;
    }

    /** False while every host is allowed */
    public boolean isLimited() {
        return !hosts.isEmpty();
    }

    /**
     * Why Castle Mock does not forward to this address, in words for the user, or null when it
     * does. The address is a URL (http://host:8080/path) or, for gRPC, host:port with or
     * without grpc:// or grpcs:// in front.
     */
    public String refused(final String endpoint) {
        if (hosts.isEmpty() || endpoint == null || endpoint.isBlank()) {
            return null;
        }
        final String address = endpoint.strip();
        final URI uri;
        try {
            uri = URI.create(address.matches("^[A-Za-z][A-Za-z0-9+.-]*://.*") ? address : "grpc://" + address);
        } catch (IllegalArgumentException exception) {
            return unreadable(address);
        }
        String name = uri.getHost();
        int named = uri.getPort();
        if (name == null && uri.getRawAuthority() != null) {
            // A name with an underscore, as the services of docker compose have, is no host for
            // java.net.URI, but it is one for the connection
            final String authority = uri.getRawAuthority().substring(uri.getRawAuthority().lastIndexOf('@') + 1);
            final java.util.regex.Matcher matcher = AUTHORITY.matcher(authority);
            if (matcher.matches()) {
                name = matcher.group(1);
                named = matcher.group(2) == null ? -1 : Integer.parseInt(matcher.group(2));
            }
        }
        if (name == null || name.isEmpty()) {
            return unreadable(address);
        }
        final String scheme = uri.getScheme().toLowerCase(Locale.ROOT);
        // "[::1]" is written with the brackets in the list too, and without them
        final String host = name.toLowerCase(Locale.ROOT).replaceAll("^\\[|]$", "");
        final int port = named >= 0 ? named
                : scheme.equals("https") ? 443 : scheme.equals("http") ? 80 : -1;
        for (String allowed : hosts) {
            if (allowed.equals("*") || allowed.equals(host) || allowed.equals("[" + host + "]")
                    || (port >= 0 && (allowed.equals(host + ":" + port) || allowed.equals("[" + host + "]:" + port)))
                    || (allowed.startsWith("*.") && host.endsWith(allowed.substring(1)))) {
                return null;
            }
        }
        return "Castle Mock does not forward to the host " + host + ": it is not in the list of the hosts that mocks "
                + "may forward to. Allowed: " + String.join(", ", hosts) + ". The team that runs Castle Mock adds a host "
                + "to the setting " + SETTING + ".";
    }

    private String unreadable(final String address) {
        final String shown = address.length() > 200 ? address.substring(0, 200) + "..." : address;
        return "Castle Mock does not forward to \"" + shown.replaceAll("[\\p{Cntrl}]", "?") + "\": the host of this address "
                + "cannot be read, and only these hosts are allowed: " + String.join(", ", hosts)
                + " (setting " + SETTING + "). Write it as http://host:port/path, or host:port for gRPC.";
    }
}
