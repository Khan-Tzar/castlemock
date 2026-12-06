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



package com.castlemock.web.mock.soap.definition;

import com.castlemock.model.mock.soap.domain.SoapResourceType;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

public class SoapDefinitionDifferenceTest {

    private static final String WSDL = """
            <wsdl:definitions xmlns:wsdl="http://schemas.xmlsoap.org/wsdl/" xmlns:xs="http://www.w3.org/2001/XMLSchema"
                              xmlns:soap="http://schemas.xmlsoap.org/wsdl/soap/" xmlns:tns="http://example.org/shop"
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
              <wsdl:portType name="Shop">
                <wsdl:operation name="GetOrder"><wsdl:input message="tns:GetOrderIn"/><wsdl:output message="tns:GetOrderOut"/></wsdl:operation>
                <wsdl:operation name="Ping"><wsdl:input message="tns:PingIn"/><wsdl:output message="tns:PingOut"/></wsdl:operation>
                EXTRA_PORT_TYPE
              </wsdl:portType>
              <wsdl:binding name="ShopBinding" type="tns:Shop">
                <soap:binding style="document" transport="http://schemas.xmlsoap.org/soap/http"/>
                <wsdl:operation name="GetOrder"><soap:operation soapAction=""/></wsdl:operation>
                <wsdl:operation name="Ping"><soap:operation soapAction=""/></wsdl:operation>
                EXTRA_BINDING
              </wsdl:binding>
              <wsdl:service name="ShopService">
                <wsdl:port name="ShopPort" binding="tns:ShopBinding"><soap:address location="http://example.org/shop"/></wsdl:port>
              </wsdl:service>
            </wsdl:definitions>""";

    private static String wsdl(final String state, final String elements, final String portType, final String binding) {
        return WSDL.replace("STATE", state).replace("EXTRA_ELEMENTS", elements).replace("EXTRA_PORT_TYPE", portType)
                .replace("EXTRA_BINDING", binding);
    }

    private static Map<String, SoapDefinitionDifference.Described> operations(final String wsdl) {
        return SoapDefinitionDifference.operations(List.of(new SoapDefinition.Source("shop.wsdl", SoapResourceType.WSDL, wsdl)));
    }

    @Test
    public void theOperationsOfThePortsAreDescribed() {
        final Map<String, SoapDefinitionDifference.Described> operations = operations(wsdl("", "", "", ""));
        Assertions.assertEquals(List.of("ShopPort / GetOrder", "ShopPort / Ping"), List.copyOf(operations.keySet()));
        final SoapDefinitionDifference.Described getOrder = operations.get("ShopPort / GetOrder");
        Assertions.assertEquals("1.1", getOrder.soapVersion());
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
        final Map<String, SoapDefinitionDifference.Described> before = operations(wsdl("", "", "", ""));
        final Map<String, SoapDefinitionDifference.Described> after = operations(other);
        for (String key : before.keySet()) {
            Assertions.assertEquals(List.of(), SoapDefinitionDifference.changes(before.get(key), after.get(key)), key);
        }
    }

    @Test
    public void aChangedTypeIsAChangeOfTheOperationsThatUseIt() {
        final Map<String, SoapDefinitionDifference.Described> before = operations(wsdl("", "", "", ""));
        final Map<String, SoapDefinitionDifference.Described> after = operations(wsdl(
                "<xs:element name=\"state\" type=\"xs:string\"/>", "", "", "").replace(
                "<xs:element name=\"fax\" type=\"xs:string\" minOccurs=\"0\"/>", ""));
        Assertions.assertEquals(List.of("Response: the type Order changed; added: state; removed: fax."),
                SoapDefinitionDifference.changes(before.get("ShopPort / GetOrder"), after.get("ShopPort / GetOrder")));
        Assertions.assertEquals(List.of(), SoapDefinitionDifference.changes(before.get("ShopPort / Ping"), after.get("ShopPort / Ping")));
    }

    @Test
    public void anAddedOperationIsInTheNewerDefinitionOnly() {
        final Map<String, SoapDefinitionDifference.Described> before = operations(wsdl("", "", "", ""));
        final Map<String, SoapDefinitionDifference.Described> after = operations(wsdl("",
                "<xs:element name=\"Cancel\"><xs:complexType/></xs:element>",
                "<wsdl:operation name=\"Cancel\"><wsdl:input message=\"tns:PingIn\"/></wsdl:operation>",
                "<wsdl:operation name=\"Cancel\"><soap:operation soapAction=\"\"/></wsdl:operation>"));
        Assertions.assertFalse(before.containsKey("ShopPort / Cancel"));
        Assertions.assertTrue(after.containsKey("ShopPort / Cancel"));
        Assertions.assertEquals("", after.get("ShopPort / Cancel").response());
    }

    @Test
    public void anotherRequestElementAndSoapVersionAreChanges() {
        final Map<String, SoapDefinitionDifference.Described> before = operations(wsdl("", "", "", ""));
        final Map<String, SoapDefinitionDifference.Described> after = operations(wsdl("", "", "", "")
                .replace("<wsdl:part name=\"body\" element=\"tns:Ping\"/>", "<wsdl:part name=\"body\" element=\"tns:GetOrder\"/>")
                .replace("http://schemas.xmlsoap.org/wsdl/soap/", "http://schemas.xmlsoap.org/wsdl/soap12/"));
        final List<String> changes = SoapDefinitionDifference.changes(before.get("ShopPort / Ping"), after.get("ShopPort / Ping"));
        Assertions.assertTrue(changes.contains("The SOAP version was 1.1 and is 1.2."), changes.toString());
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
        final Map<String, SoapDefinitionDifference.Described> before = SoapDefinitionDifference.operations(List.of(
                new SoapDefinition.Source("shop.wsdl", SoapResourceType.WSDL, wsdl),
                new SoapDefinition.Source("money.xsd", SoapResourceType.SCHEMA, money.replace("DIGITS", "2"))));
        final Map<String, SoapDefinitionDifference.Described> after = SoapDefinitionDifference.operations(List.of(
                new SoapDefinition.Source("shop.wsdl", SoapResourceType.WSDL, wsdl),
                new SoapDefinition.Source("money.xsd", SoapResourceType.SCHEMA, money.replace("DIGITS", "4"))));
        Assertions.assertEquals(List.of("Response: the type Money changed."),
                SoapDefinitionDifference.changes(before.get("ShopPort / GetOrder"), after.get("ShopPort / GetOrder")));
    }

    @Test
    public void aFileThatIsNotAWsdlIsRefusedWithItsName() {
        final IllegalArgumentException notXml = Assertions.assertThrows(IllegalArgumentException.class, () ->
                SoapDefinitionDifference.operations(List.of(new SoapDefinition.Source("a.wsdl", SoapResourceType.WSDL, "not xml"))));
        Assertions.assertTrue(notXml.getMessage().contains("a.wsdl"));
        final IllegalArgumentException notWsdl = Assertions.assertThrows(IllegalArgumentException.class, () ->
                SoapDefinitionDifference.operations(List.of(new SoapDefinition.Source("b.xml", SoapResourceType.WSDL, "<a/>"))));
        Assertions.assertTrue(notWsdl.getMessage().contains("b.xml"));
    }

}
