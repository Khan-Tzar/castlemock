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

import com.castlemock.model.mock.grpc.domain.GrpcProtoFileType;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;

public class GrpcDefinitionTest {

    private static final String INLINE_WSDL = """
            <wsdl:definitions xmlns:wsdl="http://schemas.xmlgrpc.org/wsdl/" xmlns:xs="http://www.w3.org/2001/XMLSchema"
                              xmlns:grpc="http://schemas.xmlgrpc.org/wsdl/grpc/" xmlns:tns="http://example.org/calc"
                              targetNamespace="http://example.org/calc">
              <wsdl:types>
                <xs:schema targetNamespace="http://example.org/calc" elementFormDefault="qualified">
                  <xs:element name="Add">
                    <xs:complexType><xs:sequence>
                      <xs:element name="a" type="xs:int"/>
                      <xs:element name="b" type="xs:int"/>
                      <xs:element name="note" type="tns:Note" minOccurs="0"/>
                    </xs:sequence></xs:complexType>
                  </xs:element>
                  <xs:element name="AddResponse">
                    <xs:complexType><xs:sequence><xs:element name="result" type="xs:int"/></xs:sequence></xs:complexType>
                  </xs:element>
                  <xs:simpleType name="Note"><xs:restriction base="xs:string"><xs:maxLength value="5"/></xs:restriction></xs:simpleType>
                </xs:schema>
              </wsdl:types>
              <wsdl:binding name="CalcBinding" type="tns:Calc"><grpc:binding style="document" transport="http://schemas.xmlgrpc.org/grpc/http"/></wsdl:binding>
            </wsdl:definitions>""";

    // The WSDL imports types.xsd, which includes common.xsd (same namespace) and imports ids.xsd (another one)
    private static final String SPLIT_WSDL = """
            <wsdl:definitions xmlns:wsdl="http://schemas.xmlgrpc.org/wsdl/" xmlns:xs="http://www.w3.org/2001/XMLSchema"
                              targetNamespace="http://example.org/order">
              <wsdl:types>
                <xs:schema>
                  <xs:import namespace="http://example.org/order" schemaLocation="xsd/types.xsd"/>
                </xs:schema>
              </wsdl:types>
            </wsdl:definitions>""";
    private static final String TYPES_XSD = """
            <xs:schema xmlns:xs="http://www.w3.org/2001/XMLSchema" xmlns:o="http://example.org/order" xmlns:i="http://example.org/ids"
                       targetNamespace="http://example.org/order" elementFormDefault="qualified">
              <xs:include schemaLocation="common.xsd"/>
              <xs:import namespace="http://example.org/ids" schemaLocation="../shared/ids.xsd"/>
              <xs:import namespace="http://www.w3.org/XML/1998/namespace" schemaLocation="http://www.w3.org/2001/xml.xsd"/>
              <xs:element name="GetOrder">
                <xs:complexType><xs:sequence>
                  <xs:element name="id" type="i:OrderId"/>
                  <xs:element name="state" type="o:State"/>
                </xs:sequence><xs:attribute ref="xml:lang"/></xs:complexType>
              </xs:element>
            </xs:schema>""";
    private static final String COMMON_XSD = """
            <xs:schema xmlns:xs="http://www.w3.org/2001/XMLSchema" targetNamespace="http://example.org/order">
              <xs:simpleType name="State"><xs:restriction base="xs:string">
                <xs:enumeration value="OPEN"/><xs:enumeration value="CLOSED"/></xs:restriction></xs:simpleType>
            </xs:schema>""";
    private static final String IDS_XSD = """
            <xs:schema xmlns:xs="http://www.w3.org/2001/XMLSchema" targetNamespace="http://example.org/ids">
              <xs:simpleType name="OrderId"><xs:restriction base="xs:string"><xs:pattern value="[A-Z]{2}[0-9]{4}"/></xs:restriction></xs:simpleType>
            </xs:schema>""";

    private static String envelope(final String payload) {
        return "<grpcenv:Envelope xmlns:grpcenv=\"http://schemas.xmlgrpc.org/grpc/envelope/\"><grpcenv:Header/><grpcenv:Body>"
                + payload + "</grpcenv:Body></grpcenv:Envelope>";
    }

    private static GrpcDefinition inline() {
        return GrpcDefinition.of(List.of(new GrpcDefinition.Source("calc.wsdl", GrpcProtoFileType.WSDL, INLINE_WSDL)));
    }

    private static GrpcDefinition split() {
        return GrpcDefinition.of(List.of(
                new GrpcDefinition.Source("order.wsdl", GrpcProtoFileType.WSDL, SPLIT_WSDL),
                new GrpcDefinition.Source("xsd/types.xsd", GrpcProtoFileType.SCHEMA, TYPES_XSD),
                new GrpcDefinition.Source("xsd/common.xsd", GrpcProtoFileType.SCHEMA, COMMON_XSD),
                new GrpcDefinition.Source("shared/ids.xsd", GrpcProtoFileType.SCHEMA, IDS_XSD)));
    }

    @Test
    public void aRequestThatMatchesHasNoProblem() {
        final GrpcDefinition definition = inline();
        Assertions.assertTrue(definition.usable(), definition.reason());
        Assertions.assertEquals(1, definition.schemas());
        Assertions.assertEquals(List.of(), definition.request(envelope(
                "<c:Add xmlns:c=\"http://example.org/calc\"><c:a>1</c:a><c:b>2</c:b></c:Add>")));
    }

    @Test
    public void wrongTypeMissingElementAndUnknownElementAreNamed() {
        final GrpcDefinition definition = inline();
        final List<String> type = definition.request(envelope(
                "<c:Add xmlns:c=\"http://example.org/calc\"><c:a>one</c:a><c:b>2</c:b></c:Add>"));
        Assertions.assertFalse(type.isEmpty());
        Assertions.assertTrue(type.get(0).contains("'one'") && type.get(0).contains("int"), type.toString());
        Assertions.assertFalse(type.get(0).startsWith("cvc-"), type.toString());

        final List<String> missing = definition.request(envelope("<c:Add xmlns:c=\"http://example.org/calc\"><c:a>1</c:a></c:Add>"));
        Assertions.assertEquals(1, missing.size(), missing.toString());
        Assertions.assertTrue(missing.get(0).contains("b"), missing.toString());

        final List<String> unknown = definition.request(envelope("<c:Multiply xmlns:c=\"http://example.org/calc\"/>"));
        Assertions.assertEquals(1, unknown.size(), unknown.toString());
        Assertions.assertTrue(unknown.get(0).contains("Multiply"), unknown.toString());

        final List<String> tooLong = definition.request(envelope(
                "<c:Add xmlns:c=\"http://example.org/calc\"><c:a>1</c:a><c:b>2</c:b><c:note>much too long</c:note></c:Add>"));
        Assertions.assertFalse(tooLong.isEmpty());
    }

    @Test
    public void aMessageThatIsNotAnEnvelopeIsAProblem() {
        final GrpcDefinition definition = inline();
        Assertions.assertTrue(definition.request("<a><b></a>").get(0).startsWith("The message is not well-formed XML"));
        Assertions.assertTrue(definition.request("<Add/>").get(0).startsWith("The message is not a GRPC envelope"));
        Assertions.assertEquals(List.of("The GRPC body is empty."), definition.request(envelope("")));
        Assertions.assertEquals(List.of("The message is empty."), definition.request(" "));
        // A document type is refused: no entity of the caller is read
        Assertions.assertTrue(definition.request("<!DOCTYPE a [<!ENTITY x SYSTEM \"file:///etc/passwd\">]>" + envelope("&x;"))
                .get(0).startsWith("The message is not well-formed XML"));
    }

    @Test
    public void aMockResponseMayBeAFaultAndMayHoldExpressions() {
        final GrpcDefinition definition = inline();
        Assertions.assertEquals(List.of(), definition.response(envelope(
                "<c:AddResponse xmlns:c=\"http://example.org/calc\"><c:result>3</c:result></c:AddResponse>")));
        Assertions.assertEquals(List.of(), definition.response(envelope(
                "<c:AddResponse xmlns:c=\"http://example.org/calc\"><c:result>${RANDOM_INTEGER()}</c:result></c:AddResponse>")));
        Assertions.assertEquals(List.of(), definition.response(envelope(
                "<grpcenv:Fault xmlns:grpcenv=\"http://schemas.xmlgrpc.org/grpc/envelope/\"><faultcode>grpcenv:Server</faultcode>"
                        + "<faultstring>down</faultstring></grpcenv:Fault>")));
        final List<String> wrong = definition.response(envelope(
                "<c:AddResponse xmlns:c=\"http://example.org/calc\"><c:sum>3</c:sum></c:AddResponse>"));
        Assertions.assertFalse(wrong.isEmpty());
        Assertions.assertTrue(wrong.get(0).contains("sum"), wrong.toString());
    }

    @Test
    public void schemaFilesAreFoundByFileNameAndByNamespace() {
        final GrpcDefinition definition = split();
        Assertions.assertTrue(definition.usable(), definition.reason());
        Assertions.assertEquals(List.of(), definition.request(envelope(
                "<o:GetOrder xmlns:o=\"http://example.org/order\" xml:lang=\"en\"><o:id>AB1234</o:id><o:state>OPEN</o:state></o:GetOrder>")));
        final List<String> problems = definition.request(envelope(
                "<o:GetOrder xmlns:o=\"http://example.org/order\"><o:id>1234</o:id><o:state>LOST</o:state></o:GetOrder>"));
        Assertions.assertTrue(problems.stream().anyMatch(problem -> problem.contains("1234")), problems.toString());
        Assertions.assertTrue(problems.stream().anyMatch(problem -> problem.contains("LOST")), problems.toString());
    }

    @Test
    public void aDefinitionThatCannotBeUsedSaysWhyAndChecksNothing() {
        final GrpcDefinition missingFile = GrpcDefinition.of(List.of(
                new GrpcDefinition.Source("order.wsdl", GrpcProtoFileType.WSDL, SPLIT_WSDL)));
        Assertions.assertFalse(missingFile.usable());
        Assertions.assertTrue(missingFile.reason().contains("types.xsd"), missingFile.reason());
        Assertions.assertEquals(List.of(), missingFile.request("not even XML"));

        final GrpcDefinition rpc = GrpcDefinition.of(List.of(new GrpcDefinition.Source("calc.wsdl", GrpcProtoFileType.WSDL,
                INLINE_WSDL.replace("style=\"document\"", "style=\"rpc\""))));
        Assertions.assertFalse(rpc.usable());
        Assertions.assertTrue(rpc.reason().contains("rpc"), rpc.reason());

        Assertions.assertEquals("The project has no WSDL.", GrpcDefinition.of(List.of()).reason());
        Assertions.assertFalse(GrpcDefinition.of(List.of(
                new GrpcDefinition.Source("broken.wsdl", GrpcProtoFileType.WSDL, "<wsdl"))).usable());
    }

}
