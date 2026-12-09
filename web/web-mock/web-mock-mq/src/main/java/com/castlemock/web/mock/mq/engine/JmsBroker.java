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
import com.castlemock.model.mock.mq.domain.MqBrokerType;
import jakarta.jms.BytesMessage;
import jakarta.jms.Connection;
import jakarta.jms.ConnectionFactory;
import jakarta.jms.Destination;
import jakarta.jms.JMSException;
import jakarta.jms.Message;
import jakarta.jms.MessageConsumer;
import jakarta.jms.MessageProducer;
import jakarta.jms.Queue;
import jakarta.jms.Session;
import jakarta.jms.TextMessage;
import jakarta.jms.Topic;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.function.Consumer;

/**
 * A JMS broker: Apache ActiveMQ Artemis or Apache ActiveMQ Classic. Text messages are read as
 * they are, bytes messages as UTF-8 text; the other kinds of message are read as an empty text.
 * @since 2.2
 */
final class JmsBroker implements MqBroker {

    private static final Logger LOGGER = LoggerFactory.getLogger(JmsBroker.class);

    private final Connection connection;
    private final Session sendSession;
    private final MessageProducer producer;
    private volatile String failure;

    JmsBroker(final MqBrokerType type, final String url, final String user, final String password) throws JMSException {
        final ConnectionFactory factory = type == MqBrokerType.ARTEMIS
                ? new org.apache.activemq.artemis.jms.client.ActiveMQConnectionFactory(url)
                : new org.apache.activemq.ActiveMQConnectionFactory(url);
        this.connection = user == null ? factory.createConnection() : factory.createConnection(user, password);
        try {
            this.connection.setExceptionListener(exception -> this.failure = String.valueOf(exception.getMessage()));
            this.sendSession = this.connection.createSession(false, Session.AUTO_ACKNOWLEDGE);
            this.producer = this.sendSession.createProducer(null);
            this.connection.start();
        } catch (JMSException | RuntimeException exception) {
            close();
            throw exception;
        }
    }

    @Override
    public Reading read(final String destination, final boolean topic, final Consumer<MqMessage> handler,
                        final Consumer<String> broken) throws JMSException {
        // A session of its own: the messages of one destination are handled one after another
        final Session session = this.connection.createSession(false, Session.AUTO_ACKNOWLEDGE);
        final MessageConsumer consumer;
        try {
            consumer = session.createConsumer(topic ? session.createTopic(destination) : session.createQueue(destination));
            consumer.setMessageListener(message -> {
                try {
                    handler.accept(read(message));
                } catch (RuntimeException exception) {
                    // Thrown on, the broker would deliver the same message again and again
                    LOGGER.warn("A message read from {} could not be handled: {}", destination, exception.getMessage());
                }
            });
        } catch (JMSException | RuntimeException exception) {
            closeQuietly(session);
            throw exception;
        }
        return () -> {
            try {
                consumer.close();
            } catch (JMSException | RuntimeException exception) {
                // The reading is over either way
            }
            closeQuietly(session);
        };
    }

    @Override
    public void send(final String destination, final boolean topic, final MqMessage message, final Object replyHandle) throws JMSException {
        synchronized (this.sendSession) {
            final TextMessage sent = this.sendSession.createTextMessage(message.body());
            if (message.correlationId() != null) {
                sent.setJMSCorrelationID(message.correlationId());
            }
            for (final HttpHeader header : message.headers()) {
                if ("JMSType".equals(header.getName())) {
                    sent.setJMSType(header.getValue());
                } else if (isPropertyName(header.getName())) {
                    sent.setStringProperty(header.getName(), header.getValue());
                }
            }
            final Destination target = replyHandle instanceof Destination given ? given
                    : topic ? this.sendSession.createTopic(destination) : this.sendSession.createQueue(destination);
            this.producer.send(target, sent);
        }
    }

    @Override
    public String failure() {
        return this.failure;
    }

    @Override
    public void close() {
        try {
            this.connection.close();
        } catch (JMSException | RuntimeException exception) {
            // Nothing is left to do with a connection that cannot be closed
        }
    }

    /** The name of a JMS property is a Java identifier, and the names that start with JMS belong to the broker */
    static boolean isPropertyName(final String name) {
        if (name == null || name.isEmpty() || name.startsWith("JMS") || !Character.isJavaIdentifierStart(name.charAt(0))) {
            return false;
        }
        return name.chars().allMatch(Character::isJavaIdentifierPart);
    }

    private static MqMessage read(final Message message) {
        try {
            final String body;
            if (message instanceof TextMessage text) {
                body = text.getText() == null ? "" : text.getText();
            } else if (message instanceof BytesMessage bytes) {
                final byte[] content = new byte[(int) Math.min(bytes.getBodyLength(), Integer.MAX_VALUE - 8)];
                bytes.readBytes(content);
                body = new String(content, StandardCharsets.UTF_8);
            } else {
                body = "";
            }
            final List<HttpHeader> headers = new ArrayList<>();
            add(headers, "JMSMessageID", message.getJMSMessageID());
            add(headers, "JMSCorrelationID", message.getJMSCorrelationID());
            add(headers, "JMSType", message.getJMSType());
            final Enumeration<?> names = message.getPropertyNames();
            while (names.hasMoreElements()) {
                final String name = String.valueOf(names.nextElement());
                final Object value = message.getObjectProperty(name);
                add(headers, name, value == null ? null : String.valueOf(value));
            }
            final Destination replyTo = message.getJMSReplyTo();
            final String replyName = replyTo instanceof Queue queue ? queue.getQueueName()
                    : replyTo instanceof Topic topic ? topic.getTopicName() : null;
            // An answer carries the correlation id of its request, or the id of the request when it has none
            final String correlationId = message.getJMSCorrelationID() != null ? message.getJMSCorrelationID() : message.getJMSMessageID();
            return new MqMessage(body, headers, null, correlationId, replyName, replyTo);
        } catch (JMSException exception) {
            throw new IllegalStateException("The message cannot be read: " + exception.getMessage(), exception);
        }
    }

    private static void add(final List<HttpHeader> headers, final String name, final String value) {
        if (value != null) {
            headers.add(HttpHeader.builder().name(name).value(value).build());
        }
    }

    private static void closeQuietly(final Session session) {
        try {
            session.close();
        } catch (JMSException | RuntimeException exception) {
            // The session is over either way
        }
    }
}
