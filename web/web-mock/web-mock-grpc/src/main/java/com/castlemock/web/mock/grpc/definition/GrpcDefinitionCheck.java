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


package com.castlemock.web.mock.grpc.definition;

import com.castlemock.model.core.ServiceProcessor;
import com.castlemock.model.mock.grpc.domain.GrpcProtoFile;
import com.castlemock.service.mock.grpc.project.input.LoadGrpcProtoFileInput;
import com.castlemock.service.mock.grpc.project.input.ReadGrpcProjectInput;
import com.castlemock.service.mock.grpc.project.output.LoadGrpcProtoFileOutput;
import com.castlemock.service.mock.grpc.project.output.ReadGrpcProjectOutput;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/**
 * The compiled definitions of the GRPC projects. A definition is compiled from the WSDL and the
 * schema files of the project when it is first asked for, and again after the files changed.
 *
 * @since 1.86
 */
@Component
public final class GrpcDefinitionCheck {

    /** A change of the files that this class was not told about is seen after this time at the latest */
    static final long KEPT_MILLIS = 60_000L;

    private record Kept(GrpcDefinition definition, long at) {
    }

    private final ServiceProcessor serviceProcessor;
    private final Map<String, Kept> kept = new ConcurrentHashMap<>();
    private LongSupplier clock = System::currentTimeMillis;

    public GrpcDefinitionCheck(final ServiceProcessor serviceProcessor) {
        this.serviceProcessor = serviceProcessor;
    }

    void setClock(final LongSupplier clock) {
        this.clock = clock;
    }

    public GrpcDefinition of(final String projectId) {
        final long now = clock.getAsLong();
        final Kept known = kept.get(projectId);
        if (known != null && now - known.at() < KEPT_MILLIS) {
            return known.definition();
        }
        final GrpcDefinition definition = GrpcDefinition.of(sources(projectId));
        kept.put(projectId, new Kept(definition, now));
        return definition;
    }

    /** The files of the project changed: the next check compiles them again */
    public void forget(final String projectId) {
        kept.remove(projectId);
    }

    /** The WSDL and the schema files that the project keeps */
    public List<GrpcDefinition.Source> sources(final String projectId) {
        final List<GrpcDefinition.Source> sources = new ArrayList<>();
        final ReadGrpcProjectOutput project = serviceProcessor.process(ReadGrpcProjectInput.builder()
                .projectId(projectId)
                .build());
        if (project == null || project.getProject().isEmpty()) {
            return sources;
        }
        for (GrpcProtoFile resource : project.getProject().get().getResources()) {
            final LoadGrpcProtoFileOutput loaded;
            try {
                loaded = serviceProcessor.process(LoadGrpcProtoFileInput.builder()
                        .projectId(projectId)
                        .resourceId(resource.getId())
                        .build());
            } catch (RuntimeException exception) {
                // An entry without its file, left by an older version: the other files are the definition
                continue;
            }
            if (loaded != null) {
                loaded.getResource().ifPresent(content ->
                        sources.add(new GrpcDefinition.Source(resource.getName(), resource.getType(), content)));
            }
        }
        return sources;
    }

}
