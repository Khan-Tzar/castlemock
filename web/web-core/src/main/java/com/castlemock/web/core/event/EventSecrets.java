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


package com.castlemock.web.core.event;

import com.castlemock.model.core.http.HttpHeader;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * The headers whose values are not kept in the events: they hold passwords, tokens and session
 * ids, and an event is read by every user and returned by the REST API. The header stays in the
 * event with its name, the value is replaced.
 */
@Component
public class EventSecrets {

    public static final String DEFAULT_HEADERS = "Authorization,Proxy-Authorization,Cookie,Set-Cookie";
    public static final String HIDDEN = "(hidden)";

    private final Set<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

    public EventSecrets() {
        this(DEFAULT_HEADERS);
    }

    @Autowired
    public EventSecrets(@Value("${castlemock.event.hidden.headers:" + DEFAULT_HEADERS + "}") final String headers) {
        Arrays.stream((headers == null ? "" : headers).split(","))
                .map(String::trim)
                .filter(name -> !name.isEmpty())
                .forEach(names::add);
    }

    public Set<HttpHeader> hide(final Set<HttpHeader> headers) {
        return headers == null || noneHidden(headers) ? headers : headers.stream().map(this::hide).collect(Collectors.toSet());
    }

    public List<HttpHeader> hide(final List<HttpHeader> headers) {
        return headers == null || noneHidden(headers) ? headers : headers.stream().map(this::hide).toList();
    }

    private boolean noneHidden(final Collection<HttpHeader> headers) {
        return headers.stream().noneMatch(header -> header.getName() != null && names.contains(header.getName()));
    }

    private HttpHeader hide(final HttpHeader header) {
        return header.getName() != null && names.contains(header.getName())
                ? HttpHeader.builder().name(header.getName()).value(HIDDEN).build()
                : header;
    }

}
