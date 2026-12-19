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

import com.castlemock.web.core.config.JWTEncoderDecoder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * The class {@link RestSecurityConfig} provides the configuration for the REST interfaces.
 *
 * @author Karl Dahlgren
 * @since 1.25
 */
@Configuration
@Order(2)
@EnableWebSecurity
public class RestSecurityConfig {

    private static final Logger LOGGER = LoggerFactory.getLogger(RestSecurityConfig.class);

    @Autowired
    @Qualifier("userDetailsService")
    private UserDetailsService userDetailsService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private SecurityInterceptor securityInterceptor;

    @Autowired
    private com.castlemock.model.core.ServiceProcessor serviceProcessor;


    @Bean
    public SecurityFilterChain restSecurityFilterChain(final HttpSecurity http,
                                                       final AuthenticationManager authenticationManager,
                                                       @Value("${castlemock.actuator.login:}") final String actuatorLogin) throws Exception {
        if (actuatorLogin(actuatorLogin)) {
            LOGGER.info("The metrics ask for a login, and the health answer shows its details only to a user who is logged in (CASTLEMOCK_ACTUATOR_LOGIN)");
            // The health address stays open: the health check of the container and the monitoring
            // ask it without a login. Everything else of the actuator asks for one.
            http.authorizeHttpRequests((authz) -> authz
                    .requestMatchers("/actuator/health", "/actuator/health/**")
                    .permitAll()
                    .requestMatchers("/actuator", "/actuator/**")
                    .authenticated());
        }
        http
                // HTTP Basic has to accept the same users as the login page. Without this line it
                // falls back to the global manager, which knows only the LDAP login when LDAP is on
                .authenticationManager(authenticationManager)
                .authorizeHttpRequests((authz) -> authz.requestMatchers("/api/rest/core/login", "/api/rest/core/login/link", "/api/rest/core/login/settings", "/api/rest/core/version",
                                "/api/rest/core/context", "/doc/api/rest", "/mock/**")
                        .permitAll()
                        // The contact is read by the login page; it is changed only by an administrator
                        .requestMatchers(HttpMethod.GET, "/api/rest/core/contact")
                        .permitAll()
                ).authorizeHttpRequests((authz) -> authz.requestMatchers("/api/rest/**")
                        .authenticated()
                        .anyRequest()
                        .permitAll()
                )
                .httpBasic((authz) -> authz.authenticationEntryPoint(new NoPopupBasicAuthenticationEntryPoint()))
                .csrf(AbstractHttpConfigurer::disable)
                .headers((config) -> config.cacheControl(HeadersConfigurer.CacheControlConfig::disable))
                .addFilterBefore(securityInterceptor, UsernamePasswordAuthenticationFilter.class)
                // After the token, the cookie and HTTP Basic have said who is calling
                .addFilterAfter(new PasswordChangeFilter(serviceProcessor), org.springframework.security.web.authentication.www.BasicAuthenticationFilter.class);
        return http.build();

    }

    @Bean
    public JWTEncoderDecoder jwtEncoderDecoder(@Value("${castlemock.login.hours:}") final String loginHours) {
        final JWTEncoderDecoder jwtEncoderDecoder = new JWTEncoderDecoder(loginHours(loginHours));
        LOGGER.info("A login stays valid for {} hours (CASTLEMOCK_LOGIN_HOURS)", jwtEncoderDecoder.getLoginSeconds() / 3600);
        return jwtEncoderDecoder;
    }

    /**
     * Only "true" switches the login for the actuator on. The same three spellings are in
     * monitoring.properties, where the setting hides the details of the health answer:
     * the two places must agree.
     */
    static boolean actuatorLogin(final String value) {
        return "true".equals(value) || "TRUE".equals(value) || "True".equals(value);
    }

    /**
     * An empty value is the default. A value that is no number does not stop the start:
     * the default is used and the log says so.
     */
    static int loginHours(final String value) {
        if (value == null || value.isBlank()) {
            return JWTEncoderDecoder.DEFAULT_LOGIN_HOURS;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException exception) {
            LOGGER.warn("CASTLEMOCK_LOGIN_HOURS is not a whole number of hours, {} hours are used",
                    JWTEncoderDecoder.DEFAULT_LOGIN_HOURS);
            return JWTEncoderDecoder.DEFAULT_LOGIN_HOURS;
        }
    }

}