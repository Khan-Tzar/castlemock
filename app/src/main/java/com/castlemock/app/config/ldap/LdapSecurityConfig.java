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

import com.castlemock.model.core.ServiceProcessor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.ldap.core.support.BaseLdapPathContextSource;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.ldap.DefaultSpringSecurityContextSource;
import org.springframework.security.ldap.authentication.BindAuthenticator;
import org.springframework.security.ldap.search.FilterBasedLdapUserSearch;
import org.springframework.security.ldap.userdetails.DefaultLdapAuthoritiesPopulator;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The login against LDAP or Active Directory. It only exists when
 * <code>castlemock.ldap.url</code> (<code>CASTLEMOCK_LDAP_URL</code>) has a value,
 * see {@link LdapEnabledCondition}.
 */
@Configuration
@Conditional(LdapEnabledCondition.class)
@EnableConfigurationProperties(LdapProperties.class)
public class LdapSecurityConfig {

    private static final Logger LOGGER = LoggerFactory.getLogger(LdapSecurityConfig.class);

    private static final String CONNECT_TIMEOUT = "5000";
    private static final String READ_TIMEOUT = "10000";
    private static final String GROUP_NAME_ATTRIBUTE = "cn";

    // Not "ldapContextSource": that is the name of the bean of the Spring Boot LDAP auto-configuration
    @Bean
    public BaseLdapPathContextSource castleMockLdapContextSource(final LdapProperties properties) {
        // Several servers: they are tried in the given order, see FailoverLdapContextSource.
        // Without a base DN each address carries its own, as it did before the list was read
        final List<String> servers = properties.getUrls();
        final DefaultSpringSecurityContextSource contextSource = hasText(properties.getBase())
                ? new FailoverLdapContextSource(servers, properties.getBase().trim())
                : new FailoverLdapContextSource(String.join(" ", servers));
        // No pool of connections: a pooled connection to a server that stopped answering is used
        // again by every login, and each of them waits for the read timeout. A new connection
        // per login is where a server that does not answer is noticed and the next one is taken
        contextSource.setPooled(false);
        if (hasText(properties.getBind().getDn())) {
            contextSource.setUserDn(properties.getBind().getDn());
            contextSource.setPassword(properties.getBind().getPassword());
        }
        // A server that does not answer must not block the login of the local users
        final Map<String, Object> environment = new HashMap<>();
        environment.put("com.sun.jndi.ldap.connect.timeout", CONNECT_TIMEOUT);
        environment.put("com.sun.jndi.ldap.read.timeout", READ_TIMEOUT);
        // Without this the bytes of a photo arrive as text, unless the attribute is one of the few
        // that Java knows as binary
        if (hasText(properties.getPhoto().getAttribute())) {
            environment.put("java.naming.ldap.attributes.binary", properties.getPhoto().getAttribute().trim());
        }
        contextSource.setBaseEnvironmentProperties(environment);
        // Active Directory answers a search from the root of the domain with referrals
        contextSource.setReferral("ignore");
        return contextSource;
    }

    @Bean
    public LdapUserLookup ldapUserLookup(@Qualifier("castleMockLdapContextSource") final BaseLdapPathContextSource ldapContextSource,
                                         final LdapProperties properties) {
        return new LdapUserLookup(userSearch(ldapContextSource, properties));
    }

    @Bean
    public LdapDirectoryDetails ldapDirectoryDetails(final LdapProperties properties,
                                                     @Value("${base.file.directory}") final String baseFileDirectory) {
        // Not inside the directory of the users: every file there is read as a user
        return new LdapDirectoryDetails(properties.getPhoto().getAttribute(), properties.getTeam().getAttribute(),
                new UserPhotoStore(Path.of(baseFileDirectory, "user-photo")));
    }

    @Bean
    public LdapUserAuthenticationProvider ldapUserAuthenticationProvider(@Qualifier("castleMockLdapContextSource") final BaseLdapPathContextSource ldapContextSource,
                                                                         final LdapProperties properties,
                                                                         @Lazy final ServiceProcessor serviceProcessor,
                                                                         final LdapUserLookup ldapUserLookup,
                                                                         final LdapDirectoryDetails ldapDirectoryDetails) {
        final BindAuthenticator authenticator = authenticator(ldapContextSource, properties);

        final DefaultLdapAuthoritiesPopulator authoritiesPopulator =
                new DefaultLdapAuthoritiesPopulator(ldapContextSource, properties.getGroup().getBase());
        authoritiesPopulator.setGroupSearchFilter(properties.getGroup().getFilter());
        authoritiesPopulator.setGroupRoleAttribute(GROUP_NAME_ATTRIBUTE);
        authoritiesPopulator.setSearchSubtree(true);
        authoritiesPopulator.setIgnorePartialResultException(true);
        // The names of the groups are compared with the configured ones as they are
        authoritiesPopulator.setRolePrefix("");
        authoritiesPopulator.setConvertToUpperCase(false);

        final LdapRoleMapper roleMapper = new LdapRoleMapper(properties.getRole(), properties.getDefault().getRole());
        if (roleMapper.getDefaultRole().isPresent()) {
            LOGGER.info("The default role of a new LDAP user is {}: a user that LDAP accepts and that is in no group that gives a role "
                    + "gets it at the first login", roleMapper.getDefaultRole().get());
        } else {
            LOGGER.info("No default role is set for a new LDAP user: a user in no group that gives a role is refused");
        }
        return new LdapUserAuthenticationProvider(authenticator, authoritiesPopulator,
                roleMapper, serviceProcessor, ldapUserLookup, ldapDirectoryDetails, properties.getLocal().getUsers());
    }

    @Bean
    public LdapAccountLinkService ldapAccountLinkService(@Qualifier("castleMockLdapContextSource") final BaseLdapPathContextSource ldapContextSource,
                                                         final LdapProperties properties,
                                                         @Lazy final ServiceProcessor serviceProcessor,
                                                         final LdapUserLookup ldapUserLookup,
                                                         final LdapDirectoryDetails ldapDirectoryDetails) {
        return new LdapAccountLinkService(authenticator(ldapContextSource, properties), serviceProcessor,
                new BCryptPasswordEncoder(), ldapUserLookup, ldapDirectoryDetails, properties.getLocal().getUsers());
    }

    private static BindAuthenticator authenticator(final BaseLdapPathContextSource ldapContextSource,
                                                   final LdapProperties properties) {
        final BindAuthenticator authenticator = new DomainAccountBindAuthenticator(ldapContextSource);
        authenticator.setUserSearch(userSearch(ldapContextSource, properties));
        return authenticator;
    }

    private static FilterBasedLdapUserSearch userSearch(final BaseLdapPathContextSource ldapContextSource,
                                                        final LdapProperties properties) {
        return new FilterBasedLdapUserSearch(
                properties.getUser().getBase(), properties.getUser().getFilter(), ldapContextSource);
    }

    private static boolean hasText(final String value) {
        return value != null && !value.isBlank();
    }

}
