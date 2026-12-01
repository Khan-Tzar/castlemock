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

import com.castlemock.app.config.ldap.LdapProperties;
import com.castlemock.app.config.ldap.LdapUserAuthenticationProvider;
import com.castlemock.app.config.ldap.LdapUserLookup;
import com.castlemock.app.config.ldap.LocalFallbackUserDetailsService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.annotation.Order;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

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

    @Autowired
    @Order(1)
    @Qualifier("userDetailsService")
    private UserDetailsService userDetailsService;

    @Autowired
    private ObjectProvider<LdapUserAuthenticationProvider> ldapAuthenticationProvider;

    @Autowired
    private ObjectProvider<LdapProperties> ldapProperties;

    @Autowired
    private ObjectProvider<LdapUserLookup> ldapUserLookup;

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
        final LdapUserAuthenticationProvider ldapAuthenticationProvider = this.ldapAuthenticationProvider.getIfAvailable();
        final LdapProperties ldapProperties = this.ldapProperties.getIfAvailable();
        final LdapUserLookup ldapUserLookup = this.ldapUserLookup.getIfAvailable();
        if (ldapAuthenticationProvider != null && ldapProperties != null && ldapUserLookup != null) {
            // LDAP is asked first. The local login stays for the listed users and for the local
            // users that have no account in LDAP
            authenticationManagerBuilder.authenticationProvider(ldapAuthenticationProvider);
            authenticationManagerBuilder.userDetailsService(
                            new LocalFallbackUserDetailsService(userDetailsService, ldapProperties.getLocal().getUsers(), ldapUserLookup))
                    .passwordEncoder(passwordEncoder);
        } else {
            authenticationManagerBuilder.userDetailsService(userDetailsService)
                    .passwordEncoder(passwordEncoder);
        }
        // Without this line a refused login is tried a second time by the global manager of Spring
        // Security, which has the same providers. For LDAP that is a second failed login on the
        // server, and it counts twice towards the lock of the account there
        authenticationManagerBuilder.parentAuthenticationManager(null);
        return authenticationManagerBuilder.build();
    }

}