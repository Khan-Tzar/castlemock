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

import com.castlemock.web.core.security.UserDirectoryDetails;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ldap.core.DirContextOperations;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.Optional;

/**
 * Reads the photo and the team of a user from the LDAP entry at the login. Each of the two is
 * read only when the name of its attribute is set (<code>castlemock.ldap.photo.attribute</code>,
 * <code>castlemock.ldap.team.attribute</code>). A user without the attribute gets no photo and
 * an empty team, never an error: these are decorations, the login does not depend on them.
 */
public class LdapDirectoryDetails implements UserDirectoryDetails {

    /** A team name is shown in a table, a longer value is cut */
    static final int MAX_TEAM_LENGTH = 100;

    private static final Logger LOGGER = LoggerFactory.getLogger(LdapDirectoryDetails.class);

    private final String photoAttribute;
    private final String teamAttribute;
    private final UserPhotoStore photoStore;

    public LdapDirectoryDetails(final String photoAttribute, final String teamAttribute,
                                final UserPhotoStore photoStore) {
        this.photoAttribute = clean(photoAttribute);
        this.teamAttribute = clean(teamAttribute);
        this.photoStore = Objects.requireNonNull(photoStore, "photoStore");
    }

    @Override
    public boolean isPhotoEnabled() {
        return !photoAttribute.isEmpty();
    }

    @Override
    public boolean isTeamEnabled() {
        return !teamAttribute.isEmpty();
    }

    @Override
    public Optional<byte[]> findPhoto(final String userId) {
        return isPhotoEnabled() ? photoStore.find(userId) : Optional.empty();
    }

    @Override
    public void deletePhoto(final String userId) {
        photoStore.delete(userId);
    }

    /**
     * @return The team of the entry: empty text when the entry has none, and no value at all when
     * the team is not read from the directory, so that a stored team is left alone
     */
    public Optional<String> team(final DirContextOperations entry) {
        if (!isTeamEnabled()) {
            return Optional.empty();
        }
        try {
            final String team = Optional.ofNullable(entry.getStringAttribute(teamAttribute))
                    .map(value -> value.replaceAll("\\p{Cntrl}", " ").trim())
                    .orElse("");
            return Optional.of(team.length() > MAX_TEAM_LENGTH ? team.substring(0, MAX_TEAM_LENGTH) : team);
        } catch (RuntimeException exception) {
            LOGGER.debug("The attribute {} of {} cannot be read as text: {}", teamAttribute, entry.getDn(), exception.toString());
            return Optional.of("");
        }
    }

    /**
     * Stores the photo of the entry for the user, or takes the stored one away when the entry has none.
     */
    public void refreshPhoto(final String userId, final DirContextOperations entry) {
        if (!isPhotoEnabled()) {
            return;
        }
        try {
            photoStore.save(userId, photo(entry));
        } catch (RuntimeException exception) {
            LOGGER.warn("Unable to refresh the photo of the user with the id {}: {}", userId, exception.toString());
        }
    }

    private byte[] photo(final DirContextOperations entry) {
        final Object value = entry.getObjectAttribute(photoAttribute);
        if (value instanceof byte[] bytes) {
            return bytes;
        }
        if (value instanceof String text) {
            // The directory gave the bytes as text: the attribute is not known as binary there.
            // Each byte arrives as one character when the text was read as ISO-8859-1
            LOGGER.debug("The attribute {} of {} came as text, not as bytes", photoAttribute, entry.getDn());
            return text.getBytes(StandardCharsets.ISO_8859_1);
        }
        return null;
    }

    String getPhotoAttribute() {
        return photoAttribute;
    }

    private static String clean(final String attribute) {
        return attribute == null ? "" : attribute.trim();
    }

}
