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

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;

import java.util.Map;

public class LdapEnabledConditionTest {

    @Test
    public void testOnWithAnAddress() {
        final StandardEnvironment environment = environment("ldaps://ldap.example.com:636");
        Assertions.assertTrue(LdapEnabledCondition.isEnabled(environment));
        Assertions.assertFalse(LdapEnabledCondition.isSetButEmpty(environment));
    }

    @Test
    public void testOffWithoutTheSetting() {
        final StandardEnvironment environment = new StandardEnvironment();
        Assertions.assertFalse(LdapEnabledCondition.isEnabled(environment));
        Assertions.assertFalse(LdapEnabledCondition.isSetButEmpty(environment));
    }

    @Test
    public void testOffWithAnEmptyValue() {
        final StandardEnvironment environment = environment("");
        Assertions.assertFalse(LdapEnabledCondition.isEnabled(environment));
        Assertions.assertTrue(LdapEnabledCondition.isSetButEmpty(environment));
    }

    @Test
    public void testOffWithABlankValue() {
        final StandardEnvironment environment = environment("  ");
        Assertions.assertFalse(LdapEnabledCondition.isEnabled(environment));
        Assertions.assertTrue(LdapEnabledCondition.isSetButEmpty(environment));
    }

    private static StandardEnvironment environment(final String url) {
        final StandardEnvironment environment = new StandardEnvironment();
        environment.getPropertySources().addFirst(
                new MapPropertySource("test", Map.of(LdapEnabledCondition.URL_PROPERTY, url)));
        return environment;
    }

}
