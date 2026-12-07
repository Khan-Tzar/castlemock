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

package com.castlemock.model.core.rule;

import com.castlemock.model.core.http.HttpParameter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResponseRulesTest {

    private static final String SOAP = "<soapenv:Envelope xmlns:soapenv=\"http://schemas.xmlsoap.org/soap/envelope/\" xmlns:c=\"urn:customer\">"
            + "<soapenv:Body><c:getCustomer><c:ksvnumber> 4711 </c:ksvnumber><c:item kind=\"a\">1</c:item><c:item kind=\"b\">2</c:item>"
            + "</c:getCustomer></soapenv:Body></soapenv:Envelope>";
    private static final String KSV = "/*[local-name()='Envelope']/*[local-name()='Body']/*[local-name()='getCustomer']/*[local-name()='ksvnumber']";
    private static final String WITH_DOCTYPE = "<!DOCTYPE a [<!ENTITY x \"4711\">]><a>&x;</a>";

    private static ResponseRule rule(final ResponseRuleSource source, final String path, final String value, final String response) {
        return ResponseRule.builder().id(response + value).source(source).path(path).value(value).mockResponseId(response).build();
    }

    @Test
    @DisplayName("An XPath with local names matches whatever the prefixes; the value is compared without the spaces around it")
    void testXPath() {
        final List<ResponseRule> rules = List.of(rule(ResponseRuleSource.XPATH, KSV, "1234", "r1"), rule(ResponseRuleSource.XPATH, KSV, "4711", "r2"));
        assertEquals("r2", ResponseRules.first(rules, SOAP, Set.of()).orElseThrow().getMockResponseId());
        assertEquals("r3", ResponseRules.first(List.of(rule(ResponseRuleSource.XPATH,
                "/*[local-name()='Envelope']/*[local-name()='Body']/*[local-name()='getCustomer']/*[local-name()='item'][2]/@*[local-name()='kind']", "b", "r3")),
                SOAP, Set.of()).orElseThrow().getMockResponseId());
        assertEquals(Optional.empty(), ResponseRules.first(rules, SOAP.replace("4711", "9999"), Set.of()));
        assertEquals(Optional.empty(), ResponseRules.first(rules, "not xml", Set.of()));
        // A body with a DOCTYPE is not read at all
        assertEquals(Optional.empty(), ResponseRules.first(List.of(rule(ResponseRuleSource.XPATH, "/a", "4711", "r1")), WITH_DOCTYPE, Set.of()));
    }

    @Test
    @DisplayName("A JSON path and a query parameter; the first matching rule wins")
    void testJsonAndParameter() {
        final String json = "{\"customer\":{\"id\":42,\"tags\":[\"x\",\"vip\"],\"active\":true}}";
        final List<ResponseRule> rules = List.of(
                rule(ResponseRuleSource.JSON_PATH, "$['customer']['tags'][1]", "vip", "vip"),
                rule(ResponseRuleSource.JSON_PATH, "$['customer']['id']", "42", "id"),
                rule(ResponseRuleSource.QUERY_PARAMETER, "country", "AT", "at"));
        assertEquals("vip", ResponseRules.first(rules, json, Set.of()).orElseThrow().getMockResponseId());
        assertEquals("id", ResponseRules.first(rules.subList(1, 3), json, Set.of()).orElseThrow().getMockResponseId());
        assertEquals("at", ResponseRules.first(rules, "", Set.of(HttpParameter.builder().name("country").value("AT").build()))
                .orElseThrow().getMockResponseId());
        assertEquals(Optional.empty(), ResponseRules.first(rules, "[1,2", Set.of(HttpParameter.builder().name("country").value("DE").build())));
        assertEquals("obj", ResponseRules.first(List.of(rule(ResponseRuleSource.JSON_PATH, "$['customer']['active']", "true", "obj")), json, Set.of())
                .orElseThrow().getMockResponseId());
        // A path to an object or a list is never a value
        assertEquals(Optional.empty(), ResponseRules.first(List.of(rule(ResponseRuleSource.JSON_PATH, "$['customer']", "x", "x")), json, Set.of()));
    }

    @Test
    @DisplayName("A new rule replaces the one for the same field and value; a wrong path, value or response is refused")
    void testAddAndRemove() {
        final ResponseRules.Request first = new ResponseRules.Request(ResponseRuleSource.XPATH, KSV, "ksvnumber", "4711", "r1");
        List<ResponseRule> rules = ResponseRules.add(List.of(), first, List.of("r1", "r2"), "tina");
        assertEquals(1, rules.size());
        assertEquals("tina", rules.get(0).getCreatedBy());
        assertEquals("ksvnumber", rules.get(0).getLabel());
        rules = ResponseRules.add(rules, new ResponseRules.Request(ResponseRuleSource.XPATH, KSV, null, " 4711 ", "r2"), List.of("r1", "r2"), "erin");
        assertEquals(1, rules.size());
        assertEquals("r2", rules.get(0).getMockResponseId());
        assertEquals(KSV, rules.get(0).getLabel());
        rules = ResponseRules.add(rules, new ResponseRules.Request(ResponseRuleSource.XPATH, KSV, null, "1234", "r1"), List.of("r1", "r2"), "erin");
        assertEquals(2, rules.size());

        final List<ResponseRule> current = rules;
        assertTrue(assertThrows(ResponseRules.RuleException.class, () -> ResponseRules.add(current,
                new ResponseRules.Request(ResponseRuleSource.XPATH, "/a[", null, "1", "r1"), List.of("r1"), "x")).getMessage().contains("cannot be read"));
        assertTrue(assertThrows(ResponseRules.RuleException.class, () -> ResponseRules.add(current,
                new ResponseRules.Request(ResponseRuleSource.XPATH, KSV, null, " ", "r1"), List.of("r1"), "x")).getMessage().contains("value"));
        assertTrue(assertThrows(ResponseRules.RuleException.class, () -> ResponseRules.add(current,
                new ResponseRules.Request(ResponseRuleSource.XPATH, KSV, null, "1", "gone"), List.of("r1"), "x")).getMessage().contains("mock responses"));
        assertThrows(ResponseRules.RuleException.class, () -> ResponseRules.add(current,
                new ResponseRules.Request(null, KSV, null, "1", "r1"), List.of("r1"), "x"));

        final String id = rules.get(0).getId();
        assertEquals(1, ResponseRules.remove(rules, id).size());
        assertThrows(ResponseRules.RuleException.class, () -> ResponseRules.remove(List.of(), id));
    }

    @Test
    @DisplayName("At most 200 rules, but a rule for a value that has one already replaces it")
    void testLimit() {
        final List<ResponseRule> rules = new ArrayList<>();
        for (int index = 0; index < ResponseRules.MAX_RULES; index++) {
            rules.add(rule(ResponseRuleSource.QUERY_PARAMETER, "id", String.valueOf(index), "r1"));
        }
        assertThrows(ResponseRules.RuleException.class, () -> ResponseRules.add(rules,
                new ResponseRules.Request(ResponseRuleSource.QUERY_PARAMETER, "id", null, "new", "r1"), List.of("r1"), "x"));
        assertEquals(ResponseRules.MAX_RULES, ResponseRules.add(rules,
                new ResponseRules.Request(ResponseRuleSource.QUERY_PARAMETER, "id", null, "7", "r1"), List.of("r1"), "x").size());
    }
}
