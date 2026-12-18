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
}
