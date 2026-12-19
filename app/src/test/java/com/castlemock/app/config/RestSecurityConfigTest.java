/*
 * Copyright 2026 Castle Mock contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.castlemock.app.config;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

/** CASTLEMOCK_LOGIN_HOURS never stops the start (CASTLEMOCK-0063) */
public class RestSecurityConfigTest {

    @Test
    public void testLoginHours() {
        Assertions.assertEquals(12, RestSecurityConfig.loginHours(null));
        // A variable that is set to nothing, as in "CASTLEMOCK_LOGIN_HOURS="
        Assertions.assertEquals(12, RestSecurityConfig.loginHours(""));
        Assertions.assertEquals(12, RestSecurityConfig.loginHours("  "));
        Assertions.assertEquals(12, RestSecurityConfig.loginHours("a day"));
        Assertions.assertEquals(12, RestSecurityConfig.loginHours("1.5"));
        Assertions.assertEquals(8, RestSecurityConfig.loginHours(" 8 "));
        Assertions.assertEquals(1, new RestSecurityConfig().jwtEncoderDecoder("0").getLoginSeconds() / 3600);
        Assertions.assertEquals(12, new RestSecurityConfig().jwtEncoderDecoder("").getLoginSeconds() / 3600);
    }

    /** Only "true" asks for a login at the actuator; an empty variable changes nothing (CASTLEMOCK-0069) */
    @Test
    public void testActuatorLogin() {
        Assertions.assertFalse(RestSecurityConfig.actuatorLogin(null));
        Assertions.assertFalse(RestSecurityConfig.actuatorLogin(""));
        Assertions.assertFalse(RestSecurityConfig.actuatorLogin("false"));
        Assertions.assertFalse(RestSecurityConfig.actuatorLogin("yes"));
        Assertions.assertTrue(RestSecurityConfig.actuatorLogin("true"));
        Assertions.assertTrue(RestSecurityConfig.actuatorLogin("TRUE"));
        Assertions.assertTrue(RestSecurityConfig.actuatorLogin("True"));
    }

    /** The health details follow the same setting, and no value of it leaves the placeholder open */
    @Test
    public void testHealthDetailsFollowTheSetting() throws Exception {
        Assertions.assertEquals("always", showDetails(null));
        Assertions.assertEquals("always", showDetails(""));
        Assertions.assertEquals("always", showDetails("false"));
        Assertions.assertEquals("always", showDetails("yes"));
        Assertions.assertEquals("when-authorized", showDetails("true"));
        Assertions.assertEquals("when-authorized", showDetails("TRUE"));
        Assertions.assertEquals("when-authorized", showDetails("True"));
    }

    private static String showDetails(final String setting) throws Exception {
        final java.util.Properties properties = new java.util.Properties();
        try (java.io.InputStream input = RestSecurityConfigTest.class.getResourceAsStream("/monitoring.properties")) {
            properties.load(input);
        }
        if (setting != null) {
            properties.setProperty("castlemock.actuator.login", setting);
        }
        properties.setProperty("base.file.directory", "/tmp");
        final org.springframework.core.env.StandardEnvironment environment = new org.springframework.core.env.StandardEnvironment();
        environment.getPropertySources().addFirst(new org.springframework.core.env.PropertiesPropertySource("test", properties));
        final String value = environment.getRequiredProperty("management.endpoint.health.show-details");
        Assertions.assertEquals(RestSecurityConfig.actuatorLogin(setting), "when-authorized".equals(value));
        return value;
    }
}
