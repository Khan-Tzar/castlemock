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

package com.castlemock.model.core.template;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.function.UnaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResponseTemplateTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-08T10:15:30Z"), ZoneOffset.UTC);
    private static final String SOAP = "<soapenv:Envelope xmlns:soapenv=\"http://schemas.xmlsoap.org/soap/envelope/\" xmlns:o=\"urn:order\">"
            + "<soapenv:Body><o:order o:id=\"A-7\"><o:customer>0042</o:customer><o:date>2026-12-30</o:date>"
            + "<o:line><o:article>pen</o:article><o:quantity>3</o:quantity><o:price>1.50</o:price></o:line>"
            + "<o:line><o:article>ink &amp; paper</o:article><o:quantity>10</o:quantity><o:price>0.333</o:price></o:line>"
            + "</o:order></soapenv:Body></soapenv:Envelope>";
    private static final String JSON = "{\"customer\":{\"id\":42,\"name\":\"Ann \\\"A\\\"\",\"vip\":true},"
            + "\"lines\":[{\"article\":\"pen\",\"quantity\":3,\"price\":1.5},{\"article\":\"ink\",\"quantity\":10,\"price\":0.333}],"
            + "\"tags\":[\"a\",\"b\"]}";

    private static TemplateRequest xml() {
        return new TemplateRequest(SOAP, Map.of("country", "AT"), Map.of("id", "17"), Map.of("X-Tenant", "blue"), "http://mock/order");
    }

    private static TemplateRequest json() {
        return new TemplateRequest(JSON, Map.of(), Map.of(), Map.of(), "http://mock/order");
    }

    private static String answer(final String template, final TemplateRequest request) {
        return ResponseTemplate.read(template).answer(request, UnaryOperator.identity(), CLOCK);
    }

    private static String problem(final String template) {
        return assertThrows(TemplateException.class, () -> ResponseTemplate.read(template)).getMessage();
    }

    private static String failure(final String template, final TemplateRequest request) {
        return assertThrows(TemplateException.class, () -> answer(template, request)).getMessage();
    }

    @Test
    @DisplayName("A text without tags is given as it is, with the single braces and the ${...} of the old expressions")
    void testPlain() {
        final String body = "{\"a\": {\"b\": \"${RANDOM_UUID()}\"}, \"c\": [1, 2]}\n<x>}{</x>";
        assertEquals(body, answer(body, json()));
        assertEquals("", answer("", json()));
        assertEquals("", answer(null, json()));
    }

    @Test
    @DisplayName("A condition: equal, not equal, greater, smaller, empty, a pattern, with else if and else")
    void testCondition() {
        final String template = "{{if xpath('/Envelope/Body/order/customer') == '0042'}}known"
                + "{{else if number(xpath('//customer')) > 100}}big{{else}}other{{end}}";
        assertEquals("known", answer(template, xml()));
        assertEquals("big", answer(template, new TemplateRequest(SOAP.replace("0042", "500"), null, null, null, null)));
        assertEquals("other", answer(template, new TemplateRequest(SOAP.replace("0042", "7"), null, null, null, null)));

        // A text is not a number: 0042 is not 42, but it is when one side is a number
        assertEquals("no", answer("{{if xpath('//customer') == '42'}}yes{{else}}no{{end}}", xml()));
        assertEquals("yes", answer("{{if xpath('//customer') == 42}}yes{{else}}no{{end}}", xml()));
        assertEquals("yes", answer("{{if xpath('//customer') != 'x' and not empty(xpath('//date'))}}yes{{end}}", xml()));
        assertEquals("yes", answer("{{if empty(xpath('//nothing')) or false}}yes{{end}}", xml()));
        assertEquals("yes", answer("{{if matches(xpath('//order/@id'), '[A-Z]-\\\\d+')}}yes{{end}}", xml()));
        assertEquals("yes", answer("{{if xpath('//line[1]/quantity') < xpath('//line[2]/quantity')}}yes{{end}}", xml()));
        assertEquals("yes", answer("{{if xpath('//date') >= '2026-12-08' and date(xpath('//date')) > today()}}yes{{end}}", xml()));
        assertEquals("yes", answer("{{if query('country') == 'AT' and pathParameter('id') == 17 and header('x-tenant') == 'blue'}}yes{{end}}", xml()));
        assertEquals("", answer("{{if jsonPath('$.customer.vip') == false}}yes{{end}}", json()));
        assertEquals("yes", answer("{{if jsonPath('$.customer.vip')}}yes{{end}}", json()));
        assertEquals("yes", answer("{{if empty(jsonPath('$.customer.missing')) and count(jsonPathList('$.lines')) == 2}}yes{{end}}", json()));
    }

    @Test
    @DisplayName("A loop over the elements of an XML or JSON list, with the values of each element, its number and a loop inside")
    void testLoop() {
        assertEquals("1:pen=3;2:ink & paper=10;", answer(
                "{{for line, n in xpathList('//line')}}{{n}}:{{xpath(line, 'article')}}={{xpath(line, 'quantity')}};{{end}}", xml()));
        assertEquals("<a>ink &amp; paper</a>", answer("{{for line in xpathList('//line[2]')}}<a>{{escapeXml(xpath(line, 'article'))}}</a>{{end}}", xml()));
        assertEquals("pen,ink,", answer("{{for line in jsonPathList('$.lines')}}{{jsonPath(line, '$.article')}},{{end}}", json()));
        assertEquals("a-b-", answer("{{for tag in jsonPathList('$.tags')}}{{tag}}-{{end}}", json()));
        assertEquals("", answer("{{for line in xpathList('//nothing')}}x{{end}}", xml()));
        assertEquals("a1a2b1b2", answer("{{for tag in jsonPathList('$.tags')}}{{for line, n in jsonPathList('$.lines')}}{{tag}}{{n}}{{end}}{{end}}", json()));
        assertEquals("[pen]", answer("{{for line in jsonPathList('$.lines')}}{{if jsonPath(line, '$.quantity') < 5}}[{{jsonPath(line, '$.article')}}]{{end}}{{end}}", json()));
    }

    @Test
    @DisplayName("Calculations and formats of numbers and dates")
    void testCalculation() {
        assertEquals("4.50", answer("{{xpath('//line[1]/quantity') * xpath('//line[1]/price')}}", xml()));
        assertEquals("7.83", answer("{{round(3 * 1.50 + 10 * 0.333, 2)}}", xml()));
        assertEquals("2.5", answer("{{10 / 4}}", xml()));
        assertEquals("-7", answer("{{-(3 + 4)}}", xml()));
        assertEquals("14", answer("{{2 + 3 * 4}}", xml()));
        assertEquals("1,234.50", answer("{{formatNumber(1234.5, '#,##0.00')}}", xml()));
        assertEquals("1.234,50", answer("{{formatNumber(1234.5, '#,##0.00', 'de')}}", xml()));
        assertEquals("2027-01-06", answer("{{addDays(xpath('//date'), 7)}}", xml()));
        assertEquals("2026-12-01", answer("{{addDays(today(), -7)}}", xml()));
        assertEquals("30.01.2027", answer("{{formatDate(addMonths(xpath('//date'), 1), 'dd.MM.yyyy')}}", xml()));
        assertEquals("2026-12-08T12:15:30", answer("{{addHours(now(), 2)}}", xml()));
        assertEquals("2026-12-30T01:30:00", answer("{{addMinutes(xpath('//date'), 90)}}", xml()));
        assertEquals("2026-12-31", answer("{{date('31/12/2026', 'dd/MM/yyyy')}}", xml()));
        assertEquals("Wednesday 30 December", answer("{{formatDate(xpath('//date'), 'EEEE d MMMM', 'en')}}", xml()));
        assertEquals("00:00", answer("{{formatDate('2026-12-30', 'HH:mm')}}", xml()));
        assertEquals("PEN-ink-3", answer("{{concat(upper('pen'), '-', lower('INK'), '-', length('abc'))}}", xml()));
        assertEquals("ell|llo|", answer("{{substring('hello', 2, 3)}}|{{substring('hello', 3)}}|{{substring('hello', 9)}}", xml()));
        assertEquals("none", answer("{{default(xpath('//nothing'), 'none')}}", xml()));
        assertEquals("Ann \\\"A\\\"", answer("{{escapeJson(jsonPath('$.customer.name'))}}", json()));
        assertEquals("{\"article\":\"pen\",\"quantity\":3,\"price\":1.5}", answer("{{jsonPath('$.lines[0]')}}", json()));
    }

    @Test
    @DisplayName("A tag of a condition or loop that is alone on its line leaves no empty line")
    void testLines() {
        final String template = "<order>\n  {{! the lines }}\n  {{for line in xpathList('//line')}}\n  <line>{{xpath(line, 'article')}}</line>\n"
                + "  {{if xpath(line, 'quantity') > 5}}\n  <many/>\n  {{end}}\n  {{end}}\n</order>\n";
        assertEquals("<order>\n  <line>pen</line>\n  <line>ink & paper</line>\n  <many/>\n</order>\n", answer(template, xml()));
        assertEquals("a\nb", answer("{{if true}}\na\n{{end}}\nb", xml()));
        assertEquals("x y z", answer("x {{if true}}y{{end}} z", xml()));
    }

    @Test
    @DisplayName("The text outside the tags goes through the old expressions, again in every round of a loop")
    void testOutside() {
        final int[] calls = {0};
        final UnaryOperator<String> outside = text -> text.replace("${N}", String.valueOf(++calls[0]));
        assertEquals("<1><2>${N}", ResponseTemplate.read("{{for tag in jsonPathList('$.tags')}}<${N}>{{end}}{{'${N}'}}")
                .answer(json(), outside, CLOCK));
    }

    @Test
    @DisplayName("A template that cannot be read says the line and the reason")
    void testProblems() {
        assertEquals("line 2: the if of this line has no {{end}}", problem("a\n{{if true}}b"));
        assertEquals("line 1: this end has no if or for before it", problem("{{end}}"));
        assertEquals("line 1: this else has no if before it", problem("{{for a in xpathList('/a')}}{{else}}{{end}}"));
        assertEquals("line 3: the tag that starts with {{ is not closed with }}, or a text in quotes inside it is not closed", problem("a\n\n{{if true"));
        assertTrue(problem("{{lines}}").startsWith("line 1: 'lines' is not known"));
        assertTrue(problem("{{nothing(1)}}").startsWith("line 1: the function nothing is not known. The functions are: addDays"));
        assertEquals("line 1: the function round takes 1 to 2 values, and 3 are given", problem("{{round(1, 2, 3)}}"));
        assertEquals("line 1: the XPath //a[ cannot be read", problem("{{xpath('//a[')}}"));
        assertEquals("line 1: the JSON path $[?( cannot be read", problem("{{jsonPath('$[?(')}}"));
        assertEquals("line 1: the pattern ( cannot be read", problem("{{if matches('a', '(')}}x{{end}}"));
        assertEquals("line 1: '=' is not expected here: two values are compared with ==", problem("{{if 1 = 1}}x{{end}}"));
        assertEquals("line 1: a loop is written as: for item in list", problem("{{for line xpathList('/a')}}{{end}}"));
        assertEquals("line 1: the name line is used already by this loop or a loop around it",
                problem("{{for line in xpathList('/a')}}{{for line in xpathList('/a')}}{{end}}{{end}}"));
        assertEquals("line 1: the tag that starts with {{ is not closed with }}, or a text in quotes inside it is not closed", problem("{{'abc}}"));
        assertEquals("line 1: the tag is empty", problem("{{ }}"));
        assertEquals("line 1: after if a condition is expected", problem("{{if}}x{{end}}"));
        assertEquals("line 1: a loop is written as: for item in list", problem("{{for}}x{{end}}"));
        assertEquals("line 1: after else only if and a condition can stand", problem("{{if true}}{{else x}}{{end}}"));
        assertEquals("line 1: a condition and a loop are closed with {{end}} alone", problem("{{if true}}{{end if}}"));
        assertTrue(ResponseTemplate.problem("{{if true}}a{{end}}").isEmpty());
        assertEquals("line 1: a ) is missing", ResponseTemplate.problem("{{(1 + 2}}").orElseThrow());
    }

    @Test
    @DisplayName("A request that the template cannot answer says the line and the reason")
    void testFailures() {
        assertEquals("line 2: the body of the request is not XML", failure("a\n{{xpath('/a')}}", json()));
        assertEquals("line 1: the body of the request is not JSON", failure("{{jsonPath('$.a')}}", xml()));
        assertEquals("line 1: 'pen' is not a number", failure("{{xpath('//line[1]/article') * 2}}", xml()));
        assertEquals("line 1: a division by zero", failure("{{1 / 0}}", xml()));
        assertEquals("line 1: '0042' is not a date: 2026-12-31 or 2026-12-31T10:15:30 is expected", failure("{{addDays(xpath('//customer'), 1)}}", xml()));
        assertEquals("line 1: 'pen' is not a condition: true or false is expected", failure("{{if xpath('//line[1]/article')}}x{{end}}", xml()));
        assertTrue(failure("{{for line in xpath('//line')}}x{{end}}", xml()).startsWith("line 1: a loop goes over a list"));
        assertEquals("line 1: the loops of the template make more than 10000 rounds",
                failure("{{for a in jsonPathList('$.l')}}{{for b in jsonPathList('$.l')}}{{end}}{{end}}",
                        new TemplateRequest("{\"l\":[" + "1,".repeat(200) + "1]}", null, null, null, null)));
        // A body with a DOCTYPE is not read
        assertEquals("line 1: the body of the request is not XML", failure("{{xpath('/a')}}",
                new TemplateRequest("<!DOCTYPE a [<!ENTITY x \"1\">]><a>&x;</a>", null, null, null, null)));
    }

    @Test
    @DisplayName("A }} inside a text in quotes does not close the tag, and {{ is written as a text")
    void testBraces() {
        assertEquals("{{x}}", answer("{{'{{x}}'}}", xml()));
        assertEquals("a}}b", answer("{{concat('a', \"}}\", 'b')}}", xml()));
        assertEquals("it's", answer("{{! it's a comment }}it's", xml()));
    }
}
