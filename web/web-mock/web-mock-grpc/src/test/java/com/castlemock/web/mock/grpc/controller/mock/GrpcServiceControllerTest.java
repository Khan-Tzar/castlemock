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

package com.castlemock.web.mock.grpc.controller.mock;

import com.castlemock.model.core.ServiceProcessor;
import com.castlemock.model.core.http.HttpHeader;
import com.castlemock.model.mock.grpc.domain.GrpcMockResponseTestBuilder;
import com.castlemock.model.mock.grpc.domain.GrpcMethod;
import com.castlemock.model.mock.grpc.domain.GrpcMethodTestBuilder;
import com.castlemock.model.mock.grpc.domain.GrpcProject;
import com.castlemock.model.mock.grpc.domain.GrpcProjectTestBuilder;
import com.castlemock.model.mock.grpc.domain.GrpcProtoFileTestBuilder;
import com.castlemock.model.mock.grpc.domain.GrpcProtoFileType;
import com.castlemock.model.mock.grpc.domain.GrpcResponse;
import com.castlemock.model.mock.grpc.domain.GrpcResponseStrategy;
import com.castlemock.model.mock.grpc.domain.GrpcResponseTestBuilder;
import com.castlemock.model.mock.grpc.domain.GrpcJsonPathExpression;
import com.castlemock.service.mock.grpc.project.input.IdentifyGrpcMethodInput;
import com.castlemock.service.mock.grpc.project.input.LoadGrpcProtoFileInput;
import com.castlemock.service.mock.grpc.project.input.ReadGrpcProjectInput;
import com.castlemock.service.mock.grpc.project.output.IdentifyGrpcMethodOutput;
import com.castlemock.service.mock.grpc.project.output.LoadGrpcProtoFileOutput;
import com.castlemock.service.mock.grpc.project.output.ReadGrpcProjectOutput;
import com.castlemock.web.mock.grpc.factory.GrpcStrategyFactory;
import com.castlemock.web.mock.grpc.stategy.GrpcStrategy;
import com.castlemock.web.mock.grpc.stategy.GrpcStrategyResult;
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
class GrpcServiceControllerTest {

    private static final String PROJECT_ID = "ProjectId";
    private static final String GRPC_PORT_ID = "GrpcProtoServiceId";
    private static final String GRPC_OPERATION_ID = "GrpcMethodId";
    protected static final String CONTEXT = "/castlemock";
    protected static final String SLASH = "/";
    protected static final String PROJECT = "project";
    protected static final String MOCK = "mock";
    protected static final String GRPC = "grpc";
    private static final String APPLICATION_XML = "application/xml";
    private static final String CONTENT_TYPE_HEADER = "Content-type";
    private static final String ACCEPT_HEADER = "Accept";

    private static final String REQUEST_MTOM_BODY = """
            ------=_Part_64_1526053806.1517665317492
            Content-Type: text/xml; charset=UTF-8
            Content-Transfer-Encoding: 8bit
            Content-ID: <test@castlemock.org>

            <grpcenv:Envelope xmlns:grpcenv="http://schemas.xmlgrpc.org/grpc/envelope/" xmlns:cas="http://castlemock.com/">
               <grpcenv:Header/>
               <grpcenv:Body>
                  <cas:TestService>
                     <Variable1>Input1</Variable1>
                     <Variable2>
                        <Variable1>Input2</Variable1>
                        <Variable2>Input3</Variable2>
                        <files/>
                     </Variable2>
                  </cas:TestService>
               </grpcenv:Body>
            </grpcenv:Envelope>
            ------=_Part_64_1526053806.1517665317492
            Content-Type: text/plain; charset=us-ascii; name="example"
            Content-ID: <example>
            Content-Disposition: attachment; name="example.txt"; filename="example.txt"

            This is an example
            ------=_Part_24_1742827313.1517654770545--""";

    private static final String RESPONSE_BODY = """
            <grpcenv:Envelope xmlns:grpcenv="http://schemas.xmlgrpc.org/grpc/envelope/" xmlns:web="http://www.castlemock.com/">
               <grpcenv:Header/>
               <grpcenv:Body>
                  <web:response>
                     <web:value>Value</web:value>
                  </web:response>
               </grpcenv:Body>
            </grpcenv:Envelope>""";

    private static final String WSDL = """
            <wsdl:definitions>
              <wsdl:service name="Service">
                <wsdl:protoService name="ServiceHttpPost" binding="tns:ServiceHttpPost">
                  <http:address location="http://www.castlemock.com" />
                </wsdl:protoService>
              </wsdl:service>
            </wsdl:definitions>""";

    @Test
    public void testMTOM() throws IOException {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final ServletContext servletContext = Mockito.mock(ServletContext.class);
        final GrpcStrategyFactory strategyFactory = Mockito.mock(GrpcStrategyFactory.class);
        final GrpcStrategy strategy = Mockito.mock(GrpcStrategy.class);

        // Input
        final HttpServletRequest httpServletRequest = getMockedMultipartHttpServletRequest(REQUEST_MTOM_BODY);
        final GrpcMethod grpcMethod = GrpcMethodTestBuilder.build();
        final IdentifyGrpcMethodOutput identifyGrpcMethodOutput = IdentifyGrpcMethodOutput.builder()
                .projectId(PROJECT_ID)
                .protoServiceId(GRPC_PORT_ID)
                .methodId(GRPC_OPERATION_ID)
                .method(grpcMethod)
                .build();
        final GrpcResponse grpcResponse = GrpcResponseTestBuilder.builder()
                .body(RESPONSE_BODY)
                .httpHeaders(List.of(
                        HttpHeader.builder().name(ACCEPT_HEADER).value(APPLICATION_XML).build(),
                        HttpHeader.builder().name(CONTENT_TYPE_HEADER).value(APPLICATION_XML).build()))
                .build();

        when(serviceProcessor.process(any(IdentifyGrpcMethodInput.class)))
                .thenReturn(identifyGrpcMethodOutput);
        when(httpServletRequest.getRequestURI()).thenReturn("http://localhost:8080/");
        when(servletContext.getContextPath()).thenReturn(CONTEXT);
        when(strategyFactory.getStrategy(any())).thenReturn(strategy);
        when(strategy.process(any(), any(), any(), any(), any())).thenReturn(GrpcStrategyResult.builder()
                .response(grpcResponse)
                .build());

        final GrpcServiceController controller = new GrpcServiceController(serviceProcessor, servletContext , strategyFactory);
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
        final GrpcStrategyFactory strategyFactory = Mockito.mock(GrpcStrategyFactory.class);
        final GrpcStrategy strategy = Mockito.mock(GrpcStrategy.class);

        final HttpServletRequest httpServletRequest = getMockedMultipartHttpServletRequest(REQUEST_MTOM_BODY);
        final GrpcMethod grpcMethod = GrpcMethodTestBuilder.builder()
                .name("Get<Product>")
                .build();
        when(serviceProcessor.process(any(IdentifyGrpcMethodInput.class)))
                .thenReturn(IdentifyGrpcMethodOutput.builder()
                        .projectId(PROJECT_ID)
                        .protoServiceId(GRPC_PORT_ID)
                        .methodId(GRPC_OPERATION_ID)
                        .method(grpcMethod)
                        .build());
        when(httpServletRequest.getRequestURI()).thenReturn("http://localhost:8080/");
        when(servletContext.getContextPath()).thenReturn(CONTEXT);
        when(strategyFactory.getStrategy(any())).thenReturn(strategy);
        // None of the mock responses is enabled
        when(strategy.process(any(), any(), any(), any(), any())).thenReturn(GrpcStrategyResult.builder().build());

        final GrpcServiceController controller = new GrpcServiceController(serviceProcessor, servletContext, strategyFactory);
        final ResponseEntity<?> responseEntity = controller.postMethod(PROJECT_ID, httpServletRequest);

        Assertions.assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, responseEntity.getStatusCode());
        final String body = String.valueOf(responseEntity.getBody());
        Assertions.assertTrue(body.contains("Fault>"), body);
        Assertions.assertTrue(body.contains("No enabled mock response for the method Get&lt;Product&gt;"), body);
        // Nothing of the request goes back or into the message
        Assertions.assertFalse(body.contains("Input1"), body);
        // The event of the request is still stored
        Mockito.verify(serviceProcessor).processAsync(any(com.castlemock.service.mock.grpc.event.input.CreateGrpcEventInput.class));
    }

    private static final String CHECKED_WSDL = """
            <wsdl:definitions xmlns:wsdl="http://schemas.xmlgrpc.org/wsdl/" xmlns:xs="http://www.w3.org/2001/XMLSchema"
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
        return "<grpcenv:Envelope xmlns:grpcenv=\"http://schemas.xmlgrpc.org/grpc/envelope/\" xmlns:cas=\"http://castlemock.com/\">"
                + "<grpcenv:Body><cas:TestService><Variable1>" + value + "</Variable1></cas:TestService></grpcenv:Body></grpcenv:Envelope>";
    }

    /** The answer and the event of one request to a project with this check, the WSDL above and a mock response that is found */
    private Object[] callChecked(final com.castlemock.web.core.definition.DefinitionChecks.Mode mode, final String value) {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final ServletContext servletContext = Mockito.mock(ServletContext.class);
        final GrpcStrategyFactory strategyFactory = Mockito.mock(GrpcStrategyFactory.class);
        final GrpcStrategy strategy = Mockito.mock(GrpcStrategy.class);
        final HttpServletRequest httpServletRequest = getMockedHttpServletRequest(checkedRequest(value));
        when(serviceProcessor.process(any(IdentifyGrpcMethodInput.class)))
                .thenReturn(IdentifyGrpcMethodOutput.builder()
                        .projectId(PROJECT_ID)
                        .protoServiceId(GRPC_PORT_ID)
                        .methodId(GRPC_OPERATION_ID)
                        .method(GrpcMethodTestBuilder.builder().build())
                        .build());
        when(serviceProcessor.process(any(ReadGrpcProjectInput.class)))
                .thenReturn(ReadGrpcProjectOutput.builder()
                        .project(com.castlemock.model.mock.grpc.domain.GrpcProjectTestBuilder.builder()
                                .resources(List.of(com.castlemock.model.mock.grpc.domain.GrpcProtoFileTestBuilder.builder()
                                        .type(com.castlemock.model.mock.grpc.domain.GrpcProtoFileType.WSDL)
                                        .build()))
                                .build())
                        .build());
        when(serviceProcessor.process(any(LoadGrpcProtoFileInput.class)))
                .thenReturn(LoadGrpcProtoFileOutput.builder().resource(CHECKED_WSDL).build());
        when(servletContext.getContextPath()).thenReturn(CONTEXT);
        when(strategyFactory.getStrategy(any())).thenReturn(strategy);
        when(strategy.process(any(), any(), any(), any(), any())).thenReturn(GrpcStrategyResult.builder()
                .response(GrpcResponse.builder()
                        .body(RESPONSE_BODY)
                        .statusCode(200)
                        .httpHeaders(List.of())
                        .contentEncodings(List.of())
                        .build())
                .build());

        final com.castlemock.web.core.definition.DefinitionChecks checks = new com.castlemock.web.core.definition.DefinitionChecks();
        checks.set("GRPC", PROJECT_ID, mode);
        final GrpcServiceController controller = new GrpcServiceController(serviceProcessor, servletContext, strategyFactory);
        controller.setDefinitionChecks(checks);
        controller.setGrpcDefinitionCheck(new com.castlemock.web.mock.grpc.definition.GrpcDefinitionCheck(serviceProcessor));
        final ResponseEntity<?> answer = controller.postMethod(PROJECT_ID, httpServletRequest);
        final org.mockito.ArgumentCaptor<com.castlemock.service.mock.grpc.event.input.CreateGrpcEventInput> event =
                org.mockito.ArgumentCaptor.forClass(com.castlemock.service.mock.grpc.event.input.CreateGrpcEventInput.class);
        Mockito.verify(serviceProcessor).processAsync(event.capture());
        return new Object[]{answer, event.getValue().getGrpcEvent(), strategy};
    }

    @Test
    public void testACheckThatIsOffChangesNothing() {
        final Object[] call = callChecked(com.castlemock.web.core.definition.DefinitionChecks.Mode.OFF, "not a number");
        Assertions.assertEquals(HttpStatus.OK, ((ResponseEntity<?>) call[0]).getStatusCode());
        Assertions.assertTrue(((com.castlemock.model.mock.grpc.domain.GrpcEvent) call[1]).getDefinition().isEmpty());
    }

    @Test
    public void testWarnAnswersAsUsualAndTheEventSaysWhatDidNotMatch() {
        final Object[] bad = callChecked(com.castlemock.web.core.definition.DefinitionChecks.Mode.WARN, "not a number");
        Assertions.assertEquals(HttpStatus.OK, ((ResponseEntity<?>) bad[0]).getStatusCode());
        Assertions.assertEquals(RESPONSE_BODY, ((ResponseEntity<?>) bad[0]).getBody());
        final String note = ((com.castlemock.model.mock.grpc.domain.GrpcEvent) bad[1]).getDefinition().orElse("");
        Assertions.assertTrue(note.contains("not a number"), note);

        final Object[] good = callChecked(com.castlemock.web.core.definition.DefinitionChecks.Mode.WARN, "7");
        Assertions.assertTrue(((com.castlemock.model.mock.grpc.domain.GrpcEvent) good[1]).getDefinition().isEmpty());
    }

    @Test
    public void testRefuseAnswersWithAFaultOfTheCallerAndAsksNoMockResponse() {
        final Object[] bad = callChecked(com.castlemock.web.core.definition.DefinitionChecks.Mode.REFUSE, "not a number");
        final ResponseEntity<?> answer = (ResponseEntity<?>) bad[0];
        Assertions.assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, answer.getStatusCode());
        final String body = String.valueOf(answer.getBody());
        Assertions.assertTrue(body.contains("<faultcode>grpcenv:Client</faultcode>"), body);
        Assertions.assertTrue(body.contains("The request does not match the WSDL of the mock"), body);
        final com.castlemock.model.mock.grpc.domain.GrpcEvent event = (com.castlemock.model.mock.grpc.domain.GrpcEvent) bad[1];
        Assertions.assertTrue(event.getDefinition().isPresent());
        Assertions.assertEquals(500, event.getResponse().orElseThrow().getStatusCode().intValue());
        Mockito.verify((GrpcStrategy) bad[2], Mockito.never()).process(any(), any(), any(), any(), any());

        final Object[] good = callChecked(com.castlemock.web.core.definition.DefinitionChecks.Mode.REFUSE, "7");
        Assertions.assertEquals(HttpStatus.OK, ((ResponseEntity<?>) good[0]).getStatusCode());
    }

    @Test
    public void testFaultInTheVersionOfTheRequest() {
        final ResponseEntity<String> grpc11 = AbstractGrpcServiceController.fault(
                com.castlemock.model.mock.grpc.domain.GrpcVersion.GRPC11, "a & b");
        Assertions.assertTrue(grpc11.getBody().contains("http://schemas.xmlgrpc.org/grpc/envelope/"));
        Assertions.assertTrue(grpc11.getBody().contains("<faultstring>a &amp; b</faultstring>"));
        Assertions.assertTrue(String.valueOf(grpc11.getHeaders().getFirst(CONTENT_TYPE_HEADER)).startsWith("text/xml"));

        final ResponseEntity<String> grpc12 = AbstractGrpcServiceController.fault(
                com.castlemock.model.mock.grpc.domain.GrpcVersion.GRPC12, "a & b");
        Assertions.assertTrue(grpc12.getBody().contains("http://www.w3.org/2003/05/grpc-envelope"));
        Assertions.assertTrue(grpc12.getBody().contains("<env:Text xml:lang=\"en\">a &amp; b</env:Text>"));
        Assertions.assertTrue(String.valueOf(grpc12.getHeaders().getFirst(CONTENT_TYPE_HEADER)).startsWith("application/grpc+xml"));
        Assertions.assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, grpc12.getStatusCode());
    }

    @Test
    public void testMTOMWithXPath() throws IOException {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final ServletContext servletContext = Mockito.mock(ServletContext.class);
        final GrpcStrategyFactory strategyFactory = Mockito.mock(GrpcStrategyFactory.class);
        final GrpcStrategy strategy = Mockito.mock(GrpcStrategy.class);

        // Input
        final HttpServletRequest httpServletRequest = getMockedMultipartHttpServletRequest(REQUEST_MTOM_BODY);
        

        final GrpcJsonPathExpression xPathExpression = GrpcJsonPathExpression.builder()
                .expression("//TestService/Variable1[text()='Input1']")
                .build();

        final GrpcMethod grpcMethod = GrpcMethodTestBuilder
                .builder()
                .responseStrategy(GrpcResponseStrategy.JSON_PATH)
                .mockResponses(List.of(GrpcMockResponseTestBuilder
                        .builder()
                        .body(RESPONSE_BODY)
                        .jsonPathExpressions(List.of(xPathExpression))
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

        final IdentifyGrpcMethodOutput identifyGrpcMethodOutput = IdentifyGrpcMethodOutput.builder()
                .projectId(PROJECT_ID)
                .protoServiceId(GRPC_PORT_ID)
                .methodId(GRPC_OPERATION_ID)
                .method(grpcMethod)
                .build();

        final GrpcResponse grpcResponse = GrpcResponseTestBuilder.builder()
                .body(RESPONSE_BODY)
                .httpHeaders(List.of(
                        HttpHeader.builder().name(ACCEPT_HEADER).value(APPLICATION_XML).build(),
                        HttpHeader.builder().name(CONTENT_TYPE_HEADER).value(APPLICATION_XML).build()))
                .build();

        when(serviceProcessor.process(any(IdentifyGrpcMethodInput.class))).thenReturn(identifyGrpcMethodOutput);
        when(httpServletRequest.getRequestURI()).thenReturn(CONTEXT + SLASH + MOCK + SLASH + GRPC + SLASH + PROJECT +
                SLASH + PROJECT_ID + SLASH + GRPC_PORT_ID);
        when(servletContext.getContextPath()).thenReturn(CONTEXT);
        when(strategyFactory.getStrategy(any())).thenReturn(strategy);
        when(strategy.process(any(), any(), any(), any(), any())).thenReturn(GrpcStrategyResult.builder()
                .response(grpcResponse)
                .build());


        final GrpcServiceController controller = new GrpcServiceController(serviceProcessor, servletContext , strategyFactory);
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
        final GrpcStrategyFactory strategyFactory = Mockito.mock(GrpcStrategyFactory.class);
        final GrpcStrategy strategy = Mockito.mock(GrpcStrategy.class);

        final HttpServletRequest httpServletRequest = getMockedHttpServletRequest("");
        final GrpcResponse grpcResponse = GrpcResponseTestBuilder.build();

        when(httpServletRequest.getParameterNames()).thenReturn(Collections.enumeration(Collections.singletonList("wsdl")));
        when(httpServletRequest.getRequestURL()).thenReturn(new StringBuffer("http://localhost:8080" + CONTEXT + SLASH + MOCK + SLASH + GRPC +
                SLASH + PROJECT + SLASH + PROJECT_ID + SLASH + GRPC_PORT_ID));
        when(servletContext.getContextPath()).thenReturn(CONTEXT);
        when(strategyFactory.getStrategy(any())).thenReturn(strategy);
        when(strategy.process(any(), any(), any(), any(), any())).thenReturn(GrpcStrategyResult.builder()
                .response(grpcResponse)
                .build());

        final GrpcProject grpcProject = GrpcProjectTestBuilder.builder()
                .resources(List.of(GrpcProtoFileTestBuilder.builder()
                    .type(GrpcProtoFileType.WSDL)
                    .build()))
                .build();
        final ReadGrpcProjectOutput readGrpcProjectOutput = ReadGrpcProjectOutput.builder()
                .project(grpcProject)
                .build();

        final LoadGrpcProtoFileOutput loadGrpcProtoFileOutput = LoadGrpcProtoFileOutput.builder()
                .resource(WSDL)
                .build();

        when(serviceProcessor.process(isA(ReadGrpcProjectInput.class)))
                .thenReturn(readGrpcProjectOutput);
        when(serviceProcessor.process(isA(LoadGrpcProtoFileInput.class)))
                .thenReturn(loadGrpcProtoFileOutput);

        final GrpcServiceController controller = new GrpcServiceController(serviceProcessor, servletContext , strategyFactory);
        final ResponseEntity<?> responseEntity = controller.getMethod(PROJECT_ID, httpServletRequest);
        Assertions.assertEquals(WSDL, responseEntity.getBody());
        Assertions.assertEquals(HttpStatus.OK, responseEntity.getStatusCode());
    }

    @Test
    public void testPostNotGrpc() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final ServletContext servletContext = Mockito.mock(ServletContext.class);
        final GrpcStrategyFactory strategyFactory = Mockito.mock(GrpcStrategyFactory.class);
        when(servletContext.getContextPath()).thenReturn(CONTEXT);
        final GrpcServiceController controller = new GrpcServiceController(serviceProcessor, servletContext, strategyFactory);

        final String emptyBody = "<grpcenv:Envelope xmlns:grpcenv=\"http://schemas.xmlgrpc.org/grpc/envelope/\"><grpcenv:Body></grpcenv:Body></grpcenv:Envelope>";
        final ResponseEntity<?> empty = controller.postMethod(PROJECT_ID, getMockedHttpServletRequest(emptyBody));
        Assertions.assertEquals(HttpStatus.BAD_REQUEST, empty.getStatusCode());
        Assertions.assertTrue(String.valueOf(empty.getBody()).contains("the GRPC body has no element that names the method"));

        final ResponseEntity<?> notXml = controller.postMethod(PROJECT_ID, getMockedHttpServletRequest("hello"));
        Assertions.assertEquals(HttpStatus.BAD_REQUEST, notXml.getStatusCode());
        Assertions.assertTrue(String.valueOf(notXml.getBody()).contains("the body is not XML"));

        final ResponseEntity<?> noBody = controller.postMethod(PROJECT_ID, getMockedHttpServletRequest(
                "<grpcenv:Envelope xmlns:grpcenv=\"http://schemas.xmlgrpc.org/grpc/envelope/\"><grpcenv:Header/></grpcenv:Envelope>"));
        Assertions.assertEquals(HttpStatus.BAD_REQUEST, noBody.getStatusCode());
        Assertions.assertTrue(String.valueOf(noBody.getBody()).contains("the envelope has no GRPC body"));
        Mockito.verifyNoInteractions(serviceProcessor);
    }

    @Test
    public void testGetWithoutWsdl() {
        final ServiceProcessor serviceProcessor = Mockito.mock(ServiceProcessor.class);
        final ServletContext servletContext = Mockito.mock(ServletContext.class);
        final GrpcStrategyFactory strategyFactory = Mockito.mock(GrpcStrategyFactory.class);
        final HttpServletRequest httpServletRequest = Mockito.mock(HttpServletRequest.class);
        final String address = "http://localhost:8080" + CONTEXT + SLASH + MOCK + SLASH + GRPC +
                SLASH + PROJECT + SLASH + PROJECT_ID + SLASH + GRPC_PORT_ID;
        when(httpServletRequest.getParameterNames()).thenReturn(Collections.emptyEnumeration());
        when(servletContext.getContextPath()).thenReturn(CONTEXT);
        when(httpServletRequest.getRequestURL()).thenReturn(new StringBuffer(address));

        final GrpcServiceController controller = new GrpcServiceController(serviceProcessor, servletContext, strategyFactory);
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
        final GrpcStrategyFactory strategyFactory = Mockito.mock(GrpcStrategyFactory.class);
        final GrpcStrategy strategy = Mockito.mock(GrpcStrategy.class);

        final HttpServletRequest httpServletRequest = getMockedHttpServletRequest("");
        final GrpcResponse grpcResponse = GrpcResponseTestBuilder.build();

        when(httpServletRequest.getParameterNames()).thenReturn(Collections.enumeration(Collections.singletonList("wsdl")));
        when(httpServletRequest.getRequestURL()).thenReturn(new StringBuffer("http://localhost:8080" + CONTEXT + SLASH + MOCK + SLASH + GRPC +
                SLASH + PROJECT + SLASH + PROJECT_ID + SLASH + GRPC_PORT_ID));
        when(servletContext.getContextPath()).thenReturn(CONTEXT);
        when(strategyFactory.getStrategy(any())).thenReturn(strategy);
        when(strategy.process(any(), any(), any(), any(), any())).thenReturn(GrpcStrategyResult.builder()
                .response(grpcResponse)
                .build());

        final GrpcProject grpcProject = GrpcProjectTestBuilder.builder()
                .resources(List.of(GrpcProtoFileTestBuilder.builder()
                        .type(GrpcProtoFileType.WSDL)
                        .build()))
                .build();
        final ReadGrpcProjectOutput readGrpcProjectOutput = ReadGrpcProjectOutput.builder()
                .project(grpcProject)
                .build();

        final LoadGrpcProtoFileOutput loadGrpcProtoFileOutput = LoadGrpcProtoFileOutput.builder()
                .resource(WSDL)
                .build();

        when(serviceProcessor.process(isA(ReadGrpcProjectInput.class))).thenReturn(readGrpcProjectOutput);
        when(serviceProcessor.process(isA(LoadGrpcProtoFileInput.class))).thenReturn(loadGrpcProtoFileOutput);
        when(servletContext.getContextPath()).thenReturn(CONTEXT);

        final GrpcServiceController controller = new GrpcServiceController(serviceProcessor, servletContext , strategyFactory);
        final ResponseEntity<?> responseEntity = controller.getWildcardMethod(PROJECT_ID, httpServletRequest);
        Assertions.assertEquals(WSDL, responseEntity.getBody());
        Assertions.assertEquals(HttpStatus.OK, responseEntity.getStatusCode());
    }


    @SuppressWarnings("unchecked")
    private HttpServletRequest getMockedHttpServletRequest(final String body) {
        final HttpServletRequest httpServletRequest = Mockito.mock(HttpServletRequest.class);
        final HttpServletRequest httpServletRequestWrapper = new HttpServletRequestTest(httpServletRequest, body);
        when(httpServletRequest.getRequestURI()).thenReturn(CONTEXT + SLASH + MOCK + SLASH + GRPC + SLASH + PROJECT +
                SLASH + PROJECT_ID + SLASH + GRPC_PORT_ID);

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

        when(multipartHttpServletRequest.getRequestURI()).thenReturn(CONTEXT + SLASH + MOCK + SLASH + GRPC + SLASH + PROJECT +
                SLASH + PROJECT_ID + SLASH + GRPC_PORT_ID);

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
