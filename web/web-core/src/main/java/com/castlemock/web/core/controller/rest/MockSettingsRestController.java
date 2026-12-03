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


package com.castlemock.web.core.controller.rest;

import com.castlemock.web.core.scenario.MockScenario;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.Map;
import java.util.Objects;

/**
 * What the pages have to know about how the mocks are called.
 */
@Controller
@RequestMapping("/api/rest/core")
@Tag(name = "Core - Mock settings", description = "REST Operations for Castle Mock Core")
public class MockSettingsRestController {

    private final MockScenario mockScenario;

    public MockSettingsRestController(final MockScenario mockScenario) {
        this.mockScenario = Objects.requireNonNull(mockScenario, "mockScenario");
    }

    @Operation(summary = "Get mock settings", description = "The name of the request header that names the mock response of one request.")
    @RequestMapping(method = RequestMethod.GET, value = "/mock/settings")
    public @ResponseBody ResponseEntity<Map<String, String>> getMockSettings() {
        return ResponseEntity.ok(Map.of("scenarioHeader", mockScenario.getHeader()));
    }

}
