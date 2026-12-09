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
package com.castlemock.web.mock.mq.engine;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BrokerSettingsTest {

    @Test
    @DisplayName("Kafka without a user is plain or, with ssl://, encrypted")
    void testKafkaWithoutUser() {
        final Properties plain = KafkaBroker.properties(" one:9092,two:9092 ", null, null);
        assertEquals("one:9092,two:9092", plain.get("bootstrap.servers"));
        assertNull(plain.get("security.protocol"));

        final Properties encrypted = KafkaBroker.properties("ssl://one:9093", null, null);
        assertEquals("one:9093", encrypted.get("bootstrap.servers"));
        assertEquals("SSL", encrypted.get("security.protocol"));
    }

    @Test
    @DisplayName("Kafka with a user logs in with SASL: PLAIN, or the mechanism that the address names")
    void testKafkaWithUser() {
        final Properties plain = KafkaBroker.properties("one:9092", "mock", "pa\"ss");
        assertEquals("SASL_PLAINTEXT", plain.get("security.protocol"));
        assertEquals("PLAIN", plain.get("sasl.mechanism"));
        assertTrue(String.valueOf(plain.get("sasl.jaas.config")).contains("PlainLoginModule required username=\"mock\" password=\"pa\\\"ss\";"));

        final Properties scram = KafkaBroker.properties("ssl://one:9093?mechanism=SCRAM-SHA-512", "mock", "pass");
        assertEquals("one:9093", scram.get("bootstrap.servers"));
        assertEquals("SASL_SSL", scram.get("security.protocol"));
        assertEquals("SCRAM-SHA-512", scram.get("sasl.mechanism"));
        assertTrue(String.valueOf(scram.get("sasl.jaas.config")).contains("ScramLoginModule"));

        assertThrows(IllegalArgumentException.class, () -> KafkaBroker.properties("one:9092?mechanism=GSSAPI", "mock", "pass"));
    }

    @Test
    @DisplayName("A JMS property has the name of an identifier, and the names with JMS in front belong to the broker")
    void testJmsPropertyName() {
        assertTrue(JmsBroker.isPropertyName("orderId"));
        assertTrue(JmsBroker.isPropertyName("_tier9"));
        assertFalse(JmsBroker.isPropertyName("Content-Type"));
        assertFalse(JmsBroker.isPropertyName("9lives"));
        assertFalse(JmsBroker.isPropertyName("JMSXGroupID"));
        assertFalse(JmsBroker.isPropertyName(""));
        assertFalse(JmsBroker.isPropertyName(null));
    }
}
