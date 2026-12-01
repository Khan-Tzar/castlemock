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
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

public class LdapRoleMapperTest {

    @Test
    public void testHighestRoleWins() {
        final LdapRoleMapper mapper = mapper();
        Assertions.assertEquals(Optional.of(Role.ADMIN), mapper.toRole(List.of("mock-readers", "mock-admins")));
        Assertions.assertEquals(Optional.of(Role.MODIFIER), mapper.toRole(List.of("mock-readers", "mock-editors")));
        Assertions.assertEquals(Optional.of(Role.READER), mapper.toRole(List.of("mock-readers", "other")));
    }

    @Test
    public void testGroupNamesAreNotCaseSensitive() {
        Assertions.assertEquals(Optional.of(Role.ADMIN), mapper().toRole(List.of("Mock-Admins")));
        Assertions.assertEquals(Optional.of(Role.MODIFIER), mapper().toRole(List.of("TEAM-A")));
    }

    @Test
    public void testDefaultRole() {
        final LdapProperties.RoleMapping none = new LdapProperties.RoleMapping();
        Assertions.assertEquals(Optional.empty(), new LdapRoleMapper(none).getDefaultRole());
        Assertions.assertEquals(Optional.empty(), new LdapRoleMapper(none, null).getDefaultRole());
        Assertions.assertEquals(Optional.empty(), new LdapRoleMapper(none, "  ").getDefaultRole());
        Assertions.assertEquals(Optional.of(Role.READER), new LdapRoleMapper(none, " reader ").getDefaultRole());
        Assertions.assertEquals(Optional.of(Role.ADMIN), new LdapRoleMapper(none, "ADMIN").getDefaultRole());
        Assertions.assertThrows(IllegalArgumentException.class, () -> new LdapRoleMapper(none, "SUPERUSER"));
        // The default is not a role that the groups give
        Assertions.assertEquals(Optional.empty(), new LdapRoleMapper(none, "READER").toRole(List.of("other")));
        Assertions.assertFalse(new LdapRoleMapper(none, "READER").hasGroups());
    }

    @Test
    public void testNoRole() {
        Assertions.assertEquals(Optional.empty(), mapper().toRole(List.of("other")));
        Assertions.assertEquals(Optional.empty(), mapper().toRole(List.of()));
        Assertions.assertEquals(Optional.empty(), new LdapRoleMapper(new LdapProperties.RoleMapping()).toRole(List.of("mock-admins")));
    }

    private static LdapRoleMapper mapper() {
        final LdapProperties.RoleMapping mapping = new LdapProperties.RoleMapping();
        mapping.setAdmin(List.of("mock-admins"));
        mapping.setModifier(List.of("mock-editors", " team-a "));
        mapping.setReader(List.of("mock-readers"));
        return new LdapRoleMapper(mapping);
    }

}
