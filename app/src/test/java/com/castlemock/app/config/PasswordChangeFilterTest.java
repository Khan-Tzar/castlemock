package com.castlemock.app.config;

import com.castlemock.model.core.ServiceProcessor;
import com.castlemock.model.core.user.Role;
import com.castlemock.model.core.user.Status;
import com.castlemock.model.core.user.User;
import com.castlemock.service.core.user.input.ReadUserByUsernameInput;
import com.castlemock.service.core.user.output.ReadUserByUsernameOutput;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.Date;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;

/**
 * A login with the password of the installation opens only the profile and the change of
 * the password (CASTLEMOCK-0067).
 */
public class PasswordChangeFilterTest {

    private final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
    private final PasswordChangeFilter filter = new PasswordChangeFilter(serviceProcessor);
    private User stored;

    @BeforeEach
    public void setup() {
        Mockito.when(serviceProcessor.process(any(ReadUserByUsernameInput.class)))
                .thenAnswer(invocation -> ReadUserByUsernameOutput.builder().user(stored).build());
        stored = user(true);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "admin", "x", List.of(new SimpleGrantedAuthority("ADMIN"))));
    }

    @AfterEach
    public void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    public void testTheApiIsClosedUntilThePasswordIsChanged() throws Exception {
        Assertions.assertEquals(403, call("GET", "/castlemock/api/rest/core/project"));
        Assertions.assertEquals(403, call("POST", "/castlemock/api/rest/core/user"));
        Assertions.assertEquals(403, call("PUT", "/castlemock/api/rest/core/profile"));
        Assertions.assertEquals(403, call("POST", "/castlemock/api/rest/core/backup/download"));
        // Written in another way, the address is the same one for Spring
        Assertions.assertEquals(403, call("GET", "/castlemock/%61pi/rest/core/project"));
        Assertions.assertEquals(403, call("GET", "/castlemock/api/rest/core/profile/password"));
    }

    @Test
    public void testTheProfileAndTheNewPasswordStayOpen() throws Exception {
        Assertions.assertEquals(0, call("GET", "/castlemock/api/rest/core/profile"));
        Assertions.assertEquals(0, call("PUT", "/castlemock/api/rest/core/profile/password"));
        Assertions.assertEquals(0, call("PUT", "/castlemock/api/rest/core/profile/password/"));
        Assertions.assertEquals(0, call("GET", "/castlemock/api/rest/core/logout"));
        Assertions.assertEquals(0, call("POST", "/castlemock/api/rest/core/login"));
        Assertions.assertEquals(0, call("GET", "/castlemock/api/rest/core/version"));
    }

    @Test
    public void testTheMocksAndThePagesAreNotTouched() throws Exception {
        Assertions.assertEquals(0, call("POST", "/castlemock/mock/rest/project/a/application/b/c"));
        Assertions.assertEquals(0, call("GET", "/castlemock/web"));
        Assertions.assertEquals(0, call("GET", "/castlemock/actuator/health"));
    }

    @Test
    public void testAfterTheChangeEverythingIsOpen() throws Exception {
        stored = user(false);
        Assertions.assertEquals(0, call("GET", "/castlemock/api/rest/core/project"));
        Assertions.assertEquals(0, call("POST", "/castlemock/api/rest/core/user"));
    }

    @Test
    public void testACallWithoutALoginIsLeftToTheOtherRules() throws Exception {
        SecurityContextHolder.clearContext();
        Assertions.assertEquals(0, call("GET", "/castlemock/api/rest/core/project"));
        Mockito.verify(serviceProcessor, Mockito.never()).process(any());
    }

    /** 0 when the request went on, the status that the filter answered otherwise */
    private int call(final String method, final String uri) throws Exception {
        final HttpServletRequest request = Mockito.mock(HttpServletRequest.class);
        Mockito.when(request.getMethod()).thenReturn(method);
        Mockito.when(request.getContextPath()).thenReturn("/castlemock");
        Mockito.when(request.getRequestURI()).thenReturn(uri);
        final HttpServletResponse response = Mockito.mock(HttpServletResponse.class);
        final StringWriter body = new StringWriter();
        Mockito.when(response.getWriter()).thenReturn(new PrintWriter(body));
        final FilterChain chain = Mockito.mock(FilterChain.class);
        filter.doFilter(request, response, chain);
        if (body.toString().isEmpty()) {
            Mockito.verify(chain).doFilter(request, response);
            return 0;
        }
        Mockito.verify(chain, Mockito.never()).doFilter(request, response);
        Mockito.verify(response).setStatus(403);
        Assertions.assertTrue(body.toString().startsWith("{\"passwordChangeRequired\":true,\"message\":\""), body.toString());
        // The answer is JSON that a client can read
        new tools.jackson.databind.ObjectMapper().readTree(body.toString());
        return 403;
    }

    private static User user(final boolean passwordChangeRequired) {
        return User.builder()
                .id("42")
                .username("admin")
                .password("encoded")
                .status(Status.ACTIVE)
                .role(Role.ADMIN)
                .created(new Date())
                .updated(new Date())
                .passwordChangeRequired(passwordChangeRequired)
                .build();
    }
}
