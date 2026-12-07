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


package com.castlemock.web.core.scenario;

import com.castlemock.model.core.http.HttpParameter;
import com.castlemock.model.core.rule.ResponseRule;
import com.castlemock.model.core.rule.ResponseRules;
import com.castlemock.model.core.http.HttpHeader;
import com.castlemock.model.core.http.HttpParameter;
import com.castlemock.web.core.fault.MockFaults;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * The response of one call when it is not left to the strategy of the operation or method:
 * <ol>
 * <li>the request names its response with a header ({@link MockScenario}), or</li>
 * <li>the caller has a temporary response ({@link TemporaryResponses}), or</li>
 * <li>a rule of the operation or method matches a value of the request ({@link ResponseRule}).</li>
 * </ol>
 * A call with neither is not touched here: it is answered by the strategy, as it always was.
 */
@Component
public class MockChoice {

    /** Where the mock path leaves a note for the event of the request */
    private static final String CHOSEN_BY = MockChoice.class.getName() + ".chosenBy";

    /** The request named a response that the operation or method does not have */
    public static class NoSuchResponseException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        public NoSuchResponseException(final String message) {
            super(message);
        }
    }

    private final MockScenario scenario;
    private final MockCaller caller;
    private final TemporaryResponses temporaryResponses;
    private final ResponseChoiceCounter counter;
    private final MockFaults faults;

    /** For tests and for the parts that are built by hand: the defaults, nothing temporary */
    public MockChoice() {
        this(new MockScenario(), new MockCaller(), new TemporaryResponses(), new ResponseChoiceCounter(), new MockFaults());
    }

    public MockChoice(final MockScenario scenario, final MockCaller caller,
                      final TemporaryResponses temporaryResponses, final ResponseChoiceCounter counter) {
        this(scenario, caller, temporaryResponses, counter, new MockFaults());
    }

    @Autowired
    public MockChoice(final MockScenario scenario, final MockCaller caller,
                      final TemporaryResponses temporaryResponses, final ResponseChoiceCounter counter,
                      final MockFaults faults) {
        this.faults = Objects.requireNonNull(faults, "faults");
        this.scenario = Objects.requireNonNull(scenario, "scenario");
        this.caller = Objects.requireNonNull(caller, "caller");
        this.temporaryResponses = Objects.requireNonNull(temporaryResponses, "temporaryResponses");
        this.counter = Objects.requireNonNull(counter, "counter");
    }

    /**
     * @param kind       REST or SOAP
     * @param targetId   The id of the operation or method
     * @param targetText How a message names it, for example "the operation Add"
     * @return The response that the request or its caller chose, or empty when the strategy decides
     * @throws NoSuchResponseException When the request names a response that does not exist
     */
    public <T> Optional<T> choose(final String kind, final Collection<HttpHeader> headers, final HttpServletRequest request,
                                  final String targetId, final String targetText, final List<T> responses,
                                  final Function<T, String> id, final Function<T, String> name,
                                  final Predicate<T> enabled) {
        return choose(kind, headers, request, targetId, targetText, responses, id, name, enabled, List.of(), null, List.of());
    }

    /**
     * @param rules      The response rules of the operation or method
     * @param body       The body of the request (the SOAP envelope), for the rules
     * @param parameters The query parameters of the request, for the rules
     */
    public <T> Optional<T> choose(final String kind, final Collection<HttpHeader> headers, final HttpServletRequest request,
                                  final String targetId, final String targetText, final List<T> responses,
                                  final Function<T, String> id, final Function<T, String> name,
                                  final Predicate<T> enabled, final List<ResponseRule> rules, final String body,
                                  final Collection<HttpParameter> parameters) {
        final Optional<String> asked = scenario.requested(headers);
        if (asked.isPresent()) {
            final T named = MockScenario.find(responses, name, enabled, asked.get())
                    .orElseThrow(() -> new NoSuchResponseException("No mock response named \"" + MockCaller.clean(asked.get())
                            + "\" for " + targetText + " (asked for with the header " + scenario.getHeader() + ")"));
            counter.count(ResponseChoiceCounter.Way.HEADER);
            request.setAttribute(CHOSEN_BY, "the header " + scenario.getHeader());
            return Optional.of(named);
        }
        final Optional<TemporaryResponses.Entry> temporary =
                temporaryResponses.find(kind, targetId, caller.mark(request), caller.host(request));
        if (temporary.isPresent()) {
            // A response that was deleted in the meantime: the strategy decides again
            final Optional<T> response = responses.stream()
                    .filter(candidate -> temporary.get().mockResponseId().equals(id.apply(candidate)))
                    .findFirst();
            if (response.isPresent()) {
                counter.count(ResponseChoiceCounter.Way.TEMPORARY_ANSWER);
                request.setAttribute(CHOSEN_BY, "the temporary response of " + temporary.get().username()
                        + " for " + temporary.get().caller());
            }
            return response;
        }
        // A rule by test data: the response of the first rule that the request matches. A rule
        // whose response was deleted is passed over
        if (rules != null && !rules.isEmpty()) {
            final Optional<ResponseRule> rule = ResponseRules.first(rules.stream()
                    .filter(candidate -> responses.stream().anyMatch(response -> candidate.getMockResponseId().equals(id.apply(response))))
                    .toList(), body, parameters);
            if (rule.isPresent()) {
                counter.count(ResponseChoiceCounter.Way.RULE);
                request.setAttribute(CHOSEN_BY, "the rule " + rule.get().getLabel() + " = " + rule.get().getValue()
                        + (rule.get().getCreatedBy() == null ? "" : " of " + rule.get().getCreatedBy()));
                return responses.stream()
                        .filter(candidate -> rule.get().getMockResponseId().equals(id.apply(candidate)))
                        .findFirst();
            }
        }
        // A share of the calls of an operation or method with that fault gets its chosen response.
        // The header and the temporary response of a test come first: a test gets what it asked for
        final Optional<String> share = faults.errorShare(kind, targetId, request);
        if (share.isPresent()) {
            return responses.stream()
                    .filter(candidate -> share.get().equals(id.apply(candidate)))
                    .findFirst();
        }
        return Optional.empty();
    }

    /**
     * Remembers the caller of the operation or method, for the list that the page offers.
     *
     * @return The mark of the caller, or its address when the call has no mark
     */
    public String seen(final HttpServletRequest request, final String targetId) {
        final Optional<String> mark = caller.mark(request);
        final String host = caller.host(request);
        temporaryResponses.seen(targetId, mark, host);
        return mark.orElse(host);
    }

    /**
     * @return What chose the response of this request, or null when it was the strategy
     */
    public String chosenBy(final HttpServletRequest request) {
        final Object value = request.getAttribute(CHOSEN_BY);
        return value == null ? null : value.toString();
    }

    /**
     * @return The parameters of the request without the mark of the caller
     */
    public Set<HttpParameter> withoutMark(final Set<HttpParameter> parameters) {
        return caller.withoutMark(parameters);
    }

}
