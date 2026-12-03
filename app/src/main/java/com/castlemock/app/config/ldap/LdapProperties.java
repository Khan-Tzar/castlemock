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

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The settings for the login against LDAP or Active Directory. The login is switched on
 * by setting <code>castlemock.ldap.url</code>, an empty value leaves it off. Every setting can be given as an environment
 * variable: <code>castlemock.ldap.user.filter</code> is <code>CASTLEMOCK_LDAP_USER_FILTER</code>.
 */
@ConfigurationProperties(prefix = "castlemock.ldap")
public class LdapProperties {

    /**
     * The address of the server, for example ldaps://ldap.example.com:636. Several addresses are
     * separated by a space or a comma and tried in that order.
     */
    private String url;
    /** The base DN that all the searches start from, for example dc=example,dc=com */
    private String base = "";
    private final Bind bind = new Bind();
    private final User user = new User();
    private final Group group = new Group();
    private final RoleMapping role = new RoleMapping();
    private final Default defaults = new Default();
    private final Local local = new Local();
    private final Photo photo = new Photo();
    private final Team team = new Team();

    /** The account used to search for users and groups. Without it the searches are anonymous. */
    public static class Bind {
        private String dn;
        private String password;

        public String getDn() {
            return dn;
        }

        public void setDn(final String dn) {
            this.dn = dn;
        }

        public String getPassword() {
            return password;
        }

        public void setPassword(final String password) {
            this.password = password;
        }
    }

    public static class User {
        /** Where to search for users, relative to the base DN */
        private String base = "";
        /** How to find a user, {0} is the username. Active Directory: (sAMAccountName={0}) */
        private String filter = "(uid={0})";

        public String getBase() {
            return base;
        }

        public void setBase(final String base) {
            this.base = base;
        }

        public String getFilter() {
            return filter;
        }

        public void setFilter(final String filter) {
            this.filter = filter;
        }
    }

    public static class Group {
        /** Where to search for groups, relative to the base DN */
        private String base = "";
        /** How to find the groups of a user, {0} is the DN of the user and {1} the username */
        private String filter = "(member={0})";

        public String getBase() {
            return base;
        }

        public void setBase(final String base) {
            this.base = base;
        }

        public String getFilter() {
            return filter;
        }

        public void setFilter(final String filter) {
            this.filter = filter;
        }
    }

    /** What a new user gets when the groups say nothing. */
    public static class Default {
        /**
         * The role of a user that LDAP accepts and that is in no group that gives a role: READER,
         * MODIFIER or ADMIN. Empty: such a user cannot log in.
         */
        private String role = "";

        public String getRole() {
            return role;
        }

        public void setRole(final String role) {
            this.role = role;
        }
    }

    /**
     * The names (cn) of the groups that give each role. A user outside all of them cannot log in,
     * unless a default role is set.
     */
    public static class RoleMapping {
        private List<String> admin = new ArrayList<>();
        private List<String> modifier = new ArrayList<>();
        private List<String> reader = new ArrayList<>();

        public List<String> getAdmin() {
            return admin;
        }

        public void setAdmin(final List<String> admin) {
            this.admin = admin;
        }

        public List<String> getModifier() {
            return modifier;
        }

        public void setModifier(final List<String> modifier) {
            this.modifier = modifier;
        }

        public List<String> getReader() {
            return reader;
        }

        public void setReader(final List<String> reader) {
            this.reader = reader;
        }
    }

    /** The photo of a user. It is read at the login when the name of the attribute is set. */
    public static class Photo {
        /** The attribute with the picture, for example thumbnailPhoto or jpegPhoto. Empty: no photos */
        private String attribute = "";

        public String getAttribute() {
            return attribute;
        }

        public void setAttribute(final String attribute) {
            this.attribute = attribute;
        }
    }

    /** The team of a user. It is read at the login when the name of the attribute is set. */
    public static class Team {
        /** The attribute with the name of the team, for example department. Empty: no teams */
        private String attribute = "";

        public String getAttribute() {
            return attribute;
        }

        public void setAttribute(final String attribute) {
            this.attribute = attribute;
        }
    }

    public static class Local {
        /**
         * The local users that can still log in with their local password while LDAP is switched on.
         * They are the way in when the LDAP server cannot be reached.
         */
        private List<String> users = new ArrayList<>(List.of("admin"));

        public List<String> getUsers() {
            return users;
        }

        public void setUsers(final List<String> users) {
            this.users = users;
        }
    }

    public String getUrl() {
        return url;
    }

    public void setUrl(final String url) {
        this.url = url;
    }

    /**
     * @return The addresses of the servers in the order in which they are tried
     */
    public List<String> getUrls() {
        return toUrls(url);
    }

    /**
     * A comma separates addresses, but it is also part of a base DN that is written inside an
     * address (ldap://host/dc=example,dc=com). So a comma splits only before the next scheme.
     */
    public static List<String> toUrls(final String value) {
        if (value == null) {
            return List.of();
        }
        return Arrays.stream(value.trim().split("\\s+|,\\s*(?=ldaps?://)"))
                .map(String::trim)
                .filter(address -> !address.isEmpty())
                .toList();
    }

    public String getBase() {
        return base;
    }

    public void setBase(final String base) {
        this.base = base;
    }

    public Bind getBind() {
        return bind;
    }

    public User getUser() {
        return user;
    }

    public Group getGroup() {
        return group;
    }

    public RoleMapping getRole() {
        return role;
    }

    public Default getDefault() {
        return defaults;
    }

    public Photo getPhoto() {
        return photo;
    }

    public Team getTeam() {
        return team;
    }

    public Local getLocal() {
        return local;
    }

}
