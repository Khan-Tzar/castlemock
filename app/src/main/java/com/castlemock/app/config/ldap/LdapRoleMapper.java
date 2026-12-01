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

import com.castlemock.model.core.user.Role;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * Turns the LDAP groups of a user into a Castle Mock role. A default role, when one is set, is
 * the role of a user that the groups give none.
 */
public class LdapRoleMapper {

    private final Set<String> adminGroups;
    private final Set<String> modifierGroups;
    private final Set<String> readerGroups;
    private final Role defaultRole;

    public LdapRoleMapper(final LdapProperties.RoleMapping mapping) {
        this(mapping, "");
    }

    /**
     * @param defaultRole READER, MODIFIER or ADMIN, in any case, or empty for no default role
     * @throws IllegalArgumentException When the default role is none of them
     */
    public LdapRoleMapper(final LdapProperties.RoleMapping mapping, final String defaultRole) {
        this.adminGroups = toSet(mapping.getAdmin());
        this.modifierGroups = toSet(mapping.getModifier());
        this.readerGroups = toSet(mapping.getReader());
        this.defaultRole = toDefaultRole(defaultRole);
    }

    /**
     * @return The role of a user that the groups give none, or empty when such a user is refused
     */
    public Optional<Role> getDefaultRole() {
        return Optional.ofNullable(defaultRole);
    }

    /**
     * @return False when no group gives a role, the groups of a user do not have to be read then
     */
    public boolean hasGroups() {
        return !adminGroups.isEmpty() || !modifierGroups.isEmpty() || !readerGroups.isEmpty();
    }

    /**
     * @param groups The names of the groups that the user is a member of
     * @return The highest role that the groups give, or empty when they give none
     */
    public Optional<Role> toRole(final Collection<String> groups) {
        if (containsAny(adminGroups, groups)) {
            return Optional.of(Role.ADMIN);
        } else if (containsAny(modifierGroups, groups)) {
            return Optional.of(Role.MODIFIER);
        } else if (containsAny(readerGroups, groups)) {
            return Optional.of(Role.READER);
        }
        return Optional.empty();
    }

    private static Role toDefaultRole(final String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        final String name = value.trim().toUpperCase(Locale.ROOT);
        return Arrays.stream(Role.values())
                .filter(role -> role.name().equals(name))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("The default role of the LDAP users (CASTLEMOCK_LDAP_DEFAULT_ROLE) is \""
                        + value.trim() + "\". It can be " + Arrays.toString(Role.values()) + " or empty"));
    }

    private static boolean containsAny(final Set<String> mapped, final Collection<String> groups) {
        return groups.stream()
                .map(String::trim)
                .anyMatch(mapped::contains);
    }

    private static Set<String> toSet(final List<String> names) {
        // Group names are not case sensitive in LDAP
        final Set<String> result = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        if (names != null) {
            names.stream()
                    .map(String::trim)
                    .filter(name -> !name.isEmpty())
                    .forEach(result::add);
        }
        return result;
    }

}
