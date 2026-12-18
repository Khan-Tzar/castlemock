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

package com.castlemock.web.core.config;

import com.auth0.jwt.JWT;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.Map;

/** How long a login stays valid (CASTLEMOCK-0063) */
public class JWTEncoderDecoderTest {

    @Test
    public void testALoginStaysValidForTwelveHoursByDefault() {
        final JWTEncoderDecoder decoder = new JWTEncoderDecoder();
        Assertions.assertEquals(12 * 60 * 60, decoder.getLoginSeconds());
        assertExpiresIn(decoder, 12 * 60 * 60);
    }

    @Test
    public void testTheLifeOfALoginIsASetting() {
        final JWTEncoderDecoder decoder = new JWTEncoderDecoder(2);
        Assertions.assertEquals(2 * 60 * 60, decoder.getLoginSeconds());
        assertExpiresIn(decoder, 2 * 60 * 60);
        Assertions.assertEquals("42", decoder.verify(decoder.createToken(Map.of("userId", "42"))).get("userId").asString());
    }

    @Test
    public void testAValueOutsideOfTheRangeIsReplaced() {
        Assertions.assertEquals(60 * 60, new JWTEncoderDecoder(0).getLoginSeconds());
        Assertions.assertEquals(60 * 60, new JWTEncoderDecoder(-5).getLoginSeconds());
        Assertions.assertEquals(30 * 24 * 60 * 60, new JWTEncoderDecoder(100_000).getLoginSeconds());
    }

    @Test
    public void testATokenOfAnotherStartIsRefused() {
        final String token = new JWTEncoderDecoder().createToken(Map.of("userId", "42"));
        Assertions.assertThrows(IllegalArgumentException.class, () -> new JWTEncoderDecoder().verify(token));
    }

    private static void assertExpiresIn(final JWTEncoderDecoder decoder, final long seconds) {
        final long expires = JWT.decode(decoder.createToken(Map.of("userId", "42"))).getExpiresAt().getTime();
        final long left = (expires - System.currentTimeMillis()) / 1000;
        Assertions.assertTrue(left > seconds - 60 && left <= seconds, "expires in " + left + " s");
    }
}
