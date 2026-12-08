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


package com.castlemock.app.config.monitoring;

import com.castlemock.model.core.service.project.ProjectServiceFacade;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

import java.util.Objects;

/**
 * The mocks answer from the projects that were loaded at the start. This check reads them the
 * way a call of a mock does, through the services, and the health answer itself comes through
 * the same web server as the mocks.
 */
@Component("mocks")
public class MocksHealthIndicator implements HealthIndicator {

    private final ProjectServiceFacade projectServiceFacade;

    public MocksHealthIndicator(final ProjectServiceFacade projectServiceFacade) {
        this.projectServiceFacade = Objects.requireNonNull(projectServiceFacade, "projectServiceFacade");
    }

    @Override
    public Health health() {
        try {
            return Health.up()
                    .withDetail("projects", projectServiceFacade.findAll().size())
                    .build();
        } catch (Exception exception) {
            return Health.down()
                    .withDetail("reason", exception.toString())
                    .build();
        }
    }

}
