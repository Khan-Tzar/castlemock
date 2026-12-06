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


package com.castlemock.web.mock.rest.definition;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The definitions of the REST projects, read from the files that are kept with them. A definition
 * is read when it is first asked for, and again after the files of the project changed.
 *
 * @since 1.86
 */
@Component
public final class RestDefinitionCheck {

    private record Kept(RestDefinition definition, long version) {
    }

    private final RestDefinitionStore store;
    private final Map<String, Kept> kept = new ConcurrentHashMap<>();

    public RestDefinitionCheck(final RestDefinitionStore store) {
        this.store = store;
    }

    public RestDefinition of(final String projectId) {
        final long version = store.version(projectId);
        final Kept known = kept.get(projectId);
        if (known != null && known.version() == version) {
            return known.definition();
        }
        final List<RestDefinition.Source> sources = new ArrayList<>();
        for (RestDefinitionStore.Entry entry : store.list(projectId)) {
            store.content(projectId, entry.id()).ifPresent(content ->
                    sources.add(new RestDefinition.Source(entry.name(), entry.type(), content)));
        }
        final RestDefinition definition = RestDefinition.of(sources);
        kept.put(projectId, new Kept(definition, version));
        return definition;
    }

}
