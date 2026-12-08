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
import java.util.Map;

public class GrpcDefinitionDifferenceTest {

    private static final String WSDL = """
            <wsdl:definitions xmlns:wsdl="http://schemas.xmlgrpc.org/wsdl/" xmlns:xs="http://www.w3.org/2001/XMLSchema"
                              xmlns:grpc="http://schemas.xmlgrpc.org/wsdl/grpc/" xmlns:tns="http://example.org/shop"
                              targetNamespace="http://example.org/shop">
              <wsdl:types>
                <xs:schema targetNamespace="http://example.org/shop" elementFormDefault="qualified">
                  <xs:element name="GetOrder"><xs:complexType><xs:sequence>
                    <xs:element name="id" type="xs:int"/>
                  </xs:sequence></xs:complexType></xs:element>
                  <xs:element name="GetOrderResponse"><xs:complexType><xs:sequence>
                    <xs:element name="order" type="tns:Order"/>
                  </xs:sequence></xs:complexType></xs:element>
                  <xs:complexType name="Order"><xs:sequence>
                    <xs:element name="id" type="xs:int"/>
                    <xs:element name="fax" type="xs:string" minOccurs="0"/>
                    STATE
                  </xs:sequence></xs:complexType>
                  <xs:element name="Ping"><xs:complexType/></xs:element>
                  <xs:element name="PingResponse"><xs:complexType/></xs:element>
                  EXTRA_ELEMENTS
                </xs:schema>
              </wsdl:types>
              <wsdl:message name="GetOrderIn"><wsdl:part name="body" element="tns:GetOrder"/></wsdl:message>
              <wsdl:message name="GetOrderOut"><wsdl:part name="body" element="tns:GetOrderResponse"/></wsdl:message>
              <wsdl:message name="PingIn"><wsdl:part name="body" element="tns:Ping"/></wsdl:message>
              <wsdl:message name="PingOut"><wsdl:part name="body" element="tns:PingResponse"/></wsdl:message>
              <wsdl:protoServiceType name="Shop">
                <wsdl:method name="GetOrder"><wsdl:input message="tns:GetOrderIn"/><wsdl:output message="tns:GetOrderOut"/></wsdl:method>
                <wsdl:method name="Ping"><wsdl:input message="tns:PingIn"/><wsdl:output message="tns:PingOut"/></wsdl:method>
                EXTRA_PORT_TYPE
              </wsdl:protoServiceType>
              <wsdl:binding name="ShopBinding" type="tns:Shop">
                <grpc:binding style="document" transport="http://schemas.xmlgrpc.org/grpc/http"/>
                <wsdl:method name="GetOrder"><grpc:method grpcAction=""/></wsdl:method>
                <wsdl:method name="Ping"><grpc:method grpcAction=""/></wsdl:method>
                EXTRA_BINDING
              </wsdl:binding>
              <wsdl:service name="ShopService">
                <wsdl:protoService name="ShopProtoService" binding="tns:ShopBinding"><grpc:address location="http://example.org/shop"/></wsdl:protoService>
              </wsdl:service>
            </wsdl:definitions>""";

    private static String wsdl(final String state, final String elements, final String protoServiceType, final String binding) {
        return WSDL.replace("STATE", state).replace("EXTRA_ELEMENTS", elements).replace("EXTRA_PORT_TYPE", protoServiceType)
                .replace("EXTRA_BINDING", binding);
    }

    private static Map<String, GrpcDefinitionDifference.Described> methods(final String wsdl) {
        return GrpcDefinitionDifference.methods(List.of(new GrpcDefinition.Source("shop.wsdl", GrpcProtoFileType.WSDL, wsdl)));
    }

    @Test
    public void theMethodsOfTheProtoServicesAreDescribed() {
        final Map<String, GrpcDefinitionDifference.Described> methods = methods(wsdl("", "", "", ""));
        Assertions.assertEquals(List.of("ShopProtoService / GetOrder", "ShopProtoService / Ping"), List.copyOf(methods.keySet()));
        final GrpcDefinitionDifference.Described getOrder = methods.get("ShopProtoService / GetOrder");
        Assertions.assertEquals("1.1", getOrder.grpcVersion());
        Assertions.assertEquals("element {http://example.org/shop}GetOrder", getOrder.request());
        Assertions.assertTrue(getOrder.responseDeclarations().containsKey("type {http://example.org/shop}Order"));
        Assertions.assertFalse(getOrder.requestDeclarations().containsKey("type {http://example.org/shop}Order"));
    }

    @Test
    public void theSameDefinitionWithOtherPrefixesAndDocumentationIsNotAChange() {
        final String other = wsdl("", "", "", "").replace("xs:", "xsd:").replace("xmlns:xs=", "xmlns:xsd=")
                .replace("tns:", "s:").replace("xmlns:tns=", "xmlns:s=")
                .replace("<xsd:element name=\"id\" type=\"xsd:int\"/>",
                        "<xsd:element type=\"xsd:int\" name=\"id\"><xsd:annotation><xsd:documentation>The number</xsd:documentation></xsd:annotation></xsd:element>");
        final Map<String, GrpcDefinitionDifference.Described> before = methods(wsdl("", "", "", ""));
        final Map<String, GrpcDefinitionDifference.Described> after = methods(other);
        for (String key : before.keySet()) {
            Assertions.assertEquals(List.of(), GrpcDefinitionDifference.changes(before.get(key), after.get(key)), key);
        }
    }

    @Test
    public void aChangedTypeIsAChangeOfTheMethodsThatUseIt() {
        final Map<String, GrpcDefinitionDifference.Described> before = methods(wsdl("", "", "", ""));
        final Map<String, GrpcDefinitionDifference.Described> after = methods(wsdl(
                "<xs:element name=\"state\" type=\"xs:string\"/>", "", "", "").replace(
                "<xs:element name=\"fax\" type=\"xs:string\" minOccurs=\"0\"/>", ""));
        Assertions.assertEquals(List.of("Response: the type Order changed; added: state; removed: fax."),
                GrpcDefinitionDifference.changes(before.get("ShopProtoService / GetOrder"), after.get("ShopProtoService / GetOrder")));
        Assertions.assertEquals(List.of(), GrpcDefinitionDifference.changes(before.get("ShopProtoService / Ping"), after.get("ShopProtoService / Ping")));
    }

    @Test
    public void anAddedMethodIsInTheNewerDefinitionOnly() {
        final Map<String, GrpcDefinitionDifference.Described> before = methods(wsdl("", "", "", ""));
        final Map<String, GrpcDefinitionDifference.Described> after = methods(wsdl("",
                "<xs:element name=\"Cancel\"><xs:complexType/></xs:element>",
                "<wsdl:method name=\"Cancel\"><wsdl:input message=\"tns:PingIn\"/></wsdl:method>",
                "<wsdl:method name=\"Cancel\"><grpc:method grpcAction=\"\"/></wsdl:method>"));
        Assertions.assertFalse(before.containsKey("ShopProtoService / Cancel"));
        Assertions.assertTrue(after.containsKey("ShopProtoService / Cancel"));
        Assertions.assertEquals("", after.get("ShopProtoService / Cancel").response());
    }

    @Test
    public void anotherRequestElementAndGrpcVersionAreChanges() {
        final Map<String, GrpcDefinitionDifference.Described> before = methods(wsdl("", "", "", ""));
        final Map<String, GrpcDefinitionDifference.Described> after = methods(wsdl("", "", "", "")
                .replace("<wsdl:part name=\"body\" element=\"tns:Ping\"/>", "<wsdl:part name=\"body\" element=\"tns:GetOrder\"/>")
                .replace("http://schemas.xmlgrpc.org/wsdl/grpc/", "http://schemas.xmlgrpc.org/wsdl/grpc12/"));
        final List<String> changes = GrpcDefinitionDifference.changes(before.get("ShopProtoService / Ping"), after.get("ShopProtoService / Ping"));
        Assertions.assertTrue(changes.contains("The GRPC version was 1.1 and is 1.2."), changes.toString());
        Assertions.assertTrue(changes.contains("The request was element Ping and is element GetOrder."), changes.toString());
        Assertions.assertTrue(changes.contains("Request: the element Ping is not used any more."), changes.toString());
        Assertions.assertTrue(changes.contains("Request: the element GetOrder is new."), changes.toString());
    }

    @Test
    public void aTypeInASchemaFileIsFollowed() {
        final String wsdl = wsdl("", "", "", "").replace(
                "<xs:complexType name=\"Order\"><xs:sequence>", "<xs:complexType name=\"Order\"><xs:sequence><xs:element name=\"money\" type=\"m:Money\" xmlns:m=\"http://example.org/money\"/>");
        final String money = """
                <xs:schema xmlns:xs="http://www.w3.org/2001/XMLSchema" targetNamespace="http://example.org/money">
                  <xs:simpleType name="Money"><xs:restriction base="xs:decimal"><xs:fractionDigits value="DIGITS"/></xs:restriction></xs:simpleType>
                </xs:schema>""";
        final Map<String, GrpcDefinitionDifference.Described> before = GrpcDefinitionDifference.methods(List.of(
                new GrpcDefinition.Source("shop.wsdl", GrpcProtoFileType.WSDL, wsdl),
                new GrpcDefinition.Source("money.xsd", GrpcProtoFileType.SCHEMA, money.replace("DIGITS", "2"))));
        final Map<String, GrpcDefinitionDifference.Described> after = GrpcDefinitionDifference.methods(List.of(
                new GrpcDefinition.Source("shop.wsdl", GrpcProtoFileType.WSDL, wsdl),
                new GrpcDefinition.Source("money.xsd", GrpcProtoFileType.SCHEMA, money.replace("DIGITS", "4"))));
        Assertions.assertEquals(List.of("Response: the type Money changed."),
                GrpcDefinitionDifference.changes(before.get("ShopProtoService / GetOrder"), after.get("ShopProtoService / GetOrder")));
    }

    @Test
    public void aFileThatIsNotAWsdlIsRefusedWithItsName() {
        final IllegalArgumentException notXml = Assertions.assertThrows(IllegalArgumentException.class, () ->
                GrpcDefinitionDifference.methods(List.of(new GrpcDefinition.Source("a.wsdl", GrpcProtoFileType.WSDL, "not xml"))));
        Assertions.assertTrue(notXml.getMessage().contains("a.wsdl"));
        final IllegalArgumentException notWsdl = Assertions.assertThrows(IllegalArgumentException.class, () ->
                GrpcDefinitionDifference.methods(List.of(new GrpcDefinition.Source("b.xml", GrpcProtoFileType.WSDL, "<a/>"))));
        Assertions.assertTrue(notWsdl.getMessage().contains("b.xml"));
    }

}
