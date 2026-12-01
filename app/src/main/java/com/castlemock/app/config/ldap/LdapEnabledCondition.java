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

import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.env.Environment;
import org.springframework.core.type.AnnotatedTypeMetadata;

/**
 * Says whether the LDAP login is on: <code>castlemock.ldap.url</code>
 * (<code>CASTLEMOCK_LDAP_URL</code>) has a value. An empty or blank value is the same as no
 * value: that is what <code>${CASTLEMOCK_LDAP_URL:-}</code> in a compose file gives when the
 * variable is not set, and it must not leave a login that asks no server.
 */
public class LdapEnabledCondition implements Condition {

    public static final String URL_PROPERTY = "castlemock.ldap.url";

    @Override
    public boolean matches(final ConditionContext context, final AnnotatedTypeMetadata metadata) {
        return isEnabled(context.getEnvironment());
    }

    public static boolean isEnabled(final Environment environment) {
        final String url = environment.getProperty(URL_PROPERTY);
        return url != null && !url.isBlank();
    }

    /** The setting is there, but without a value */
    public static boolean isSetButEmpty(final Environment environment) {
        return environment.containsProperty(URL_PROPERTY) && !isEnabled(environment);
    }

}
