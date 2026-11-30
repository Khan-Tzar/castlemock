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

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * Turns the LDAP groups of a user into a Castle Mock role.
 */
public class LdapRoleMapper {

    private final Set<String> adminGroups;
    private final Set<String> modifierGroups;
    private final Set<String> readerGroups;

    public LdapRoleMapper(final LdapProperties.RoleMapping mapping) {
        this.adminGroups = toSet(mapping.getAdmin());
        this.modifierGroups = toSet(mapping.getModifier());
        this.readerGroups = toSet(mapping.getReader());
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
