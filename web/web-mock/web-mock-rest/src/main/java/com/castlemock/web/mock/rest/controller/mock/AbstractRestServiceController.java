/*
 * Copyright 2015 Karl Dahlgren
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

package com.castlemock.web.mock.rest.controller.mock;

import com.castlemock.model.core.ServiceProcessor;
import com.castlemock.model.core.http.HttpHeader;
import com.castlemock.model.core.http.HttpMethod;
import com.castlemock.model.core.http.HttpParameter;
import com.castlemock.model.core.utility.IdUtility;
import com.castlemock.model.core.utility.JsonPathUtility;
import com.castlemock.model.core.utility.XPathUtility;
import com.castlemock.model.core.utility.parser.ExternalInputBuilder;
import com.castlemock.model.core.utility.parser.TextParser;
import com.castlemock.model.core.utility.parser.expression.argument.ExpressionArgument;
import com.castlemock.model.mock.rest.domain.RestEvent;
import com.castlemock.model.mock.rest.domain.RestMethod;
import com.castlemock.model.mock.rest.domain.RestMethodStatus;
import com.castlemock.model.mock.rest.domain.RestMockResponse;
import com.castlemock.model.mock.rest.domain.RestMockResponseStatus;
import com.castlemock.model.mock.rest.domain.RestRequest;
import com.castlemock.model.mock.rest.domain.RestResponse;
import com.castlemock.model.mock.rest.domain.RestResponseStrategy;
import com.castlemock.service.mock.rest.event.input.CreateRestEventInput;
import com.castlemock.service.mock.rest.event.input.UpdateRestEventCallbacksInput;
import com.castlemock.service.mock.rest.event.output.UpdateRestEventCallbacksOutput;
import com.castlemock.service.mock.rest.project.exception.RestMethodNotFoundException;
import com.castlemock.service.mock.rest.project.input.CreateRestMockResponseInput;
import com.castlemock.service.mock.rest.project.input.IdentifyRestMethodInput;
import com.castlemock.service.mock.rest.project.input.UpdateCurrentRestMockResponseSequenceIndexInput;
import com.castlemock.service.mock.rest.project.input.UpdateRestMethodsStatusInput;
import com.castlemock.service.mock.rest.project.output.IdentifyRestMethodOutput;
import com.castlemock.web.core.controller.AbstractController;
import com.castlemock.web.core.utility.HttpMessageSupport;
import com.castlemock.web.core.scenario.MockChoice;
import com.castlemock.web.core.usage.MockUsage;
import com.castlemock.web.core.event.EventSecrets;
import com.castlemock.web.core.definition.DefinitionChecks;
import com.castlemock.web.core.fault.MockFaults;
import com.castlemock.web.core.callback.MockCallbacks;
import com.castlemock.model.core.template.TemplateRequest;
import com.castlemock.web.core.template.MockTemplates;
import com.castlemock.web.mock.rest.definition.RestDefinition;
import com.castlemock.web.mock.rest.definition.RestDefinitionCheck;
import com.castlemock.web.core.monitoring.MockMetrics;
import com.castlemock.web.mock.rest.model.RestException;
import com.castlemock.web.mock.rest.model.RestMockResponseNotFoundException;
import com.castlemock.web.mock.rest.utility.RestClient;
import com.castlemock.web.mock.rest.utility.RestHeaderQueryValidator;
import com.castlemock.web.mock.rest.utility.RestParameterQueryValidator;
import com.castlemock.web.mock.rest.utility.compare.RestMockResponseNameComparator;
import com.google.common.base.Preconditions;
import jakarta.servlet.ServletContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The abstract REST controller is a base class shared among all the REST service classes.
 *
 * @author Karl Dahlgren
 * @since 1.0
 */
public abstract class AbstractRestServiceController extends AbstractController {

    private static final String REST = "rest";
    private static final String APPLICATION = "application";
    private static final String CONTENT_ENCODING = "Content-Encoding";
    private static final String RECORDED_RESPONSE_NAME = "Recorded response";
    private static final DateFormat DATE_FORMAT = new SimpleDateFormat("yyyy/MM/dd HH:mm:ss");
    private static final Random RANDOM = new Random();
    private static final Logger LOGGER = LoggerFactory.getLogger(AbstractRestServiceController.class);

    private static final RestMockResponseNameComparator MOCK_RESPONSE_NAME_COMPARATOR =
            new RestMockResponseNameComparator();

    private final ServletContext servletContext;
    private MockMetrics mockMetrics;
    private MockChoice mockChoice = new MockChoice();
    private MockUsage mockUsage = new MockUsage();
    private EventSecrets eventSecrets = new EventSecrets();
    private MockFaults mockFaults = new MockFaults();
    private MockCallbacks mockCallbacks = new MockCallbacks();
    private DefinitionChecks definitionChecks = new DefinitionChecks();
    private RestDefinitionCheck restDefinitionCheck;
    private static final String NOT_CHECKED = "Not checked: ";
    private final RestClient restClient;

    protected AbstractRestServiceController(final ServiceProcessor serviceProcessor,
                                            final ServletContext servletContext,
                                            final RestClient restClient){
        super(serviceProcessor);
        this.servletContext = Objects.requireNonNull(servletContext, "servletContext");
        this.restClient = Objects.requireNonNull(restClient, "restClient");
    }

    /**
     * @param projectId           The id of the project which the incoming request and mocked response belongs to
     * @param applicationId       The id of the application which the incoming and mocked response belongs to
     * @param httpMethod          The request method
     * @param httpServletRequest  The incoming request
     * @param httpServletResponse The outgoing response
     * @return Returns the response as an String
     */
    protected ResponseEntity<String> process(final String projectId,
                                             final String applicationId,
                                             final HttpMethod httpMethod,
                                             final HttpServletRequest httpServletRequest,
                                             final HttpServletResponse httpServletResponse) {
        final long started = System.nanoTime();
        String metricProject = MockMetrics.UNKNOWN_PROJECT;
        String metricResult = MockMetrics.FAULT;
        try {
            Preconditions.checkNotNull(projectId, "The project id cannot be null");
            Preconditions.checkNotNull(applicationId, "The application id cannot be null");
            Preconditions.checkNotNull(httpMethod, "The REST method cannot be null");
            Preconditions.checkNotNull(httpServletRequest, "The HTTP Servlet Request cannot be null");
            Preconditions.checkNotNull(httpServletResponse, "The HTTP Servlet Response cannot be null");
            final RestRequest restRequest = prepareRequest(projectId, applicationId, httpMethod, httpServletRequest);

            final IdentifyRestMethodOutput output = serviceProcessor.process(IdentifyRestMethodInput.builder()
                    .projectId(projectId)
                    .applicationId(applicationId)
                    .resourceUri(restRequest.getUri())
                    .httpMethod(httpMethod)
                    .httpParameters(restRequest.getHttpParameters())
                    .build());
            final String resourceId = output.getResourceId();
            // The project is known from here on
            metricProject = projectId;

            final ResponseEntity<String> answer = process(restRequest, projectId, applicationId, resourceId,
                    output.getMethod(), output.getPathParameters(),
                    httpServletRequest);
            metricResult = output.getMethod().getStatus().name();
            return answer;
        } catch (RestMethodNotFoundException | RestMockResponseNotFoundException exception) {
            metricResult = MockMetrics.NO_RESPONSE;
            // A gap in the mock configuration, not a failure of the server:
            // one line in the log and an answer that tells the client what is missing
            LOGGER.warn("{} (project: {}, application: {}, request: {} {}, client: {})", exception.getMessage(),
                    projectId, applicationId, httpMethod, httpServletRequest.getRequestURI(),
                    HttpMessageSupport.client(httpServletRequest));
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .contentType(MediaType.TEXT_PLAIN)
                    .body(exception.getMessage());
        } catch (MockTemplates.TemplateFailure exception) {
            // The template of the mock response cannot answer this request: one line in the
            // log and an answer that says why, not a stack
            LOGGER.warn("{} (project: {}, application: {}, request: {} {}, client: {})", exception.getMessage(),
                    projectId, applicationId, httpMethod, httpServletRequest.getRequestURI(),
                    HttpMessageSupport.client(httpServletRequest));
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .contentType(MediaType.TEXT_PLAIN)
                    .body(exception.getMessage());
        } catch (com.castlemock.web.core.forward.ForwardHosts.RefusedException exception) {
            // The method is forwarded to a host that mocks may not call (CASTLEMOCK_FORWARD_HOSTS).
            // The line is in the log already; the caller reads why and what to do
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .contentType(MediaType.TEXT_PLAIN)
                    .body(exception.getMessage());
        } catch (Exception exception) {
            LOGGER.error("REST service exception (client: " + HttpMessageSupport.client(httpServletRequest) + "): "
                    + exception.getMessage(), exception);
            throw new RestException(exception);
        } finally {
            if (mockMetrics != null) {
                mockMetrics.recordCall("REST", metricProject, metricResult, System.nanoTime() - started);
            }
        }
    }

    /** The setting of the projects that are checked against their definition; without it no project is checked */
    @Autowired(required = false)
    public void setDefinitionChecks(final DefinitionChecks definitionChecks) {
        this.definitionChecks = definitionChecks;
    }

    @Autowired(required = false)
    public void setRestDefinitionCheck(final RestDefinitionCheck restDefinitionCheck) {
        this.restDefinitionCheck = restDefinitionCheck;
    }

    /**
     * What of the request does not match the definition of the project; empty for a project that is
     * not checked. A definition that cannot be used is one entry that says so, and is never a reason
     * to refuse a request.
     */
    private List<String> definitionProblems(final DefinitionChecks.Mode mode, final String projectId, final RestRequest request) {
        if (mode == DefinitionChecks.Mode.OFF || restDefinitionCheck == null) {
            return List.of();
        }
        try {
            final RestDefinition definition = restDefinitionCheck.of(projectId);
            if (!definition.usable()) {
                return List.of(NOT_CHECKED + definition.reason());
            }
            final Map<String, List<String>> query = new java.util.LinkedHashMap<>();
            request.getHttpParameters().forEach(parameter ->
                    query.computeIfAbsent(parameter.getName(), name -> new java.util.ArrayList<>()).add(parameter.getValue()));
            final Map<String, String> headers = new java.util.LinkedHashMap<>();
            request.getHttpHeaders().forEach(header -> headers.put(header.getName(), header.getValue()));
            return definition.request(request.getHttpMethod().name(), request.getUri(), query, headers,
                    request.getContentType().orElse(null), request.getBody().orElse(null));
        } catch (RuntimeException exception) {
            // The check never takes the answer of the mock away
            LOGGER.warn("The request to the project {} could not be checked against the definition: {}", projectId, exception.toString());
            return List.of(NOT_CHECKED + exception.getMessage());
        }
    }

    /** The answer to a request that is refused: the status 400 and the problems as JSON */
    private static String refusal(final List<String> problems) {
        final StringBuilder body = new StringBuilder("{\"message\":\"The request does not match the definition of the mock\",\"problems\":[");
        for (int index = 0; index < problems.size() && index < DefinitionChecks.MAX_PROBLEMS; index++) {
            body.append(index == 0 ? "" : ",").append('"');
            for (char character : problems.get(index).toCharArray()) {
                switch (character) {
                    case '"' -> body.append("\\\"");
                    case '\\' -> body.append("\\\\");
                    default -> body.append(character < 0x20 ? " " : String.valueOf(character));
                }
            }
            body.append('"');
        }
        return body.append("]}").toString();
    }

    /** The callbacks and the hosts they may call; without the setting no callback is sent */
    @Autowired(required = false)
    public void setMockCallbacks(final MockCallbacks mockCallbacks) {
        this.mockCallbacks = mockCallbacks;
    }

    @Autowired(required = false)
    public void setMockFaults(final MockFaults mockFaults) {
        this.mockFaults = mockFaults;
    }

    @Autowired(required = false)
    public void setEventSecrets(final EventSecrets eventSecrets) {
        this.eventSecrets = eventSecrets;
    }

    /** The request as the event keeps it: the values of the headers that hold passwords and tokens are hidden */
    private RestRequest withoutSecrets(final RestRequest request) {
        final Set<HttpHeader> headers = eventSecrets.hide(request.getHttpHeaders());
        if (headers == request.getHttpHeaders()) {
            return request;
        }
        return RestRequest.builder()
                .body(request.getBody().orElse(null))
                .contentType(request.getContentType().orElse(null))
                .uri(request.getUri())
                .httpMethod(request.getHttpMethod())
                .httpHeaders(headers)
                .httpParameters(request.getHttpParameters())
                .build();
    }

    private RestResponse withoutSecrets(final RestResponse response) {
        if (response == null) {
            return null;
        }
        final List<HttpHeader> headers = eventSecrets.hide(response.getHttpHeaders());
        if (headers == response.getHttpHeaders()) {
            return response;
        }
        return RestResponse.builder()
                .body(response.getBody().orElse(null))
                .mockResponseName(response.getMockResponseName().orElse(null))
                .httpStatusCode(response.getHttpStatusCode())
                .contentType(response.getContentType().orElse(null))
                .httpHeaders(headers)
                .contentEncodings(response.getContentEncodings())
                .build();
    }

    @Autowired(required = false)
    public void setMockUsage(final MockUsage mockUsage) {
        this.mockUsage = mockUsage;
    }

    @Autowired(required = false)
    public void setMockChoice(final MockChoice mockChoice) {
        this.mockChoice = mockChoice;
    }

    /** The numbers for the monitoring. Not set in tests that build the controller by hand */
    @Autowired(required = false)
    public void setMockMetrics(final MockMetrics mockMetrics) {
        this.mockMetrics = mockMetrics;
    }

    /**
     * The method prepares a request
     *
     * @param projectId          The id of the project that the incoming request belongs to
     * @param applicationId      The id of the application that the incoming request belongs to
     * @param httpMethod         The HTTP method that should be mocked, such as GET or POST
     * @param httpServletRequest The incoming request
     * @return A new created project
     */
    private RestRequest prepareRequest(final String projectId,
                                       final String applicationId,
                                       final HttpMethod httpMethod,
                                       final HttpServletRequest httpServletRequest) {

        final String body = HttpMessageSupport.getBody(httpServletRequest);
        final String incomingRequestUri = httpServletRequest.getRequestURI();
        final String restResourceUri = incomingRequestUri.replace(servletContext.getContextPath() + SLASH + MOCK + SLASH + REST +
                SLASH + PROJECT + SLASH + projectId + SLASH + APPLICATION + SLASH + applicationId, EMPTY);
        // Without the mark of the caller: query matching and forwarding see the request as it was meant
        final Set<HttpParameter> httpParameters = mockChoice.withoutMark(HttpMessageSupport.extractParameters(httpServletRequest));
        final Set<HttpHeader> httpHeaders = HttpMessageSupport.extractHttpHeaders(httpServletRequest);
        return RestRequest.builder()
                .body(body)
                .uri(restResourceUri)
                .httpMethod(httpMethod)
                .httpHeaders(httpHeaders)
                .httpParameters(httpParameters)
                .contentType(httpServletRequest.getContentType())
                .build();
    }

    /**
     * The process method provides the functionality to process an incoming request. The request will be identified
     * and a corresponding action will be applied for the request. The following actions are support:
     * Forward, record, mock or disable.
     *
     * @param restRequest         The incoming request
     * @param projectId           The id of the project that the incoming request belongs to
     * @param applicationId       The id of the application that the incoming request belongs to
     * @param resourceId          The id of the resource that the incoming request belongs to
     * @param restMethod          The REST method which the incoming request belongs to
     * @return A response in String format
     */
    protected ResponseEntity<String> process(final RestRequest restRequest,
                                             final String projectId,
                                             final String applicationId,
                                             final String resourceId,
                                             final RestMethod restMethod,
                                             final Map<String, Set<String>> pathParameters,
                                             final HttpServletRequest httpServletRequest) {
        Preconditions.checkNotNull(restRequest, "Rest request cannot be null");
        final Date startDate = new Date();
        RestResponse response = null;
        String definition = null;
        try {
            final DefinitionChecks.Mode check = definitionChecks.mode("REST", projectId);
            final List<String> problems = definitionProblems(check, projectId, restRequest);
            definition = DefinitionChecks.text(problems);
            if (check == DefinitionChecks.Mode.REFUSE && !problems.isEmpty() && !problems.get(0).startsWith(NOT_CHECKED)) {
                final String body = refusal(problems);
                response = RestResponse.builder()
                        .body(body)
                        .httpStatusCode(HttpStatus.BAD_REQUEST.value())
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .httpHeaders(List.of())
                        .contentEncodings(List.of())
                        .build();
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).contentType(MediaType.APPLICATION_JSON).body(body);
            }
            // A fault that is set on the method or asked for by the request: a delay or a silence
            // is waited here, and a closed connection ends the call without an answer
            final MockFaults.Finish finish;
            try {
                finish = mockFaults.before("REST", restMethod.getId(), restRequest.getHttpHeaders(), httpServletRequest);
            } catch (MockFaults.UnknownFaultException exception) {
                throw new RestMockResponseNotFoundException(exception.getMessage());
            }
            if (finish == MockFaults.Finish.DROP) {
                mockFaults.drop(httpServletRequest);
                return null;
            }
            if (RestMethodStatus.DISABLED.equals(restMethod.getStatus())) {
                throw new RestException("The requested REST method, " + restMethod.getName() + ", is disabled");
            } else if (RestMethodStatus.FORWARDED.equals(restMethod.getStatus())) {
                response = forwardRequest(restRequest, restMethod);
            } else if (RestMethodStatus.RECORDING.equals(restMethod.getStatus())) {
                response = forwardRequestAndRecordResponse(restRequest, projectId, applicationId, resourceId, restMethod);
            } else if (RestMethodStatus.RECORD_ONCE.equals(restMethod.getStatus())) {
                response = forwardRequestAndRecordResponseOnce(restRequest, projectId, applicationId, resourceId, restMethod);
            } else if (RestMethodStatus.ECHO.equals(restMethod.getStatus())) {
                response = echoResponse(restRequest);
            } else { // Status.MOCKED
                response = mockResponse(restRequest, projectId, applicationId, resourceId, restMethod, pathParameters, httpServletRequest);
            }

            final HttpHeaders responseHeaders = new HttpHeaders();

            response.getHttpHeaders()
                    .stream()
                    .filter(httpHeader -> !httpHeader.getName().equalsIgnoreCase(CONTENT_ENCODING))
                    .forEach(httpHeader -> {
                        final List<String> headerValues = new LinkedList<>();
                        headerValues.add(httpHeader.getValue());
                        responseHeaders.put(httpHeader.getName(), headerValues);
                    });

            if (restMethod.getSimulateNetworkDelay().orElse(false) &&
                    restMethod.getNetworkDelay().isPresent()) {
                try {
                    Thread.sleep(restMethod.getNetworkDelay().get());
                } catch (InterruptedException e) {
                    LOGGER.error("Unable to simulate network delay", e);
                }
            }

            if (finish == MockFaults.Finish.CUT) {
                final Map<String, String> headers = new java.util.LinkedHashMap<>();
                responseHeaders.forEach((name, values) -> headers.put(name, values.isEmpty() ? "" : values.get(0)));
                mockFaults.cut(httpServletRequest, response.getHttpStatusCode(), headers, null,
                        response.getBody().orElse("").getBytes(java.nio.charset.StandardCharsets.UTF_8));
                return null;
            }
            return new ResponseEntity<>(finish == MockFaults.Finish.EMPTY ? null : response.getBody().orElse(null), responseHeaders,
                    HttpStatus.valueOf(response.getHttpStatusCode()));
        } finally {
            final RestEvent event = RestEvent.builder()
                    .id(IdUtility.generateId())
                    .resourceName(restMethod.getName())
                    .request(withoutSecrets(restRequest))
                    .response(withoutSecrets(response))
                    .projectId(projectId)
                    .applicationId(applicationId)
                    .resourceId(resourceId)
                    .methodId(restMethod.getId())
                    .caller(mockChoice.seen(httpServletRequest, restMethod.getId()))
                    .chosenBy(mockChoice.chosenBy(httpServletRequest))
                    .fault(mockFaults.played(httpServletRequest))
                    .definition(definition)
                    .callbacks(mockCallbacks.begin(httpServletRequest))
                    .startDate(startDate)
                    .endDate(new Date())
                    .build();
            serviceProcessor.processAsync(CreateRestEventInput.builder()
                    .restEvent(event)
                    .build());
            // The callbacks of the mock response go out in the background; their results come into the event
            mockCallbacks.send(httpServletRequest, "REST", projectId, results ->
                    serviceProcessor.<UpdateRestEventCallbacksInput, UpdateRestEventCallbacksOutput>process(
                            new UpdateRestEventCallbacksInput(event.getId(), results)).updated());
            mockUsage.record("REST", projectId, applicationId, resourceId, restMethod.getId(), httpServletRequest);
        }
    }

    /**
     * The method provides the functionality to forward a request to another endpoint
     *
     * @param request    The incoming request
     * @param restMethod The REST method which the incoming request belongs to
     * @return The response received from the external endpoint
     */
    private RestResponse forwardRequest(final RestRequest request,
                                        final RestMethod restMethod) {
        return restClient.getResponse(request, restMethod).orElseThrow(() -> new RestException("Unable to forward request to configured endpoint"));
    }

    /**
     * The method provides the functionality to forward a request to another endpoint. The response
     * will be recorded and can later be used as a mocked response
     *
     * @param restRequest The incoming request
     * @param restMethod  The REST method which the incoming request belongs to
     * @return The response received from the external endpoint
     */
    private RestResponse forwardRequestAndRecordResponse(final RestRequest restRequest,
                                                         final String projectId,
                                                         final String applicationId,
                                                         final String resourceId,
                                                         final RestMethod restMethod) {
        final RestResponse response = forwardRequest(restRequest, restMethod);
        serviceProcessor.processAsync(CreateRestMockResponseInput.builder()
                .projectId(projectId)
                .applicationId(applicationId)
                .resourceId(resourceId)
                .methodId(restMethod.getId())
                .name(RECORDED_RESPONSE_NAME + SPACE + DATE_FORMAT.format(new Date()))
                .body(response.getBody().orElse(null))
                .methodId(restMethod.getId())
                .status(RestMockResponseStatus.ENABLED)
                .httpHeaders(response.getHttpHeaders())
                .httpStatusCode(response.getHttpStatusCode())
                .usingExpressions(Boolean.FALSE)
                .build());
        return response;
    }

    /**
     * The method provides the functionality to forward a request to another endpoint. The response
     * will be recorded and can later be used as a mocked response. The REST method status will be updated
     * to mocked.
     *
     * @param restRequest   The incoming request
     * @param projectId     The id of the project that the incoming request belongs to
     * @param applicationId The id of the application that the incoming request belongs to
     * @param resourceId    The id of the resource that the incoming request belongs to
     * @param restMethod    The REST method which the incoming request belongs to
     * @return The response received from the external endpoint
     */
    private RestResponse forwardRequestAndRecordResponseOnce(final RestRequest restRequest,
                                                             final String projectId,
                                                             final String applicationId,
                                                             final String resourceId,
                                                             final RestMethod restMethod) {
        final RestResponse response =
                forwardRequestAndRecordResponse(restRequest, projectId,
                        applicationId, resourceId, restMethod);
        serviceProcessor.process(UpdateRestMethodsStatusInput.builder()
                .projectId(projectId)
                .applicationId(applicationId)
                .resourceId(resourceId)
                .methodId(restMethod.getId())
                .methodStatus(RestMethodStatus.MOCKED)
                .build());
        return response;
    }

    /**
     * The method will echo the incoming {@link RestRequest} and create a {@link RestResponse}
     * with the same body, content type and headers.
     *
     * @param request The incoming {@link RestRequest} that will be echoed back to the
     *                service consumer.
     * @return A {@link RestResponse} based on the provided {@link RestRequest}.
     * @since 1.14
     */
    private RestResponse echoResponse(final RestRequest request) {



        final List<HttpHeader> headers = request.getContentType()
                .map(contentType -> List.of(HttpHeader.builder()
                        .name(CONTENT_TYPE)
                        .value(contentType)
                        .build()))
                .orElseGet(List::of);

        return RestResponse.builder()
                .body(request.getBody().orElse(null))
                .contentType(request.getContentType().orElse(null))
                .httpHeaders(headers)
                .httpStatusCode(DEFAULT_ECHO_RESPONSE_CODE)
                .build();
    }

    /**
     * The method is responsible for mocking a REST service. The method will identify which mocked response
     * will be returned.
     *
     * @param restMethod The REST method which the incoming request belongs to
     * @return Returns a selected mocked response which will be returned to the service consumer
     */
    protected RestResponse mockResponse(final RestRequest restRequest,
                                        final String projectId,
                                        final String applicationId,
                                        final String resourceId,
                                        final RestMethod restMethod,
                                        final Map<String, Set<String>> pathParameters,
                                        final HttpServletRequest httpServletRequest) {
        // The request names its response, or its caller has a temporary one: that response is
        // given, enabled or not. The strategy is not asked and the sequence does not move on
        final Optional<RestMockResponse> chosen;
        try {
            chosen = mockChoice.choose("REST", restRequest.getHttpHeaders(), httpServletRequest, restMethod.getId(),
                    "the method " + restMethod.getName(), restMethod.getMockResponses(), RestMockResponse::getId,
                    RestMockResponse::getName, candidate -> RestMockResponseStatus.ENABLED.equals(candidate.getStatus()),
                    restMethod.getResponseRules(), restRequest.getBody().orElse(null), restRequest.getHttpParameters());
        } catch (MockChoice.NoSuchResponseException exception) {
            throw new RestMockResponseNotFoundException(exception.getMessage());
        }
        if (chosen.isPresent()) {
            return toRestResponse(chosen.get(), restRequest, pathParameters, httpServletRequest);
        }

        // Extract the accept-header value.
        final Collection<String> acceptHeaderValues = getHeaderValues(ACCEPT_HEADER, restRequest.getHttpHeaders());


        // Iterate through all mocked responses and extract the ones
        // that are active.
        final List<RestMockResponse> enabledMockResponses = new ArrayList<>();
        for (RestMockResponse mockResponse : restMethod.getMockResponses()) {
            if (mockResponse.getStatus().equals(RestMockResponseStatus.ENABLED)) {
                enabledMockResponses.add(mockResponse);
            }
        }

        enabledMockResponses.sort(MOCK_RESPONSE_NAME_COMPARATOR);

        final List<RestMockResponse> mockResponses = new ArrayList<>();

        if (acceptHeaderValues != null) {
            // Find request that matches the accept-header.
            for (RestMockResponse mockResponse : enabledMockResponses) {
                // The accept header has to match the content type.
                final Collection<String> mockResponseContentTypeValues = getHeaderValues(CONTENT_TYPE, mockResponse.getHttpHeaders());
                mockResponseContentTypeValues.retainAll(acceptHeaderValues);
                if (!mockResponseContentTypeValues.isEmpty()) {
                    mockResponses.add(mockResponse);
                }
            }
        }

        // If no mock responses are matching the accept-header, then
        // any mock response will do.
        if (mockResponses.isEmpty()) {
            mockResponses.addAll(enabledMockResponses);
        }

        RestMockResponse mockResponse = null;
        if (mockResponses.isEmpty()) {
            throw new RestMockResponseNotFoundException("No mocked response created for operation " + restMethod.getName());
        } else if (restMethod.getResponseStrategy().equals(RestResponseStrategy.RANDOM)) {
            final int responseIndex = RANDOM.nextInt(mockResponses.size());
            mockResponse = mockResponses.get(responseIndex);
        } else if (restMethod.getResponseStrategy().equals(RestResponseStrategy.SEQUENCE)) {
            Integer currentSequenceNumber = restMethod.getCurrentResponseSequenceIndex();
            if (currentSequenceNumber >= mockResponses.size()) {
                currentSequenceNumber = 0;
            }
            mockResponse = mockResponses.get(currentSequenceNumber);
            serviceProcessor.process(UpdateCurrentRestMockResponseSequenceIndexInput.builder()
                    .projectId(projectId)
                    .applicationId(applicationId)
                    .resourceId(resourceId)
                    .methodId(restMethod.getId())
                    .currentRestMockResponseSequenceIndex(currentSequenceNumber + 1)
                    .build());
        } else if (restMethod.getResponseStrategy().equals(RestResponseStrategy.QUERY_MATCH)) {
            mockResponse = mockResponses.stream()
                    .filter(tmp -> RestParameterQueryValidator.validate(tmp.getParameterQueries(), pathParameters))
                    .findFirst()
                    .orElse(null);

            if (mockResponse == null) {
                LOGGER.info("Unable to match the input Query to a response");
                mockResponse = this.getDefaultMockResponse(restMethod, mockResponses).orElse(null);
            }
        } else if (restMethod.getResponseStrategy().equals(RestResponseStrategy.XPATH)) {
            mockResponse = restRequest.getBody()
                    .flatMap(body -> mockResponses.stream()
                            .filter(testedMockResponse -> testedMockResponse.getXpathExpressions()
                                    .stream()
                                    .anyMatch(xPathExpression -> XPathUtility.isValidXPathExpr(body, xPathExpression.getExpression())))
                            .findFirst())
                    .orElse(null);

            if (mockResponse == null) {
                LOGGER.info("Unable to match the input XPath to a response");
                mockResponse = this.getDefaultMockResponse(restMethod, mockResponses).orElse(null);
            }

        } else if (restMethod.getResponseStrategy().equals(RestResponseStrategy.JSON_PATH)) {
            mockResponse = restRequest.getBody()
                    .flatMap(body -> mockResponses.stream()
                            .filter(testedMockResponse -> testedMockResponse.getJsonPathExpressions()
                                    .stream()
                                    .anyMatch(jsonPathExpression -> JsonPathUtility.isValidJsonPathExpr(body, jsonPathExpression.getExpression())))
                            .findFirst())
                    .orElse(null);

            if (mockResponse == null) {
                LOGGER.info("Unable to match the input JSON Path to a response");
                mockResponse = this.getDefaultMockResponse(restMethod, mockResponses).orElse(null);
            }

        } else if (restMethod.getResponseStrategy().equals(RestResponseStrategy.HEADER_QUERY_MATCH)) {
            mockResponse = mockResponses.stream()
                    .filter(tmp -> RestHeaderQueryValidator.validate(tmp.getHeaderQueries(), restRequest.getHttpHeaders()))
                    .findFirst()
                    .orElse(null);

            if (mockResponse == null) {
                LOGGER.info("Unable to match the input Query to a response");
                mockResponse = this.getDefaultMockResponse(restMethod, mockResponses).orElse(null);
            }
        }

        if (mockResponse == null && restMethod.getAutomaticForward().orElse(false) && restMethod.getForwardedEndpoint().isPresent()) {
            return forwardRequest(restRequest, restMethod);
        }

        if (mockResponse == null) {
            throw new RestMockResponseNotFoundException("No mocked response created for operation " + restMethod.getName());
        }

        return toRestResponse(mockResponse, restRequest, pathParameters, httpServletRequest);
    }

    private RestResponse toRestResponse(final RestMockResponse mockResponse,
                                        final RestRequest restRequest,
                                        final Map<String, Set<String>> pathParameters,
                                        final HttpServletRequest httpServletRequest) {
        MockUsage.markResponse(httpServletRequest, mockResponse.getId());
        String body = mockResponse.getBody().orElse(null);
        final boolean expressions = mockResponse.getUsingExpressions().orElse(false);
        final Map<String, ExpressionArgument<?>> externalInput = !expressions ? null : new ExternalInputBuilder()
                .pathParameters(pathParameters)
                .queryStringParameters(restRequest.getHttpParameters())
                .requestUrl(httpServletRequest.getRequestURL().toString())
                .requestBody(restRequest.getBody().orElse(null))
                .build();
        // What fills a text of the mock response in from this request: its advanced template, whose
        // text outside the tags goes through the expressions when the mock response uses them too,
        // or the expressions alone, or nothing
        final UnaryOperator<String> filled;
        if (mockResponse.getUsingAdvancedTemplate().orElse(false)) {
            final TemplateRequest templateRequest = MockTemplates.request(restRequest.getBody().orElse(null),
                    restRequest.getHttpParameters(), pathParameters, restRequest.getHttpHeaders(),
                    httpServletRequest.getRequestURL().toString());
            filled = text -> MockTemplates.answer(mockResponse.getName(), text, templateRequest,
                    expressions ? outside -> new TextParser().parse(outside, externalInput).orElse("") : null);
        } else if (expressions) {
            filled = text -> new TextParser().parse(text, externalInput).orElse("");
        } else {
            filled = null;
        }
        if (filled != null) {
            body = filled.apply(body);
        }
        // The callbacks of the mock response are filled in the same way; they are sent after the answer
        MockCallbacks.plan(httpServletRequest, mockResponse.getName(), mockResponse.getCallbacks(), filled);
        return RestResponse.builder()
                .body(body)
                .mockResponseName(mockResponse.getName())
                .httpStatusCode(mockResponse.getHttpStatusCode())
                .httpHeaders(mockResponse.getHttpHeaders())
                .contentEncodings(mockResponse.getContentEncodings())
                .build();
    }

    private Optional<RestMockResponse> getDefaultMockResponse(final RestMethod restMethod,
                                                              final List<RestMockResponse> mockResponses) {
        return restMethod.getDefaultMockResponseId()
                .flatMap(defaultMockResponseId -> mockResponses.stream()
                        .filter(tmpMockResponse-> tmpMockResponse.getId().equals(defaultMockResponseId))
                        .findFirst());
    }

    /**
     * The method returns a list of values for a header ({@link HttpHeader}).
     *
     * @param headerName  The name of the header which value will be extracted and returned.
     * @param httpHeaders A list of {@link HttpHeader}s
     * @return A list of HTTP header values
     * @since 1.13
     */
    private Collection<String> getHeaderValues(final String headerName,
                                               final Collection<HttpHeader> httpHeaders) {
        return httpHeaders
                .stream()
                .filter(header -> headerName.equalsIgnoreCase(header.getName()))
                .findFirst()
                .map(HttpHeader::getValue)
                .map(header -> header.split(","))
                .map(Stream::of)
                .map(stream -> stream
                        .map(String::toLowerCase)
                        .collect(Collectors.toList()))
                .orElse(Collections.emptyList());
    }

}
