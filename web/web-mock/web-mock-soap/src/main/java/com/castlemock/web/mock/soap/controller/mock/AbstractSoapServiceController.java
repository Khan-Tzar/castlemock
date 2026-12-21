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

package com.castlemock.web.mock.soap.controller.mock;

import com.castlemock.model.core.ServiceProcessor;
import com.castlemock.model.core.http.HttpHeader;
import com.castlemock.model.core.utility.IdUtility;
import com.castlemock.model.mock.soap.domain.SoapEvent;
import com.castlemock.model.mock.soap.domain.SoapOperation;
import com.castlemock.model.mock.soap.domain.SoapRequest;
import com.castlemock.model.mock.soap.domain.SoapResourceType;
import com.castlemock.model.mock.soap.domain.SoapResponse;
import com.castlemock.model.mock.soap.domain.SoapVersion;
import com.castlemock.service.mock.soap.event.input.CreateSoapEventInput;
import com.castlemock.service.mock.soap.event.input.UpdateSoapEventCallbacksInput;
import com.castlemock.service.mock.soap.event.output.UpdateSoapEventCallbacksOutput;
import com.castlemock.web.core.callback.MockCallbacks;
import com.castlemock.service.mock.soap.project.input.IdentifySoapOperationInput;
import com.castlemock.service.mock.soap.project.input.LoadSoapResourceInput;
import com.castlemock.service.mock.soap.project.input.ReadSoapProjectInput;
import com.castlemock.service.mock.soap.project.output.IdentifySoapOperationOutput;
import com.castlemock.service.mock.soap.project.output.LoadSoapResourceOutput;
import com.castlemock.service.mock.soap.project.output.ReadSoapProjectOutput;
import com.castlemock.web.core.controller.AbstractController;
import com.castlemock.web.core.event.EventSecrets;
import com.castlemock.web.core.definition.DefinitionChecks;
import com.castlemock.web.core.fault.MockFaults;
import com.castlemock.web.core.template.MockTemplates;
import com.castlemock.web.mock.soap.definition.SoapDefinition;
import com.castlemock.web.mock.soap.definition.SoapDefinitionCheck;
import com.castlemock.web.core.monitoring.MockMetrics;
import com.castlemock.web.core.scenario.MockChoice;
import com.castlemock.web.core.usage.MockUsage;
import com.castlemock.web.mock.soap.converter.HttpServletRequestConverter;
import com.castlemock.web.mock.soap.factory.SoapStrategyFactory;
import com.castlemock.web.mock.soap.model.SoapException;
import com.castlemock.web.mock.soap.model.SoapMockResponseNotFoundException;
import com.castlemock.web.mock.soap.stategy.SoapStrategy;
import com.castlemock.web.mock.soap.stategy.SoapStrategyResult;
import com.castlemock.web.mock.soap.utility.SoapUtility;
import com.google.common.base.Preconditions;
import jakarta.servlet.ServletContext;
import com.castlemock.web.core.utility.HttpMessageSupport;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;

import java.util.Date;
import java.util.Enumeration;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * The AbstractSoapServiceController provides functionality that are shared for all the SOAP controllers
 *
 * @author Karl Dahlgren
 * @since 1.0
 */
@Controller
public abstract class AbstractSoapServiceController extends AbstractController {
    private static final String CONTENT_ENCODING = "Content-Encoding";
    private static final String DEFAULT_CHAR_SET = "charset=\"utf-8\"";
    private static final String NOT_CHECKED = "Not checked: ";
    private static final Logger LOGGER = LoggerFactory.getLogger(AbstractSoapServiceController.class);
    private final String contextPath;
    private final SoapStrategyFactory strategyFactory;
    private MockMetrics mockMetrics;
    private MockChoice mockChoice = new MockChoice();
    private MockUsage mockUsage = new MockUsage();
    private EventSecrets eventSecrets = new EventSecrets();
    private MockFaults mockFaults = new MockFaults();
    private MockCallbacks mockCallbacks = new MockCallbacks();
    private DefinitionChecks definitionChecks = new DefinitionChecks();
    private SoapDefinitionCheck soapDefinitionCheck;

    protected AbstractSoapServiceController(final ServiceProcessor serviceProcessor,
                                            final ServletContext servletContext,
                                            final SoapStrategyFactory strategyFactory) {
        super(serviceProcessor);
        this.contextPath = Objects.requireNonNull(servletContext.getContextPath(), "contextPath");
        this.strategyFactory = Objects.requireNonNull(strategyFactory, "strategyFactory");
    }

    /**
     * Process the incoming message by forwarding it to the main process method in
     * the AbstractServiceController class. However, the Protocol value SOAP is being
     * sent to the AbstractServiceController. This is used by AbstractServiceController
     * to indicate the type of the incoming request
     *
     * @param projectId           The id of the project which the incoming request and mocked response belongs to
     * @param httpServletRequest  The incoming request
     * @return Returns the response as a String
     */
    protected ResponseEntity<?> process(final String projectId,
                                        final HttpServletRequest httpServletRequest) {
        final long started = System.nanoTime();
        String metricProject = MockMetrics.UNKNOWN_PROJECT;
        String metricResult = MockMetrics.FAULT;
        try {
            Preconditions.checkNotNull(projectId, "THe project id cannot be null");
            Preconditions.checkNotNull(httpServletRequest, "The HTTP Servlet Request cannot be null");
            final SoapRequest request;
            try {
                request = HttpServletRequestConverter.toSoapRequest(httpServletRequest, projectId, contextPath);
            } catch (com.castlemock.service.mock.soap.utility.SoapUtility.InvalidSoapRequestException exception) {
                // The mistake of the caller, not an error of the server: one line, without the body
                LOGGER.warn("A request to the SOAP mock {} from {} is not a SOAP request and is answered 400: {}",
                        httpServletRequest.getRequestURI().replaceAll("[\\r\\n\\t]", "_"),
                        HttpMessageSupport.client(httpServletRequest), exception.getMessage());
                final HttpHeaders responseHeaders = new HttpHeaders();
                responseHeaders.put(CONTENT_TYPE, List.of("text/plain; " + DEFAULT_CHAR_SET));
                return new ResponseEntity<>("This is not a SOAP request: " + exception.getMessage()
                        + ". Send a SOAP envelope with the request element in its body.\n", responseHeaders, HttpStatus.BAD_REQUEST);
            }
            final IdentifySoapOperationOutput output = serviceProcessor.process(IdentifySoapOperationInput.builder()
                    .projectId(projectId)
                    .operationIdentifier(request.getOperationIdentifier())
                    .uri(request.getUri())
                    .httpMethod(request.getHttpMethod())
                    .type(request.getSoapVersion())
                    .build());
            final SoapOperation operation = output.getOperation();
            // The project is known from here on
            metricProject = projectId;
            try {
                final ResponseEntity<?> answer = process(projectId, output.getPortId(), operation, request, httpServletRequest);
                metricResult = operation.getStatus().name();
                return answer;
            } catch (SoapMockResponseNotFoundException exception) {
                metricResult = MockMetrics.NO_RESPONSE;
                // A gap in the mock configuration, not a failure of the server: one line in the
                // log, without the request, and a fault that tells the client what is missing
                LOGGER.warn("{} (project: {}, port: {}, operation: {}, client: {})", exception.getMessage(),
                        projectId, output.getPortId(), operation.getId(), HttpMessageSupport.client(httpServletRequest));
                return fault(request.getSoapVersion(), exception.getMessage());
            } catch (MockTemplates.TemplateFailure exception) {
                // The template of the mock response cannot answer this request: one line in
                // the log and a fault that says why, not a stack
                LOGGER.warn("{} (project: {}, port: {}, operation: {}, client: {})", exception.getMessage(),
                        projectId, output.getPortId(), operation.getId(), HttpMessageSupport.client(httpServletRequest));
                return fault(request.getSoapVersion(), exception.getMessage());
            } catch (com.castlemock.web.core.forward.ForwardHosts.RefusedException exception) {
                // The operation is forwarded to a host that mocks may not call (CASTLEMOCK_FORWARD_HOSTS).
                // The line is in the log already; the fault tells the client why and what to do
                return fault(request.getSoapVersion(), exception.getMessage());
            }
        } catch (Exception exception) {
            // The stack is written by the error handler; this line says who sent the call
            LOGGER.warn("The call to the SOAP project {} from {} failed: {}", projectId,
                    httpServletRequest == null ? "?" : HttpMessageSupport.client(httpServletRequest), exception.toString());
            LOGGER.debug("SOAP service exception: " + exception.getMessage(), exception);
            throw new SoapException(exception);
        } finally {
            if (mockMetrics != null) {
                mockMetrics.recordCall("SOAP", metricProject, metricResult, System.nanoTime() - started);
            }
        }
    }

    /** The setting of the projects that are checked against their WSDL; without it no project is checked */
    @Autowired(required = false)
    public void setDefinitionChecks(final DefinitionChecks definitionChecks) {
        this.definitionChecks = definitionChecks;
    }

    @Autowired(required = false)
    public void setSoapDefinitionCheck(final SoapDefinitionCheck soapDefinitionCheck) {
        this.soapDefinitionCheck = soapDefinitionCheck;
    }

    /**
     * What of the request does not match the WSDL of the project; empty for a project that is not
     * checked. A definition that cannot be used is one entry that says so, and is never a reason
     * to refuse a request.
     */
    private List<String> definitionProblems(final DefinitionChecks.Mode mode, final String projectId, final SoapRequest request) {
        if (mode == DefinitionChecks.Mode.OFF || soapDefinitionCheck == null) {
            return List.of();
        }
        try {
            final SoapDefinition definition = soapDefinitionCheck.of(projectId);
            if (!definition.usable()) {
                return List.of(NOT_CHECKED + definition.reason());
            }
            return definition.request(request.getEnvelope());
        } catch (RuntimeException exception) {
            // The check never takes the answer of the mock away
            LOGGER.warn("The request to the project {} could not be checked against the WSDL: {}", projectId, exception.toString());
            return List.of(NOT_CHECKED + exception.getMessage());
        }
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
    private SoapRequest withoutSecrets(final SoapRequest request) {
        final Set<HttpHeader> headers = eventSecrets.hide(request.getHttpHeaders());
        if (headers == request.getHttpHeaders()) {
            return request;
        }
        return SoapRequest.builder()
                .body(request.getBody())
                .envelope(request.getEnvelope())
                .contentType(request.getContentType())
                .uri(request.getUri())
                .httpMethod(request.getHttpMethod())
                .operationName(request.getOperationName())
                .soapVersion(request.getSoapVersion())
                .httpHeaders(headers)
                .operationIdentifier(request.getOperationIdentifier())
                .build();
    }

    private SoapResponse withoutSecrets(final SoapResponse response) {
        if (response == null) {
            return null;
        }
        final List<HttpHeader> headers = eventSecrets.hide(response.getHttpHeaders());
        if (headers == response.getHttpHeaders()) {
            return response;
        }
        return SoapResponse.builder()
                .body(response.getBody())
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

    protected ResponseEntity<?> processGet(final String projectId, final HttpServletRequest httpServletRequest) {
        try {
            Preconditions.checkNotNull(projectId, "The project id cannot be null");
            Preconditions.checkNotNull(httpServletRequest, "The HTTP Servlet Request cannot be null");
            Enumeration<String> parameterNames = httpServletRequest.getParameterNames();
            while (parameterNames.hasMoreElements()) {
                String parameterName = parameterNames.nextElement();
                if (parameterName.equalsIgnoreCase("wsdl")) {

                    return getWsdl(projectId)
                            .map(wsdl -> SoapUtility.getWsdlAddress(wsdl, httpServletRequest.getRequestURL().toString()))
                            .map(wsdl -> {
                                final HttpHeaders responseHeaders = new HttpHeaders();
                                responseHeaders.put(CONTENT_TYPE, List.of("text/xml; " + DEFAULT_CHAR_SET));
                                return new ResponseEntity<>(wsdl, responseHeaders, HttpStatus.OK);
                            })
                            .orElseGet(() -> ResponseEntity.notFound().build());
                }
            }

            // A GET that does not ask for the WSDL: somebody opened the address of the mock in a
            // browser. It is the mistake of the caller, not an error of the server
            final String address = httpServletRequest.getRequestURL().toString();
            LOGGER.warn("GET on the address of a SOAP mock without ?wsdl is answered 405: {} (client: {})",
                    address.replaceAll("[\\r\\n\\t]", "_"), HttpMessageSupport.client(httpServletRequest));
            final HttpHeaders responseHeaders = new HttpHeaders();
            responseHeaders.put(HttpHeaders.ALLOW, List.of("POST"));
            responseHeaders.put(CONTENT_TYPE, List.of("text/plain; " + DEFAULT_CHAR_SET));
            return new ResponseEntity<>("This is the address of a SOAP mock. Send the request with POST. The WSDL is at "
                    + address + "?wsdl\n", responseHeaders, HttpStatus.METHOD_NOT_ALLOWED);
        } catch (Exception exception) {
            LOGGER.debug("SOAP service exception: " + exception.getMessage(), exception);
            throw new SoapException(exception);
        }
    }

    private Optional<String> getWsdl(final String projectId) {
        final ReadSoapProjectOutput projectOutput = this.serviceProcessor.process(ReadSoapProjectInput.builder()
                .projectId(projectId)
                .build());
        return projectOutput.getProject()
                .flatMap(soapProject -> soapProject.getResources()
                        .stream()
                        .filter(soapResource -> SoapResourceType.WSDL.equals(soapResource.getType()))
                        .findFirst()
                        .flatMap(soapResource -> {
                    final LoadSoapResourceOutput loadOutput =
                            this.serviceProcessor.process(LoadSoapResourceInput.builder()
                                    .projectId(projectId)
                                    .resourceId(soapResource.getId())
                                    .build());
                    return loadOutput.getResource();
                        }));
    }

    /**
     * The process method is responsible for processing the incoming request and
     * finding the appropriate response. The method is also responsible for creating
     * events and storing them.
     *
     * @param soapProjectId       The id of the project that the incoming request belong to
     * @param soapPortId          The id of the port that the incoming request belong to
     * @param soapOperation       The operation that contain the appropriate mocked response
     * @param request             The incoming request
     * @return Returns the response as a String
     */
    protected ResponseEntity<?> process(final String soapProjectId,
                                        final String soapPortId,
                                        final SoapOperation soapOperation,
                                        final SoapRequest request,
                                        final HttpServletRequest httpServletRequest) {
        Preconditions.checkNotNull(request, "Request cannot be null");
        if (soapOperation == null) {
            throw new SoapException("Soap operation could not be found");
        }
        final Date startDate = new Date();
        SoapResponse response = null;
        String definition = null;
        try {
            final DefinitionChecks.Mode check = definitionChecks.mode("SOAP", soapProjectId);
            final List<String> problems = definitionProblems(check, soapProjectId, request);
            definition = DefinitionChecks.text(problems);
            if (check == DefinitionChecks.Mode.REFUSE && !problems.isEmpty() && !problems.get(0).startsWith(NOT_CHECKED)) {
                final ResponseEntity<String> refused = fault(request.getSoapVersion(),
                        "The request does not match the WSDL of the mock: " + definition.replace('\n', ' '), true);
                response = SoapResponse.builder()
                        .body(refused.getBody())
                        .httpStatusCode(refused.getStatusCode().value())
                        .httpHeaders(List.of())
                        .contentEncodings(List.of())
                        .build();
                return refused;
            }
            // A fault that is set on the operation or asked for by the request: a delay or a silence
            // is waited here, and a closed connection ends the call without an answer
            final MockFaults.Finish finish;
            try {
                finish = mockFaults.before("SOAP", soapOperation.getId(), request.getHttpHeaders(), httpServletRequest);
            } catch (MockFaults.UnknownFaultException exception) {
                throw new SoapMockResponseNotFoundException(exception.getMessage());
            }
            if (finish == MockFaults.Finish.DROP) {
                mockFaults.drop(httpServletRequest);
                return null;
            }
            final SoapStrategy soapStrategy = this.strategyFactory.getStrategy(soapOperation);
            final SoapStrategyResult result =
                    soapStrategy.process(request, soapProjectId, soapPortId, soapOperation, httpServletRequest);
            response = result.getResponse()
                    .orElseThrow(() -> new SoapMockResponseNotFoundException(
                            "No enabled mock response for the operation " + soapOperation.getName()));
            result.getPostServiceRequests()
                    .forEach(this.serviceProcessor::processAsync);

            final HttpHeaders headers = getHttpHeaders(request, response);
            simulateNetworkDelay(soapOperation);
            if (finish == MockFaults.Finish.CUT) {
                final java.util.Map<String, String> plain = new java.util.LinkedHashMap<>();
                headers.forEach((name, values) -> plain.put(name, values.isEmpty() ? "" : values.get(0)));
                mockFaults.cut(httpServletRequest, response.getHttpStatusCode(), plain, null,
                        String.valueOf(response.getBody()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
                return null;
            }
            return new ResponseEntity<>(finish == MockFaults.Finish.EMPTY ? null : response.getBody(), headers,
                    HttpStatus.valueOf(response.getHttpStatusCode()));
        } finally {
            final SoapEvent event = SoapEvent.builder()
                    .id(IdUtility.generateId())
                    .startDate(startDate)
                    .endDate(new Date())
                    .resourceName(soapOperation.getName())
                    .request(withoutSecrets(request))
                    .response(withoutSecrets(response))
                    .projectId(soapProjectId)
                    .portId(soapPortId)
                    .operationId(soapOperation.getId())
                    .caller(mockChoice.seen(httpServletRequest, soapOperation.getId()))
                    .chosenBy(mockChoice.chosenBy(httpServletRequest))
                    .fault(mockFaults.played(httpServletRequest))
                    .definition(definition)
                    .callbacks(mockCallbacks.begin(httpServletRequest))
                    .build();
            this.serviceProcessor.processAsync(CreateSoapEventInput.builder()
                    .soapEvent(event)
                    .build());
            // The callbacks of the mock response go out in the background; their results come into the event
            mockCallbacks.send(httpServletRequest, "SOAP", soapProjectId, results ->
                    this.serviceProcessor.<UpdateSoapEventCallbacksInput, UpdateSoapEventCallbacksOutput>process(
                            new UpdateSoapEventCallbacksInput(event.getId(), results)).updated());
            mockUsage.record("SOAP", soapProjectId, soapPortId, null, soapOperation.getId(), httpServletRequest);
        }
    }

    /**
     * A SOAP fault in the version that the client speaks. A fault is answered with the HTTP
     * status 500 in both versions; the reason is the text that the client shows.
     */
    static ResponseEntity<String> fault(final SoapVersion version, final String reason) {
        return fault(version, reason, false);
    }

    /**
     * @param caller True when the request is at fault (Client, Sender), false when the mock is (Server, Receiver)
     */
    static ResponseEntity<String> fault(final SoapVersion version, final String reason, final boolean caller) {
        final String text = reason
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
        final String body;
        if (SoapVersion.SOAP12.equals(version)) {
            body = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                    + "<env:Envelope xmlns:env=\"http://www.w3.org/2003/05/soap-envelope\"><env:Body><env:Fault>"
                    + "<env:Code><env:Value>env:" + (caller ? "Sender" : "Receiver") + "</env:Value></env:Code>"
                    + "<env:Reason><env:Text xml:lang=\"en\">" + text + "</env:Text></env:Reason>"
                    + "</env:Fault></env:Body></env:Envelope>";
        } else {
            body = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                    + "<soapenv:Envelope xmlns:soapenv=\"http://schemas.xmlsoap.org/soap/envelope/\"><soapenv:Body><soapenv:Fault>"
                    + "<faultcode>soapenv:" + (caller ? "Client" : "Server") + "</faultcode>"
                    + "<faultstring>" + text + "</faultstring>"
                    + "</soapenv:Fault></soapenv:Body></soapenv:Envelope>";
        }
        final HttpHeaders headers = new HttpHeaders();
        headers.put(CONTENT_TYPE, List.of(version.getContextType() + "; " + DEFAULT_CHAR_SET));
        return new ResponseEntity<>(body, headers, HttpStatus.INTERNAL_SERVER_ERROR);
    }

    private HttpHeaders getHttpHeaders(final SoapRequest request, final SoapResponse response) {
        final HttpHeaders responseHeaders = new HttpHeaders();
        responseHeaders.put(CONTENT_TYPE,
                List.of(request.getSoapVersion().getContextType() + "; " + DEFAULT_CHAR_SET));
        for (HttpHeader httpHeader : response.getHttpHeaders()) {
            responseHeaders.put(httpHeader.getName(), List.of(httpHeader.getValue()));
        }

        response.getHttpHeaders()
                .stream()
                .filter(httpHeader -> !httpHeader.getName().equalsIgnoreCase(CONTENT_ENCODING))
                .forEach(httpHeader -> responseHeaders.put(httpHeader.getName(), List.of(httpHeader.getValue())));

        return responseHeaders;
    }

    private void simulateNetworkDelay(final SoapOperation operation) {
        if (operation.getSimulateNetworkDelay().orElse(false) &&
                operation.getNetworkDelay().orElse(0L) >= 0L) {
            try {
                Thread.sleep(operation.getNetworkDelay().get());
            } catch (InterruptedException e) {
                LOGGER.error("Unable to simulate network delay", e);
            }
        }
    }

}
