/*
 * Copyright 2018 Karl Dahlgren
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
import com.castlemock.model.mock.soap.domain.SoapMockResponseTestBuilder;
import com.castlemock.model.mock.soap.domain.SoapOperation;
import com.castlemock.model.mock.soap.domain.SoapOperationTestBuilder;
import com.castlemock.model.mock.soap.domain.SoapProject;
import com.castlemock.model.mock.soap.domain.SoapProjectTestBuilder;
import com.castlemock.model.mock.soap.domain.SoapResourceTestBuilder;
import com.castlemock.model.mock.soap.domain.SoapResourceType;
import com.castlemock.model.mock.soap.domain.SoapResponse;
import com.castlemock.model.mock.soap.domain.SoapResponseStrategy;
import com.castlemock.model.mock.soap.domain.SoapResponseTestBuilder;
import com.castlemock.model.mock.soap.domain.SoapXPathExpression;
import com.castlemock.service.mock.soap.project.input.IdentifySoapOperationInput;
import com.castlemock.service.mock.soap.project.input.LoadSoapResourceInput;
import com.castlemock.service.mock.soap.project.input.ReadSoapProjectInput;
import com.castlemock.service.mock.soap.project.output.IdentifySoapOperationOutput;
import com.castlemock.service.mock.soap.project.output.LoadSoapResourceOutput;
import com.castlemock.service.mock.soap.project.output.ReadSoapProjectOutput;
import com.castlemock.web.mock.soap.factory.SoapStrategyFactory;
import com.castlemock.web.mock.soap.stategy.SoapStrategy;
import com.castlemock.web.mock.soap.stategy.SoapStrategyResult;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartHttpServletRequest;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.Objects;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.when;

/**
 * @author Karl Dahlgren
 * @since 1.18
 */
class SoapServiceControllerTest {

    private static final String PROJECT_ID = "ProjectId";
    private static final String SOAP_PORT_ID = "SoapPortId";
    private static final String SOAP_OPERATION_ID = "SoapOperationId";
    protected static final String CONTEXT = "/castlemock";
    protected static final String SLASH = "/";
    protected static final String PROJECT = "project";
    protected static final String MOCK = "mock";
    protected static final String SOAP = "soap";
    private static final String APPLICATION_XML = "application/xml";
    private static final String CONTENT_TYPE_HEADER = "Content-type";
    private static final String ACCEPT_HEADER = "Accept";

    private static final String REQUEST_MTOM_BODY = """
            ------=_Part_64_1526053806.1517665317492
            Content-Type: text/xml; charset=UTF-8
            Content-Transfer-Encoding: 8bit
            Content-ID: <test@castlemock.org>

            <soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:cas="http://castlemock.com/">
               <soapenv:Header/>
               <soapenv:Body>
                  <cas:TestService>
                     <Variable1>Input1</Variable1>
                     <Variable2>
                        <Variable1>Input2</Variable1>
                        <Variable2>Input3</Variable2>
                        <files/>
                     </Variable2>
                  </cas:TestService>
               </soapenv:Body>
            </soapenv:Envelope>
            ------=_Part_64_1526053806.1517665317492
            Content-Type: text/plain; charset=us-ascii; name="example"
            Content-ID: <example>
            Content-Disposition: attachment; name="example.txt"; filename="example.txt"

            This is an example
            ------=_Part_24_1742827313.1517654770545--""";

    private static final String RESPONSE_BODY = """
            <soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:web="http://www.castlemock.com/">
               <soapenv:Header/>
               <soapenv:Body>
                  <web:response>
                     <web:value>Value</web:value>
                  </web:response>
               </soapenv:Body>
            </soapenv:Envelope>""";

    private static final String WSDL = """
            <wsdl:definitions>
              <wsdl:service name="Service">
                <wsdl:port name="ServiceHttpPost" binding="tns:ServiceHttpPost">
                  <http:address location="http://www.castlemock.com" />
                </wsdl:port>
              </wsdl:service>
            </wsdl:definitions>""";

    @Test
    public void testMTOM() throws IOException {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final ServletContext servletContext = Mockito.mock(ServletContext.class);
        final SoapStrategyFactory strategyFactory = Mockito.mock(SoapStrategyFactory.class);
        final SoapStrategy strategy = Mockito.mock(SoapStrategy.class);

        // Input
        final HttpServletRequest httpServletRequest = getMockedMultipartHttpServletRequest(REQUEST_MTOM_BODY);
        final SoapOperation soapOperation = SoapOperationTestBuilder.build();
        final IdentifySoapOperationOutput identifySoapOperationOutput = IdentifySoapOperationOutput.builder()
                .projectId(PROJECT_ID)
                .portId(SOAP_PORT_ID)
                .operationId(SOAP_OPERATION_ID)
                .operation(soapOperation)
                .build();
        final SoapResponse soapResponse = SoapResponseTestBuilder.builder()
                .body(RESPONSE_BODY)
                .httpHeaders(List.of(
                        HttpHeader.builder().name(ACCEPT_HEADER).value(APPLICATION_XML).build(),
                        HttpHeader.builder().name(CONTENT_TYPE_HEADER).value(APPLICATION_XML).build()))
                .build();

        when(serviceProcessor.process(any(IdentifySoapOperationInput.class)))
                .thenReturn(identifySoapOperationOutput);
        when(httpServletRequest.getRequestURI()).thenReturn("http://localhost:8080/");
        when(servletContext.getContextPath()).thenReturn(CONTEXT);
        when(strategyFactory.getStrategy(any())).thenReturn(strategy);
        when(strategy.process(any(), any(), any(), any(), any())).thenReturn(SoapStrategyResult.builder()
                .response(soapResponse)
                .build());

        final SoapServiceController controller = new SoapServiceController(serviceProcessor, servletContext , strategyFactory);
        final ResponseEntity<?> responseEntity = controller.postMethod(PROJECT_ID, httpServletRequest);
        Assertions.assertEquals(RESPONSE_BODY, responseEntity.getBody());
        Assertions.assertEquals(HttpStatus.OK, responseEntity.getStatusCode());
        Assertions.assertTrue(responseEntity.getHeaders().containsHeader(CONTENT_TYPE_HEADER));
        Assertions.assertTrue(responseEntity.getHeaders().containsHeader(ACCEPT_HEADER));
        Assertions.assertNotNull(responseEntity.getHeaders());
        Assertions.assertNotNull(responseEntity.getHeaders().get(CONTENT_TYPE_HEADER));
        Assertions.assertNotNull(responseEntity.getHeaders().get(ACCEPT_HEADER));
        Assertions.assertEquals(APPLICATION_XML, Objects.requireNonNull(responseEntity.getHeaders().get(CONTENT_TYPE_HEADER)).getFirst());
        Assertions.assertEquals(APPLICATION_XML, Objects.requireNonNull(responseEntity.getHeaders().get(ACCEPT_HEADER)).getFirst());
    }


    @Test
    public void testNoEnabledMockResponseIsAnsweredWithAFault() throws IOException {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final ServletContext servletContext = Mockito.mock(ServletContext.class);
        final SoapStrategyFactory strategyFactory = Mockito.mock(SoapStrategyFactory.class);
        final SoapStrategy strategy = Mockito.mock(SoapStrategy.class);

        final HttpServletRequest httpServletRequest = getMockedMultipartHttpServletRequest(REQUEST_MTOM_BODY);
        final SoapOperation soapOperation = SoapOperationTestBuilder.builder()
                .name("Get<Product>")
                .build();
        when(serviceProcessor.process(any(IdentifySoapOperationInput.class)))
                .thenReturn(IdentifySoapOperationOutput.builder()
                        .projectId(PROJECT_ID)
                        .portId(SOAP_PORT_ID)
                        .operationId(SOAP_OPERATION_ID)
                        .operation(soapOperation)
                        .build());
        when(httpServletRequest.getRequestURI()).thenReturn("http://localhost:8080/");
        when(servletContext.getContextPath()).thenReturn(CONTEXT);
        when(strategyFactory.getStrategy(any())).thenReturn(strategy);
        // None of the mock responses is enabled
        when(strategy.process(any(), any(), any(), any(), any())).thenReturn(SoapStrategyResult.builder().build());

        final SoapServiceController controller = new SoapServiceController(serviceProcessor, servletContext, strategyFactory);
        final ResponseEntity<?> responseEntity = controller.postMethod(PROJECT_ID, httpServletRequest);

        Assertions.assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, responseEntity.getStatusCode());
        final String body = String.valueOf(responseEntity.getBody());
        Assertions.assertTrue(body.contains("Fault>"), body);
        Assertions.assertTrue(body.contains("No enabled mock response for the operation Get&lt;Product&gt;"), body);
        // Nothing of the request goes back or into the message
        Assertions.assertFalse(body.contains("Input1"), body);
        // The event of the request is still stored
        Mockito.verify(serviceProcessor).processAsync(any(com.castlemock.service.mock.soap.event.input.CreateSoapEventInput.class));
    }

    private static final String CHECKED_WSDL = """
            <wsdl:definitions xmlns:wsdl="http://schemas.xmlsoap.org/wsdl/" xmlns:xs="http://www.w3.org/2001/XMLSchema"
                              targetNamespace="http://castlemock.com/">
              <wsdl:types>
                <xs:schema targetNamespace="http://castlemock.com/">
                  <xs:element name="TestService">
                    <xs:complexType><xs:sequence><xs:element name="Variable1" type="xs:int"/></xs:sequence></xs:complexType>
                  </xs:element>
                </xs:schema>
              </wsdl:types>
            </wsdl:definitions>""";

    private static String checkedRequest(final String value) {
        return "<soapenv:Envelope xmlns:soapenv=\"http://schemas.xmlsoap.org/soap/envelope/\" xmlns:cas=\"http://castlemock.com/\">"
                + "<soapenv:Body><cas:TestService><Variable1>" + value + "</Variable1></cas:TestService></soapenv:Body></soapenv:Envelope>";
    }

    /** The answer and the event of one request to a project with this check, the WSDL above and a mock response that is found */
    private Object[] callChecked(final com.castlemock.web.core.definition.DefinitionChecks.Mode mode, final String value) {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final ServletContext servletContext = Mockito.mock(ServletContext.class);
        final SoapStrategyFactory strategyFactory = Mockito.mock(SoapStrategyFactory.class);
        final SoapStrategy strategy = Mockito.mock(SoapStrategy.class);
        final HttpServletRequest httpServletRequest = getMockedHttpServletRequest(checkedRequest(value));
        when(serviceProcessor.process(any(IdentifySoapOperationInput.class)))
                .thenReturn(IdentifySoapOperationOutput.builder()
                        .projectId(PROJECT_ID)
                        .portId(SOAP_PORT_ID)
                        .operationId(SOAP_OPERATION_ID)
                        .operation(SoapOperationTestBuilder.builder().build())
                        .build());
        when(serviceProcessor.process(any(ReadSoapProjectInput.class)))
                .thenReturn(ReadSoapProjectOutput.builder()
                        .project(com.castlemock.model.mock.soap.domain.SoapProjectTestBuilder.builder()
                                .resources(List.of(com.castlemock.model.mock.soap.domain.SoapResourceTestBuilder.builder()
                                        .type(com.castlemock.model.mock.soap.domain.SoapResourceType.WSDL)
                                        .build()))
                                .build())
                        .build());
        when(serviceProcessor.process(any(LoadSoapResourceInput.class)))
                .thenReturn(LoadSoapResourceOutput.builder().resource(CHECKED_WSDL).build());
        when(servletContext.getContextPath()).thenReturn(CONTEXT);
        when(strategyFactory.getStrategy(any())).thenReturn(strategy);
        when(strategy.process(any(), any(), any(), any(), any())).thenReturn(SoapStrategyResult.builder()
                .response(SoapResponse.builder()
                        .body(RESPONSE_BODY)
                        .httpStatusCode(200)
                        .httpHeaders(List.of())
                        .contentEncodings(List.of())
                        .build())
                .build());

        final com.castlemock.web.core.definition.DefinitionChecks checks = new com.castlemock.web.core.definition.DefinitionChecks();
        checks.set("SOAP", PROJECT_ID, mode);
        final SoapServiceController controller = new SoapServiceController(serviceProcessor, servletContext, strategyFactory);
        controller.setDefinitionChecks(checks);
        controller.setSoapDefinitionCheck(new com.castlemock.web.mock.soap.definition.SoapDefinitionCheck(serviceProcessor));
        final ResponseEntity<?> answer = controller.postMethod(PROJECT_ID, httpServletRequest);
        final org.mockito.ArgumentCaptor<com.castlemock.service.mock.soap.event.input.CreateSoapEventInput> event =
                org.mockito.ArgumentCaptor.forClass(com.castlemock.service.mock.soap.event.input.CreateSoapEventInput.class);
        Mockito.verify(serviceProcessor).processAsync(event.capture());
        return new Object[]{answer, event.getValue().getSoapEvent(), strategy};
    }

    @Test
    public void testACheckThatIsOffChangesNothing() {
        final Object[] call = callChecked(com.castlemock.web.core.definition.DefinitionChecks.Mode.OFF, "not a number");
        Assertions.assertEquals(HttpStatus.OK, ((ResponseEntity<?>) call[0]).getStatusCode());
        Assertions.assertTrue(((com.castlemock.model.mock.soap.domain.SoapEvent) call[1]).getDefinition().isEmpty());
    }

    @Test
    public void testWarnAnswersAsUsualAndTheEventSaysWhatDidNotMatch() {
        final Object[] bad = callChecked(com.castlemock.web.core.definition.DefinitionChecks.Mode.WARN, "not a number");
        Assertions.assertEquals(HttpStatus.OK, ((ResponseEntity<?>) bad[0]).getStatusCode());
        Assertions.assertEquals(RESPONSE_BODY, ((ResponseEntity<?>) bad[0]).getBody());
        final String note = ((com.castlemock.model.mock.soap.domain.SoapEvent) bad[1]).getDefinition().orElse("");
        Assertions.assertTrue(note.contains("not a number"), note);

        final Object[] good = callChecked(com.castlemock.web.core.definition.DefinitionChecks.Mode.WARN, "7");
        Assertions.assertTrue(((com.castlemock.model.mock.soap.domain.SoapEvent) good[1]).getDefinition().isEmpty());
    }

    @Test
    public void testRefuseAnswersWithAFaultOfTheCallerAndAsksNoMockResponse() {
        final Object[] bad = callChecked(com.castlemock.web.core.definition.DefinitionChecks.Mode.REFUSE, "not a number");
        final ResponseEntity<?> answer = (ResponseEntity<?>) bad[0];
        Assertions.assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, answer.getStatusCode());
        final String body = String.valueOf(answer.getBody());
        Assertions.assertTrue(body.contains("<faultcode>soapenv:Client</faultcode>"), body);
        Assertions.assertTrue(body.contains("The request does not match the WSDL of the mock"), body);
        final com.castlemock.model.mock.soap.domain.SoapEvent event = (com.castlemock.model.mock.soap.domain.SoapEvent) bad[1];
        Assertions.assertTrue(event.getDefinition().isPresent());
        Assertions.assertEquals(500, event.getResponse().orElseThrow().getHttpStatusCode().intValue());
        Mockito.verify((SoapStrategy) bad[2], Mockito.never()).process(any(), any(), any(), any(), any());

        final Object[] good = callChecked(com.castlemock.web.core.definition.DefinitionChecks.Mode.REFUSE, "7");
        Assertions.assertEquals(HttpStatus.OK, ((ResponseEntity<?>) good[0]).getStatusCode());
    }

    @Test
    public void testFaultInTheVersionOfTheRequest() {
        final ResponseEntity<String> soap11 = AbstractSoapServiceController.fault(
                com.castlemock.model.mock.soap.domain.SoapVersion.SOAP11, "a & b");
        Assertions.assertTrue(soap11.getBody().contains("http://schemas.xmlsoap.org/soap/envelope/"));
        Assertions.assertTrue(soap11.getBody().contains("<faultstring>a &amp; b</faultstring>"));
        Assertions.assertTrue(String.valueOf(soap11.getHeaders().getFirst(CONTENT_TYPE_HEADER)).startsWith("text/xml"));

        final ResponseEntity<String> soap12 = AbstractSoapServiceController.fault(
                com.castlemock.model.mock.soap.domain.SoapVersion.SOAP12, "a & b");
        Assertions.assertTrue(soap12.getBody().contains("http://www.w3.org/2003/05/soap-envelope"));
        Assertions.assertTrue(soap12.getBody().contains("<env:Text xml:lang=\"en\">a &amp; b</env:Text>"));
        Assertions.assertTrue(String.valueOf(soap12.getHeaders().getFirst(CONTENT_TYPE_HEADER)).startsWith("application/soap+xml"));
        Assertions.assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, soap12.getStatusCode());
    }

    @Test
    public void testMTOMWithXPath() throws IOException {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final ServletContext servletContext = Mockito.mock(ServletContext.class);
        final SoapStrategyFactory strategyFactory = Mockito.mock(SoapStrategyFactory.class);
        final SoapStrategy strategy = Mockito.mock(SoapStrategy.class);

        // Input
        final HttpServletRequest httpServletRequest = getMockedMultipartHttpServletRequest(REQUEST_MTOM_BODY);
        

        final SoapXPathExpression xPathExpression = SoapXPathExpression.builder()
                .expression("//TestService/Variable1[text()='Input1']")
                .build();

        final SoapOperation soapOperation = SoapOperationTestBuilder
                .builder()
                .responseStrategy(SoapResponseStrategy.XPATH_INPUT)
                .mockResponses(List.of(SoapMockResponseTestBuilder
                        .builder()
                        .body(RESPONSE_BODY)
                        .xpathExpressions(List.of(xPathExpression))
                        .usingExpressions(false)
                        .httpHeaders(List.of(
                                HttpHeader.builder()
                                        .name(CONTENT_TYPE_HEADER)
                                        .value(APPLICATION_XML)
                                        .build(),
                                HttpHeader.builder()
                                        .name(ACCEPT_HEADER)
                                        .value(APPLICATION_XML)
                                        .build()))
                        .build()))
                .build();

        final IdentifySoapOperationOutput identifySoapOperationOutput = IdentifySoapOperationOutput.builder()
                .projectId(PROJECT_ID)
                .portId(SOAP_PORT_ID)
                .operationId(SOAP_OPERATION_ID)
                .operation(soapOperation)
                .build();

        final SoapResponse soapResponse = SoapResponseTestBuilder.builder()
                .body(RESPONSE_BODY)
                .httpHeaders(List.of(
                        HttpHeader.builder().name(ACCEPT_HEADER).value(APPLICATION_XML).build(),
                        HttpHeader.builder().name(CONTENT_TYPE_HEADER).value(APPLICATION_XML).build()))
                .build();

        when(serviceProcessor.process(any(IdentifySoapOperationInput.class))).thenReturn(identifySoapOperationOutput);
        when(httpServletRequest.getRequestURI()).thenReturn(CONTEXT + SLASH + MOCK + SLASH + SOAP + SLASH + PROJECT +
                SLASH + PROJECT_ID + SLASH + SOAP_PORT_ID);
        when(servletContext.getContextPath()).thenReturn(CONTEXT);
        when(strategyFactory.getStrategy(any())).thenReturn(strategy);
        when(strategy.process(any(), any(), any(), any(), any())).thenReturn(SoapStrategyResult.builder()
                .response(soapResponse)
                .build());


        final SoapServiceController controller = new SoapServiceController(serviceProcessor, servletContext , strategyFactory);
        final ResponseEntity<?> responseEntity = controller.postMethod(PROJECT_ID, httpServletRequest);
        Assertions.assertEquals(RESPONSE_BODY, responseEntity.getBody());
        Assertions.assertEquals(HttpStatus.OK, responseEntity.getStatusCode());
        Assertions.assertTrue(responseEntity.getHeaders().containsHeader(CONTENT_TYPE_HEADER));
        Assertions.assertTrue(responseEntity.getHeaders().containsHeader(ACCEPT_HEADER));
        Assertions.assertNotNull(responseEntity.getHeaders());
        Assertions.assertNotNull(responseEntity.getHeaders().get(CONTENT_TYPE_HEADER));
        Assertions.assertNotNull(responseEntity.getHeaders().get(ACCEPT_HEADER));
        Assertions.assertEquals(APPLICATION_XML, Objects.requireNonNull(responseEntity.getHeaders().get(CONTENT_TYPE_HEADER)).getFirst());
        Assertions.assertEquals(APPLICATION_XML, Objects.requireNonNull(responseEntity.getHeaders().get(ACCEPT_HEADER)).getFirst());
    }

    @Test
    public void testGetWsdl() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final ServletContext servletContext = Mockito.mock(ServletContext.class);
        final SoapStrategyFactory strategyFactory = Mockito.mock(SoapStrategyFactory.class);
        final SoapStrategy strategy = Mockito.mock(SoapStrategy.class);

        final HttpServletRequest httpServletRequest = getMockedHttpServletRequest("");
        final SoapResponse soapResponse = SoapResponseTestBuilder.build();

        when(httpServletRequest.getParameterNames()).thenReturn(Collections.enumeration(Collections.singletonList("wsdl")));
        when(httpServletRequest.getRequestURL()).thenReturn(new StringBuffer("http://localhost:8080" + CONTEXT + SLASH + MOCK + SLASH + SOAP +
                SLASH + PROJECT + SLASH + PROJECT_ID + SLASH + SOAP_PORT_ID));
        when(servletContext.getContextPath()).thenReturn(CONTEXT);
        when(strategyFactory.getStrategy(any())).thenReturn(strategy);
        when(strategy.process(any(), any(), any(), any(), any())).thenReturn(SoapStrategyResult.builder()
                .response(soapResponse)
                .build());

        final SoapProject soapProject = SoapProjectTestBuilder.builder()
                .resources(List.of(SoapResourceTestBuilder.builder()
                    .type(SoapResourceType.WSDL)
                    .build()))
                .build();
        final ReadSoapProjectOutput readSoapProjectOutput = ReadSoapProjectOutput.builder()
                .project(soapProject)
                .build();

        final LoadSoapResourceOutput loadSoapResourceOutput = LoadSoapResourceOutput.builder()
                .resource(WSDL)
                .build();

        when(serviceProcessor.process(isA(ReadSoapProjectInput.class)))
                .thenReturn(readSoapProjectOutput);
        when(serviceProcessor.process(isA(LoadSoapResourceInput.class)))
                .thenReturn(loadSoapResourceOutput);

        final SoapServiceController controller = new SoapServiceController(serviceProcessor, servletContext , strategyFactory);
        final ResponseEntity<?> responseEntity = controller.getMethod(PROJECT_ID, httpServletRequest);
        Assertions.assertEquals(WSDL, responseEntity.getBody());
        Assertions.assertEquals(HttpStatus.OK, responseEntity.getStatusCode());
    }

    @Test
    public void testPostNotSoap() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final ServletContext servletContext = Mockito.mock(ServletContext.class);
        final SoapStrategyFactory strategyFactory = Mockito.mock(SoapStrategyFactory.class);
        when(servletContext.getContextPath()).thenReturn(CONTEXT);
        final SoapServiceController controller = new SoapServiceController(serviceProcessor, servletContext, strategyFactory);

        final String emptyBody = "<soapenv:Envelope xmlns:soapenv=\"http://schemas.xmlsoap.org/soap/envelope/\"><soapenv:Body></soapenv:Body></soapenv:Envelope>";
        final ResponseEntity<?> empty = controller.postMethod(PROJECT_ID, getMockedHttpServletRequest(emptyBody));
        Assertions.assertEquals(HttpStatus.BAD_REQUEST, empty.getStatusCode());
        Assertions.assertTrue(String.valueOf(empty.getBody()).contains("the SOAP body has no element that names the operation"));

        final ResponseEntity<?> notXml = controller.postMethod(PROJECT_ID, getMockedHttpServletRequest("hello"));
        Assertions.assertEquals(HttpStatus.BAD_REQUEST, notXml.getStatusCode());
        Assertions.assertTrue(String.valueOf(notXml.getBody()).contains("the body is not XML"));

        final ResponseEntity<?> noBody = controller.postMethod(PROJECT_ID, getMockedHttpServletRequest(
                "<soapenv:Envelope xmlns:soapenv=\"http://schemas.xmlsoap.org/soap/envelope/\"><soapenv:Header/></soapenv:Envelope>"));
        Assertions.assertEquals(HttpStatus.BAD_REQUEST, noBody.getStatusCode());
        Assertions.assertTrue(String.valueOf(noBody.getBody()).contains("the envelope has no SOAP body"));
        Mockito.verifyNoInteractions(serviceProcessor);
    }

    @Test
    public void testGetWithoutWsdl() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final ServletContext servletContext = Mockito.mock(ServletContext.class);
        final SoapStrategyFactory strategyFactory = Mockito.mock(SoapStrategyFactory.class);
        final HttpServletRequest httpServletRequest = Mockito.mock(HttpServletRequest.class);
        final String address = "http://localhost:8080" + CONTEXT + SLASH + MOCK + SLASH + SOAP +
                SLASH + PROJECT + SLASH + PROJECT_ID + SLASH + SOAP_PORT_ID;
        when(httpServletRequest.getParameterNames()).thenReturn(Collections.emptyEnumeration());
        when(servletContext.getContextPath()).thenReturn(CONTEXT);
        when(httpServletRequest.getRequestURL()).thenReturn(new StringBuffer(address));

        final SoapServiceController controller = new SoapServiceController(serviceProcessor, servletContext, strategyFactory);
        final ResponseEntity<?> responseEntity = controller.getWildcardMethod(PROJECT_ID, httpServletRequest);

        Assertions.assertEquals(HttpStatus.METHOD_NOT_ALLOWED, responseEntity.getStatusCode());
        Assertions.assertEquals(List.of("POST"), responseEntity.getHeaders().get("Allow"));
        Assertions.assertTrue(String.valueOf(responseEntity.getBody()).contains(address + "?wsdl"));
        Mockito.verifyNoInteractions(serviceProcessor);
    }

    @Test
    public void testGetWsdlWildcard() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final ServletContext servletContext = Mockito.mock(ServletContext.class);
        final SoapStrategyFactory strategyFactory = Mockito.mock(SoapStrategyFactory.class);
        final SoapStrategy strategy = Mockito.mock(SoapStrategy.class);

        final HttpServletRequest httpServletRequest = getMockedHttpServletRequest("");
        final SoapResponse soapResponse = SoapResponseTestBuilder.build();

        when(httpServletRequest.getParameterNames()).thenReturn(Collections.enumeration(Collections.singletonList("wsdl")));
        when(httpServletRequest.getRequestURL()).thenReturn(new StringBuffer("http://localhost:8080" + CONTEXT + SLASH + MOCK + SLASH + SOAP +
                SLASH + PROJECT + SLASH + PROJECT_ID + SLASH + SOAP_PORT_ID));
        when(servletContext.getContextPath()).thenReturn(CONTEXT);
        when(strategyFactory.getStrategy(any())).thenReturn(strategy);
        when(strategy.process(any(), any(), any(), any(), any())).thenReturn(SoapStrategyResult.builder()
                .response(soapResponse)
                .build());

        final SoapProject soapProject = SoapProjectTestBuilder.builder()
                .resources(List.of(SoapResourceTestBuilder.builder()
                        .type(SoapResourceType.WSDL)
                        .build()))
                .build();
        final ReadSoapProjectOutput readSoapProjectOutput = ReadSoapProjectOutput.builder()
                .project(soapProject)
                .build();

        final LoadSoapResourceOutput loadSoapResourceOutput = LoadSoapResourceOutput.builder()
                .resource(WSDL)
                .build();

        when(serviceProcessor.process(isA(ReadSoapProjectInput.class))).thenReturn(readSoapProjectOutput);
        when(serviceProcessor.process(isA(LoadSoapResourceInput.class))).thenReturn(loadSoapResourceOutput);
        when(servletContext.getContextPath()).thenReturn(CONTEXT);

        final SoapServiceController controller = new SoapServiceController(serviceProcessor, servletContext , strategyFactory);
        final ResponseEntity<?> responseEntity = controller.getWildcardMethod(PROJECT_ID, httpServletRequest);
        Assertions.assertEquals(WSDL, responseEntity.getBody());
        Assertions.assertEquals(HttpStatus.OK, responseEntity.getStatusCode());
    }


    @SuppressWarnings("unchecked")
    private HttpServletRequest getMockedHttpServletRequest(final String body) {
        final HttpServletRequest httpServletRequest = Mockito.mock(HttpServletRequest.class);
        final HttpServletRequest httpServletRequestWrapper = new HttpServletRequestTest(httpServletRequest, body);
        when(httpServletRequest.getRequestURI()).thenReturn(CONTEXT + SLASH + MOCK + SLASH + SOAP + SLASH + PROJECT +
                SLASH + PROJECT_ID + SLASH + SOAP_PORT_ID);

        when(httpServletRequest.getContentType()).thenReturn(APPLICATION_XML);

        Enumeration<String> parameterName = Mockito.mock(Enumeration.class);
        Enumeration<String> headerNames = Collections.enumeration(Arrays.asList(CONTENT_TYPE_HEADER, ACCEPT_HEADER));
        when(httpServletRequest.getParameterNames()).thenReturn(parameterName);
        when(httpServletRequest.getHeaderNames()).thenReturn(headerNames);
        when(httpServletRequest.getHeader(CONTENT_TYPE_HEADER)).thenReturn(APPLICATION_XML);
        when(httpServletRequest.getHeader(ACCEPT_HEADER)).thenReturn(APPLICATION_XML);
        when(httpServletRequest.getMethod()).thenReturn("POST");

        return httpServletRequestWrapper;

    }

    @SuppressWarnings("unchecked")
    private MultipartHttpServletRequest getMockedMultipartHttpServletRequest(final String body) throws IOException {
        final HttpServletRequest httpServletRequest = Mockito.mock(HttpServletRequest.class);
        final HttpServletRequest httpServletRequestWrapper = new HttpServletRequestTest(httpServletRequest, body);
        final MultipartHttpServletRequest multipartHttpServletRequest = Mockito.mock(MultipartHttpServletRequest.class);

        when(multipartHttpServletRequest.getRequestURI()).thenReturn(CONTEXT + SLASH + MOCK + SLASH + SOAP + SLASH + PROJECT +
                SLASH + PROJECT_ID + SLASH + SOAP_PORT_ID);

        String contextType = "multipart/related; type=\"text/xml\"; start=\"<test@castlemock.org>\"; boundary=\"----=_Part_64_1526053806.1517665317492\"";
        when(multipartHttpServletRequest.getContentType()).thenReturn(contextType);

        when(multipartHttpServletRequest.getReader()).thenReturn(httpServletRequestWrapper.getReader());
        Enumeration<String> parameterName = Mockito.mock(Enumeration.class);
        Enumeration<String> headerNames = Collections.enumeration(Arrays.asList(CONTENT_TYPE_HEADER, ACCEPT_HEADER));
        when(multipartHttpServletRequest.getParameterNames()).thenReturn(parameterName);
        when(multipartHttpServletRequest.getHeaderNames()).thenReturn(headerNames);
        when(multipartHttpServletRequest.getHeader(CONTENT_TYPE_HEADER)).thenReturn(contextType);
        when(multipartHttpServletRequest.getHeader(ACCEPT_HEADER)).thenReturn(APPLICATION_XML);
        when(multipartHttpServletRequest.getMethod()).thenReturn("POST");


        return multipartHttpServletRequest;
    }

    private static class HttpServletRequestTest extends HttpServletRequestWrapper {

        private final byte[] bytes;

        /**
         * Constructs a request object wrapping the given request.
         *
         * @param request The request to wrap
         * @throws IllegalArgumentException if the request is null
         */
        HttpServletRequestTest(final HttpServletRequest request, final String body) {
            super(request);
            this.bytes = body.getBytes();
        }

        @Override
        public ServletInputStream getInputStream() {

            final ByteArrayInputStream byteArrayInputStream = new ByteArrayInputStream(bytes);

            return new ServletInputStream() {

                @Override
                public boolean isFinished() {
                    return true;
                }

                @Override
                public boolean isReady() {
                    return true;
                }

                @Override
                public void setReadListener(ReadListener listener) {
                    // Not implemented
                }

                @Override
                public int read() {
                    return byteArrayInputStream.read();
                }
            };
        }

        @Override
        public BufferedReader getReader() {
            return new BufferedReader(new InputStreamReader(this.getInputStream()));
        }
    }
}
