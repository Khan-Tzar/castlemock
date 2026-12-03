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


package com.castlemock.web.core.event;

import com.castlemock.model.core.http.HttpHeader;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class EventSearchTest {

    private static final String JSON = "{\"company\":{\"id\":42,\"name\":\"Acme\"},\"items\":[{\"code\":\"A\"},{\"code\":\"B\"}]}";
    private static final String XML = "<soapenv:Envelope xmlns:soapenv=\"http://schemas.xmlsoap.org/soap/envelope/\" xmlns:k=\"http://example.org/k\">"
            + "<soapenv:Body><k:getProduct><k:ksvnumber>12345</k:ksvnumber></k:getProduct></soapenv:Body></soapenv:Envelope>";
    private static final Date DATE = new Date(1_800_000_000_000L);
    private static final Set<HttpHeader> HEADERS = Set.of(HttpHeader.builder().name("Content-Type").value("text/xml; charset=utf-8").build());

    @Test
    public void testNoConditionMatchesEverything() {
        final EventSearch.Criteria criteria = EventSearch.criteria(Map.of());
        Assertions.assertEquals(EventSearch.DEFAULT_LIMIT, criteria.limit());
        Assertions.assertTrue(matches(criteria, 200, JSON, "aiki"));
        Assertions.assertTrue(EventSearch.matches(criteria, DATE, null, null, null, null));
    }

    @Test
    public void testTimeStatusCallerAndHeader() {
        Assertions.assertTrue(matches(criteria("from", "1799999999999", "to", "1800000000001"), 200, JSON, "aiki"));
        Assertions.assertFalse(matches(criteria("from", "1800000000001"), 200, JSON, "aiki"));
        Assertions.assertFalse(matches(criteria("to", "1799999999999"), 200, JSON, "aiki"));
        // 2027-01-15T08:00:00Z is 1800000000000
        Assertions.assertTrue(matches(criteria("from", "2027-01-15T08:00:00Z"), 200, JSON, "aiki"));
        Assertions.assertFalse(matches(criteria("from", "2027-01-15T10:00:01+02:00"), 200, JSON, "aiki"));
        Assertions.assertTrue(matches(criteria("status", "500"), 500, JSON, "aiki"));
        Assertions.assertFalse(matches(criteria("status", "500"), 200, JSON, "aiki"));
        Assertions.assertFalse(matches(criteria("status", "500"), null, JSON, "aiki"));
        Assertions.assertTrue(matches(criteria("caller", "AIKI"), 200, JSON, "aiki"));
        Assertions.assertFalse(matches(criteria("caller", "bora"), 200, JSON, "aiki"));
        Assertions.assertFalse(matches(criteria("caller", "aiki"), 200, JSON, null));
        Assertions.assertTrue(matches(criteria("header", "content-type"), 200, JSON, "aiki"));
        Assertions.assertTrue(matches(criteria("header", "Content-Type: text/xml"), 200, JSON, "aiki"));
        Assertions.assertFalse(matches(criteria("header", "Content-Type: application/json"), 200, JSON, "aiki"));
        Assertions.assertFalse(matches(criteria("header", "X-Other"), 200, JSON, "aiki"));
    }

    @Test
    public void testBody() {
        Assertions.assertTrue(matches(criteria("text", "Acme"), 200, JSON, null));
        Assertions.assertFalse(matches(criteria("text", "acme"), 200, JSON, null));
        Assertions.assertTrue(matches(criteria("jsonPath", "$.company.id", "value", "42"), 200, JSON, null));
        Assertions.assertFalse(matches(criteria("jsonPath", "$.company.id", "value", "43"), 200, JSON, null));
        Assertions.assertTrue(matches(criteria("jsonPath", "$.company.name"), 200, JSON, null));
        Assertions.assertFalse(matches(criteria("jsonPath", "$.company.missing"), 200, JSON, null));
        Assertions.assertTrue(matches(criteria("jsonPath", "$.items[*].code", "value", "B"), 200, JSON, null));
        Assertions.assertFalse(matches(criteria("jsonPath", "$.items[*].code", "value", "C"), 200, JSON, null));
        Assertions.assertFalse(matches(criteria("jsonPath", "$.company.id"), 200, XML, null));
        // An XPath by the plain names of the elements
        Assertions.assertTrue(matches(criteria("xpath", "//ksvnumber", "value", "12345"), 200, XML, null));
        Assertions.assertFalse(matches(criteria("xpath", "//ksvnumber", "value", "999"), 200, XML, null));
        Assertions.assertTrue(matches(criteria("xpath", "//getProduct/ksvnumber"), 200, XML, null));
        Assertions.assertFalse(matches(criteria("xpath", "//other"), 200, XML, null));
        Assertions.assertFalse(matches(criteria("xpath", "//ksvnumber"), 200, JSON, null));
        Assertions.assertFalse(matches(criteria("xpath", "//ksvnumber"), 200, null, null));
    }

    @Test
    public void testBodyWithADocumentTypeIsNotRead() {
        final String xxe = "<?xml version=\"1.0\"?><!DOCTYPE a [<!ENTITY x SYSTEM \"file:///etc/hostname\">]><a><ksvnumber>&x;</ksvnumber></a>";
        Assertions.assertFalse(matches(criteria("xpath", "//ksvnumber"), 200, xxe, null));
    }

    @Test
    public void testWhatIsRefused() {
        Assertions.assertThrows(IllegalArgumentException.class, () -> criteria("from", "yesterday"));
        Assertions.assertThrows(IllegalArgumentException.class, () -> criteria("status", "ok"));
        Assertions.assertThrows(IllegalArgumentException.class, () -> criteria("xpath", "//a[", "value", "1"));
        Assertions.assertThrows(IllegalArgumentException.class, () -> criteria("jsonPath", "$.a", "xpath", "//a"));
        Assertions.assertThrows(IllegalArgumentException.class, () -> criteria("limit", "many"));
        Assertions.assertEquals(EventSearch.MAX_LIMIT, criteria("limit", "999999").limit());
        Assertions.assertEquals(0, criteria("limit", "0").limit());
    }

    @Test
    public void testSecretHeadersAreHidden() {
        final EventSecrets secrets = new EventSecrets();
        final Set<HttpHeader> headers = Set.of(header("authorization", "Basic abc"), header("Cookie", "JSESSIONID=1"), header("Accept", "text/xml"));
        final Set<HttpHeader> hidden = secrets.hide(headers);
        Assertions.assertEquals(Set.of(header("authorization", "(hidden)"), header("Cookie", "(hidden)"), header("Accept", "text/xml")), hidden);
        // Nothing to hide: the same object, no copy
        final List<HttpHeader> plain = List.of(header("Accept", "text/xml"));
        Assertions.assertSame(plain, secrets.hide(plain));
        Assertions.assertEquals(List.of(header("Set-Cookie", "(hidden)")), secrets.hide(List.of(header("Set-Cookie", "a=b"))));
        Assertions.assertEquals(List.of(header("X-Api-Key", "(hidden)"), header("Cookie", "c")),
                new EventSecrets(" X-Api-Key ").hide(List.of(header("x-api-key", "k"), header("Cookie", "c")))
                        .stream().map(h -> header(h.getName().equals("x-api-key") ? "X-Api-Key" : h.getName(), h.getValue())).toList());
    }

    private static boolean matches(final EventSearch.Criteria criteria, final Integer status, final String body, final String caller) {
        return EventSearch.matches(criteria, DATE, status, body, HEADERS, caller);
    }

    private static EventSearch.Criteria criteria(final String... pairs) {
        final Map<String, String> parameters = new HashMap<>();
        for (int index = 0; index < pairs.length; index += 2) {
            parameters.put(pairs[index], pairs[index + 1]);
        }
        return EventSearch.criteria(parameters);
    }

    private static HttpHeader header(final String name, final String value) {
        return HttpHeader.builder().name(name).value(value).build();
    }

}
