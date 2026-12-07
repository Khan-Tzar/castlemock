/*
 * Copyright 2018 Karl Dahlgren
 *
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

package com.castlemock.app.config;

import com.castlemock.app.config.ldap.LdapEnabledCondition;
import com.castlemock.app.config.ldap.LdapProperties;
import com.castlemock.app.config.ldap.LdapLogin;
import com.castlemock.app.config.ldap.LdapUserAuthenticationProvider;
import com.castlemock.app.config.ldap.LocalFallbackUserDetailsService;
import com.castlemock.model.core.ServiceProcessor;
import com.castlemock.model.core.user.User;
import com.castlemock.service.core.user.input.ReadUserByUsernameInput;
import com.castlemock.service.core.user.output.ReadUserByUsernameOutput;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

/**
 * The class {@link SecurityConfig} provides the configuration for the entire Castle Mock security
 *
 * @author Karl Dahlgren
 * @since 1.0
 */
@Configuration
@Order(1)
@EnableWebSecurity
@EnableMethodSecurity(securedEnabled = true)
public class SecurityConfig {

    private static final Logger LOGGER = LoggerFactory.getLogger(SecurityConfig.class);

    @Autowired
    private Environment environment;

    @Autowired
    @Lazy
    private ServiceProcessor serviceProcessor;

    @Autowired
    @Order(1)
    @Qualifier("userDetailsService")
    private UserDetailsService userDetailsService;

    @Autowired
    private ObjectProvider<LdapLogin> ldapLogin;

    /**
     * Create the password encoder
     *
     * @return A new BCrypt password encoder
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }


    @Order(2)
    @Bean
    public AuthenticationManager authenticationManager(final HttpSecurity http,
                                                       @Lazy final PasswordEncoder passwordEncoder) throws Exception {
        final AuthenticationManagerBuilder authenticationManagerBuilder =
                http.getSharedObject(AuthenticationManagerBuilder.class);
        final LdapLogin ldapLogin = this.ldapLogin.getIfAvailable();
        final LdapUserAuthenticationProvider ldapAuthenticationProvider = ldapLogin == null ? null : ldapLogin.provider();
        if (ldapAuthenticationProvider != null) {
            final List<String> servers = LdapProperties.toUrls(environment.getProperty(LdapEnabledCondition.URL_PROPERTY, ""));
            LOGGER.info("The LDAP login is on, {} {}, the base DN is \"{}\"",
                    servers.size() == 1 ? "the server is" : "the servers are tried in this order:",
                    String.join(", ", servers),
                    environment.getProperty("castlemock.ldap.base", "").trim());
            // The local password is tried first: a local user with the right local password is let
            // in without LDAP being asked, so a local password is never sent to the LDAP server as a
            // failed login. Anything else goes on to LDAP, and so does a user that is connected to a
            // domain account
            final DaoAuthenticationProvider localAuthenticationProvider =
                    new DaoAuthenticationProvider(new LocalFallbackUserDetailsService(userDetailsService, this::isConnected));
            localAuthenticationProvider.setPasswordEncoder(passwordEncoder);
            authenticationManagerBuilder.authenticationProvider(localAuthenticationProvider);
            authenticationManagerBuilder.authenticationProvider(ldapAuthenticationProvider);
        } else {
            LOGGER.info("The LDAP login is off, the users sign in with their local password{}",
                    LdapEnabledCondition.isSetButEmpty(environment)
                            ? " (CASTLEMOCK_LDAP_URL is set, but it is empty)" : "");
            authenticationManagerBuilder.userDetailsService(userDetailsService)
                    .passwordEncoder(passwordEncoder);
        }
        // Without this line a refused login is tried a second time by the global manager of Spring
        // Security. Castle Mock does not use that manager; the LDAP login is kept out of it (see
        // LdapLogin), so a refused login is never a second failed login on the LDAP server
        authenticationManagerBuilder.parentAuthenticationManager(null);
        return authenticationManagerBuilder.build();
    }

    private boolean isConnected(final String username) {
        final ReadUserByUsernameOutput output = serviceProcessor.process(ReadUserByUsernameInput.builder()
                .username(username)
                .build());
        return output.getUser().flatMap(User::getLdapLinked).isPresent();
    }

}
