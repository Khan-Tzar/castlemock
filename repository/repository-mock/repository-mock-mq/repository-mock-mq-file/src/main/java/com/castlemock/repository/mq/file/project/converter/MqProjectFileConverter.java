/*
 * Copyright 2024 Karl Dahlgren
 *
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

package com.castlemock.repository.mq.file.project.converter;

import com.castlemock.model.mock.mq.domain.MqBrokerType;
import com.castlemock.model.mock.mq.domain.MqProject;
import com.castlemock.repository.core.file.project.converter.ProjectFileConverter;
import com.castlemock.repository.mq.file.project.model.MqProjectFile;

public final class MqProjectFileConverter {

    private MqProjectFileConverter() {

    }

    public static MqProject toMqProject(final MqProjectFile file) {
        return ProjectFileConverter.toProject(file, MqProject.builder())
                .brokerType(brokerType(file.getBrokerType()))
                .brokerUrl(file.getBrokerUrl())
                .brokerUser(file.getBrokerUser())
                .build();
    }


    /** A kind this version does not know is read as "not connected", so that the project still opens */
    private static MqBrokerType brokerType(final String name) {
        if (name == null) {
            return null;
        }
        try {
            return MqBrokerType.valueOf(name);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
