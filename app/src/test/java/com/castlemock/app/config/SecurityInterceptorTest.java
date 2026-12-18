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

import com.castlemock.model.core.ServiceProcessor;
import com.castlemock.model.core.user.Role;
import com.castlemock.model.core.user.Status;
import com.castlemock.model.core.user.User;
import com.castlemock.service.core.user.input.ReadUserInput;
import com.castlemock.service.core.user.output.ReadUserOutput;
import com.castlemock.web.core.config.JWTEncoderDecoder;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Date;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;

/**
 * A login that is still open has the role and the status that are stored now, not the ones
 * of the moment of the login (CASTLEMOCK-0062, CASTLEMOCK-0063).
 */
public class SecurityInterceptorTest {

    private final JWTEncoderDecoder jwtEncoderDecoder = new JWTEncoderDecoder();
    private final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
    private final SecurityInterceptor interceptor = new SecurityInterceptor();
    private User stored;

    @BeforeEach
    public void setup() throws Exception {
        set("serviceProcessor", serviceProcessor);
        set("jwtEncoderDecoder", jwtEncoderDecoder);
        Mockito.when(serviceProcessor.process(any(ReadUserInput.class)))
                .thenAnswer(invocation -> ReadUserOutput.builder().user(stored).build());
        stored = user(Role.ADMIN, Status.ACTIVE);
    }

    @AfterEach
    public void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    public void testARoleThatIsLoweredCountsAtTheNextRequest() throws Exception {
        final String token = jwtEncoderDecoder.createToken(Map.of("userId", "42"));

        Assertions.assertTrue(interceptor.preHandle(request(token), Mockito.mock(HttpServletResponse.class), new Object()));
        Assertions.assertEquals("[ADMIN]", SecurityContextHolder.getContext().getAuthentication().getAuthorities().toString());

        stored = user(Role.READER, Status.ACTIVE);
        Assertions.assertTrue(interceptor.preHandle(request(token), Mockito.mock(HttpServletResponse.class), new Object()));
        Assertions.assertEquals("[READER]", SecurityContextHolder.getContext().getAuthentication().getAuthorities().toString());
    }

    @Test
    public void testAUserThatIsDisabledOrDeletedIsOutAtTheNextRequest() throws Exception {
        final String token = jwtEncoderDecoder.createToken(Map.of("userId", "42"));
        for (final User next : new User[]{user(Role.ADMIN, Status.INACTIVE), user(Role.ADMIN, Status.LOCKED), null}) {
            stored = next;
            final HttpServletRequest request = request(token);
            Assertions.assertFalse(interceptor.preHandle(request, Mockito.mock(HttpServletResponse.class), new Object()));
            Mockito.verify(request).logout();
        }
    }

    private void set(final String name, final Object value) throws Exception {
        final java.lang.reflect.Field field = SecurityInterceptor.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(interceptor, value);
    }

    private static HttpServletRequest request(final String token) {
        final HttpServletRequest request = Mockito.mock(HttpServletRequest.class);
        Mockito.when(request.getCookies()).thenReturn(new Cookie[]{new Cookie("token", token)});
        return request;
    }

    private static User user(final Role role, final Status status) {
        return User.builder()
                .id("42")
                .username("alice")
                .password("encoded")
                .role(role)
                .status(status)
                .created(new Date())
                .updated(new Date())
                .build();
    }
}
