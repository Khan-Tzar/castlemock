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



package com.castlemock.web.core.access;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Asks {@link ProjectAccess} before every call of the REST API that changes a project or
 * something in it, and turns a refusal into the answer 403 with a message that names the
 * owner team. The calls of the mocks themselves are not touched.
 */
@Configuration
@RestControllerAdvice
public class ProjectAccessWeb implements WebMvcConfigurer, HandlerInterceptor {

    private static final Logger LOGGER = LoggerFactory.getLogger(ProjectAccessWeb.class);

    private static final Pattern ADDRESS = Pattern.compile("/api/rest/(rest|soap|grpc|mq)/project/([^/]+)(/.*)?$");
    private static final Set<String> READING = Set.of("GET", "HEAD", "OPTIONS", "TRACE");
    /** Forgetting the received requests changes nothing of the project; a test does it before it starts */
    private static final String EVENTS = "/event";

    private final ProjectAccess projectAccess;
    private final ObjectMapper objectMapper = JsonMapper.builderWithJackson2Defaults().build();

    public ProjectAccessWeb(final ProjectAccess projectAccess) {
        this.projectAccess = Objects.requireNonNull(projectAccess, "projectAccess");
    }

    @Override
    public void addInterceptors(final InterceptorRegistry registry) {
        registry.addInterceptor(this).addPathPatterns("/api/rest/rest/project/**", "/api/rest/soap/project/**",
                "/api/rest/grpc/project/**", "/api/rest/mq/project/**");
    }

    @Override
    public boolean preHandle(final HttpServletRequest request, final HttpServletResponse response,
                             final Object handler) throws IOException {
        if (READING.contains(request.getMethod())) {
            return true;
        }
        final Matcher matcher = ADDRESS.matcher(request.getRequestURI());
        if (!matcher.find() || EVENTS.equals(matcher.group(3))) {
            return true;
        }
        try {
            projectAccess.requireNotManaged(matcher.group(1), matcher.group(2));
            projectAccess.requireChange(matcher.group(1), matcher.group(2));
            return true;
        } catch (ProjectAccess.Refused refused) {
            LOGGER.info("Refused {} {}: {}", request.getMethod(),
                    request.getRequestURI().replaceAll("[\\p{Cntrl}]", "?"), refused.getMessage());
            response.setStatus(HttpStatus.FORBIDDEN.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.getWriter().write(objectMapper.writeValueAsString(body(refused)));
            return false;
        }
    }

    @ExceptionHandler(ProjectAccess.Refused.class)
    public ResponseEntity<Map<String, String>> refused(final ProjectAccess.Refused exception) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(body(exception));
    }

    private static Map<String, String> body(final ProjectAccess.Refused exception) {
        final Map<String, String> body = new LinkedHashMap<>();
        body.put("code", exception.getCode());
        body.put("message", exception.getMessage());
        if (exception.getOwnerTeam() != null) {
            body.put("ownerTeam", exception.getOwnerTeam());
        }
        return body;
    }

}
