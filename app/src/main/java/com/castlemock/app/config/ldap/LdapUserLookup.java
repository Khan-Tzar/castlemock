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
import org.springframework.dao.IncorrectResultSizeDataAccessException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.ldap.search.LdapUserSearch;

import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tells whether a username has an account in LDAP, without a password. The local login uses it:
 * a local user whose name is not in LDAP keeps the local password, a local user whose name is
 * in LDAP signs in with the domain account.
 * <p>
 * The answer is remembered for a short time. A script that calls the REST API with HTTP Basic
 * logs in with every request, and should not cause a search on the LDAP server every time.
 */
public class LdapUserLookup {

    public enum Result {
        /** LDAP has an account with this name */
        FOUND,
        /** LDAP has no account with this name */
        NOT_FOUND,
        /** The LDAP server did not answer, so it is not known */
        UNAVAILABLE
    }

    static final long ANSWER_SECONDS = 60;
    static final long UNAVAILABLE_SECONDS = 30;
    private static final int MAX_ANSWERS = 10000;
    private static final Logger LOGGER = LoggerFactory.getLogger(LdapUserLookup.class);

    private final LdapUserSearch userSearch;
    private final long answerNanos;
    private final long unavailableNanos;
    private final Map<String, Answer> answers = new ConcurrentHashMap<>();
    private volatile long unavailableSince;
    private volatile boolean unavailable;

    public LdapUserLookup(final LdapUserSearch userSearch) {
        this(userSearch, ANSWER_SECONDS, UNAVAILABLE_SECONDS);
    }

    LdapUserLookup(final LdapUserSearch userSearch, final long answerSeconds, final long unavailableSeconds) {
        this.userSearch = Objects.requireNonNull(userSearch, "userSearch");
        this.answerNanos = answerSeconds * 1_000_000_000L;
        this.unavailableNanos = unavailableSeconds * 1_000_000_000L;
    }

    public Result find(final String username) {
        final String name = username == null ? "" : username.trim();
        if (name.isEmpty()) {
            return Result.NOT_FOUND;
        }
        final String key = name.toLowerCase(Locale.ROOT);
        final long now = System.nanoTime();
        final Answer remembered = answers.get(key);
        if (remembered != null && now - remembered.at < answerNanos) {
            return remembered.found ? Result.FOUND : Result.NOT_FOUND;
        }
        // A server that does not answer is not asked again with every login, each try waits for the timeout
        if (unavailable && now - unavailableSince < unavailableNanos) {
            return Result.UNAVAILABLE;
        }

        boolean found;
        try {
            userSearch.searchForUser(name);
            found = true;
        } catch (UsernameNotFoundException exception) {
            found = false;
        } catch (IncorrectResultSizeDataAccessException exception) {
            // More than one account answers to the name
            found = true;
        } catch (RuntimeException exception) {
            if (!unavailable) {
                LOGGER.warn("The LDAP server cannot be asked whether a user has an account there, "
                        + "meanwhile the local users that are not connected sign in with their local password: {}", exception.toString());
            }
            unavailableSince = now;
            unavailable = true;
            return Result.UNAVAILABLE;
        }
        if (unavailable) {
            unavailable = false;
            LOGGER.info("The LDAP server answers again");
        }
        if (answers.size() >= MAX_ANSWERS) {
            answers.clear();
        }
        answers.put(key, new Answer(found, now));
        return found ? Result.FOUND : Result.NOT_FOUND;
    }

    private record Answer(boolean found, long at) {
    }

}
