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

package com.castlemock.app.config;

import com.castlemock.model.core.ServiceProcessor;
import com.castlemock.model.core.user.User;
import com.castlemock.service.core.user.input.ReadUserByUsernameInput;
import com.castlemock.service.core.user.output.ReadUserByUsernameOutput;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * A user who still has the password that the installation gave (admin/admin on a new
 * installation) can log in, but the login opens nothing of the REST API except the own
 * profile and the change of the password. It counts for the token, the cookie and HTTP Basic
 * alike, and it is read from the stored user at every request, so the API opens at the
 * moment the password is changed (CASTLEMOCK-0067).
 */
public class PasswordChangeFilter extends OncePerRequestFilter {

    static final String MESSAGE = "This user still has the password that the installation gave. "
            + "Choose a new one first: PUT /api/rest/core/profile/password with {\\\"password\\\": \\\"...\\\"}, "
            + "or log in on the web page. Nothing else is open until then.";

    private static final String API = "/api/rest/";
    private static final org.springframework.web.util.UrlPathHelper PATH_HELPER = new org.springframework.web.util.UrlPathHelper();

    private final ServiceProcessor serviceProcessor;

    public PasswordChangeFilter(final ServiceProcessor serviceProcessor) {
        this.serviceProcessor = Objects.requireNonNull(serviceProcessor, "serviceProcessor");
    }

    @Override
    protected void doFilterInternal(final HttpServletRequest request, final HttpServletResponse response,
                                    final FilterChain filterChain) throws ServletException, IOException {
        // The decoded path, as Spring matches it: "/%61pi/rest/..." is the REST API too
        final String path = PATH_HELPER.getPathWithinApplication(request);
        if (path.startsWith(API) && !isOpen(request.getMethod(), path) && isPasswordChangeRequired()) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.getWriter().write("{\"passwordChangeRequired\":true,\"message\":\"" + MESSAGE + "\"}");
            return;
        }
        filterChain.doFilter(request, response);
    }

    /** What such a user may still call: the own profile, the new password, the login and the logout */
    static boolean isOpen(final String method, final String path) {
        final String address = path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
        if ("/api/rest/core/profile/password".equals(address)) {
            return "PUT".equals(method);
        }
        if ("/api/rest/core/profile".equals(address) || "/api/rest/core/contact".equals(address)) {
            return "GET".equals(method);
        }
        return "/api/rest/core/login".equals(address)
                || "/api/rest/core/login/settings".equals(address)
                || "/api/rest/core/logout".equals(address)
                || "/api/rest/core/version".equals(address)
                || "/api/rest/core/context".equals(address);
    }

    private boolean isPasswordChangeRequired() {
        final Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return false;
        }
        final ReadUserByUsernameOutput output = serviceProcessor.process(ReadUserByUsernameInput.builder()
                .username(authentication.getName())
                .build());
        return output != null && output.getUser().map(User::isPasswordChangeRequired).orElse(false);
    }
}
