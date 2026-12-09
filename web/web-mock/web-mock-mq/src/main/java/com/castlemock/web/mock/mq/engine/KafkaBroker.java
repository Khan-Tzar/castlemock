/*
 * Copyright 2020 Karl Dahlgren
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

import com.castlemock.model.core.http.HttpHeader;
import org.apache.kafka.clients.consumer.ConsumerRebalanceListener;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.errors.WakeupException;
import org.apache.kafka.common.header.Header;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * An Apache Kafka broker. The address is the list of bootstrap servers, "host:9092,host2:9092".
 * With "ssl://" in front the connection is encrypted; with a user the login is SASL, mechanism
 * PLAIN or the one that the address names at its end: "?mechanism=SCRAM-SHA-512".
 * @since 2.2
 */
final class KafkaBroker implements MqBroker {

    /** The header in which a client names the topic for its answer, and the one that ties the answer to the request */
    static final String REPLY_TOPIC = "kafka_replyTopic";
    static final String CORRELATION_ID = "kafka_correlationId";

    private static final Duration FIRST_CONTACT = Duration.ofSeconds(8);
    private static final long ASSIGNMENT_SECONDS = 20;
    private static final Logger LOGGER = LoggerFactory.getLogger(KafkaBroker.class);

    private final Properties common;
    private final String groupId;
    private KafkaProducer<String, String> producer;
    private volatile String failure;

    KafkaBroker(final String url, final String user, final String password, final String groupId) {
        this.common = properties(url, user, password);
        this.groupId = groupId;
        // Kafka does not say that a broker cannot be reached, it tries again without end: ask once here
        try (KafkaConsumer<String, String> probe = new KafkaConsumer<>(consumerProperties())) {
            probe.listTopics(FIRST_CONTACT);
        }
    }

    static Properties properties(final String url, final String user, final String password) {
        String servers = url.strip();
        String mechanism = "PLAIN";
        final int question = servers.indexOf('?');
        if (question >= 0) {
            for (final String pair : servers.substring(question + 1).split("&")) {
                if (pair.startsWith("mechanism=")) {
                    mechanism = pair.substring("mechanism=".length());
                }
            }
            servers = servers.substring(0, question);
        }
        final boolean encrypted = servers.startsWith("ssl://");
        if (encrypted) {
            servers = servers.replace("ssl://", "");
        }
        final Properties properties = new Properties();
        properties.put("bootstrap.servers", servers);
        if (user != null) {
            if (!mechanism.matches("PLAIN|SCRAM-SHA-256|SCRAM-SHA-512")) {
                throw new IllegalArgumentException("The mechanism is PLAIN, SCRAM-SHA-256 or SCRAM-SHA-512");
            }
            properties.put("security.protocol", encrypted ? "SASL_SSL" : "SASL_PLAINTEXT");
            properties.put("sasl.mechanism", mechanism);
            final String module = "PLAIN".equals(mechanism) ? "org.apache.kafka.common.security.plain.PlainLoginModule"
                    : "org.apache.kafka.common.security.scram.ScramLoginModule";
            properties.put("sasl.jaas.config", module + " required username=\"" + quoted(user)
                    + "\" password=\"" + quoted(password == null ? "" : password) + "\";");
        } else if (encrypted) {
            properties.put("security.protocol", "SSL");
        }
        return properties;
    }

    private static String quoted(final String text) {
        return text.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private Properties consumerProperties() {
        final Properties properties = new Properties();
        properties.putAll(this.common);
        properties.put("group.id", this.groupId);
        properties.put("key.deserializer", StringDeserializer.class.getName());
        properties.put("value.deserializer", StringDeserializer.class.getName());
        // Only what arrives while the channel reads is answered, not what was sent before
        properties.put("auto.offset.reset", "latest");
        properties.put("enable.auto.commit", "true");
        return properties;
    }

    @Override
    public Reading read(final String destination, final boolean topic, final Consumer<MqMessage> handler,
                        final Consumer<String> broken) {
        final KafkaConsumer<String, String> consumer = new KafkaConsumer<>(consumerProperties());
        final AtomicBoolean stopped = new AtomicBoolean();
        final CountDownLatch assigned = new CountDownLatch(1);
        final Thread thread = new Thread(() -> {
            try (consumer) {
                consumer.subscribe(List.of(destination), new ConsumerRebalanceListener() {
                    @Override
                    public void onPartitionsRevoked(final Collection<TopicPartition> partitions) {
                        // Nothing is kept per partition
                    }

                    @Override
                    public void onPartitionsAssigned(final Collection<TopicPartition> partitions) {
                        assigned.countDown();
                    }
                });
                while (!stopped.get()) {
                    for (final ConsumerRecord<String, String> record : consumer.poll(Duration.ofMillis(500))) {
                        handler.accept(read(record));
                    }
                }
            } catch (WakeupException exception) {
                // The reading was stopped
            } catch (RuntimeException exception) {
                if (!stopped.get()) {
                    broken.accept(String.valueOf(exception.getMessage()));
                }
            }
        }, "castlemock-mq-kafka-" + destination);
        thread.setDaemon(true);
        thread.start();
        // A new reader gets the records that arrive after it has its partitions: until then the channel
        // is not shown as reading, so that a test does not send into the gap
        try {
            if (!assigned.await(ASSIGNMENT_SECONDS, TimeUnit.SECONDS)) {
                LOGGER.warn("The topic {} is read, but the broker has not given it to Castle Mock within {} seconds yet",
                        destination, ASSIGNMENT_SECONDS);
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
        return () -> {
            stopped.set(true);
            consumer.wakeup();
        };
    }

    @Override
    public synchronized void send(final String destination, final boolean topic, final MqMessage message, final Object replyHandle) throws Exception {
        if (this.producer == null) {
            final Properties properties = new Properties();
            properties.putAll(this.common);
            properties.put("key.serializer", StringSerializer.class.getName());
            properties.put("value.serializer", StringSerializer.class.getName());
            properties.put("max.block.ms", "10000");
            properties.put("delivery.timeout.ms", "15000");
            properties.put("request.timeout.ms", "10000");
            this.producer = new KafkaProducer<>(properties);
        }
        final String target = replyHandle instanceof String given ? given : destination;
        final ProducerRecord<String, String> record = new ProducerRecord<>(target, message.key(), message.body());
        for (final HttpHeader header : message.headers()) {
            if (header.getName() != null && header.getValue() != null) {
                record.headers().add(header.getName(), header.getValue().getBytes(StandardCharsets.UTF_8));
            }
        }
        if (message.correlationId() != null) {
            record.headers().remove(CORRELATION_ID);
            record.headers().add(CORRELATION_ID, message.correlationId().getBytes(StandardCharsets.ISO_8859_1));
        }
        try {
            this.producer.send(record).get(20, TimeUnit.SECONDS);
        } catch (java.util.concurrent.ExecutionException exception) {
            this.failure = String.valueOf(exception.getCause() == null ? exception.getMessage() : exception.getCause().getMessage());
            throw new IllegalStateException(this.failure, exception);
        }
    }

    @Override
    public String failure() {
        return this.failure;
    }

    @Override
    public synchronized void close() {
        if (this.producer != null) {
            try {
                this.producer.close(Duration.ofSeconds(2));
            } catch (RuntimeException exception) {
                // Nothing is left to do with a producer that cannot be closed
            }
            this.producer = null;
        }
    }

    private static MqMessage read(final ConsumerRecord<String, String> record) {
        final List<HttpHeader> headers = new ArrayList<>();
        String correlationId = null;
        String replyTopic = null;
        for (final Header header : record.headers()) {
            final String value = header.value() == null ? "" : new String(header.value(), StandardCharsets.UTF_8);
            headers.add(HttpHeader.builder().name(header.key()).value(value).build());
            if (CORRELATION_ID.equals(header.key()) && header.value() != null) {
                // The id can be bytes that are no text: read so that the same bytes are written back
                correlationId = new String(header.value(), StandardCharsets.ISO_8859_1);
            } else if (REPLY_TOPIC.equals(header.key())) {
                replyTopic = value;
            }
        }
        return new MqMessage(record.value() == null ? "" : record.value(), headers, record.key(), correlationId,
                replyTopic, replyTopic);
    }
}
