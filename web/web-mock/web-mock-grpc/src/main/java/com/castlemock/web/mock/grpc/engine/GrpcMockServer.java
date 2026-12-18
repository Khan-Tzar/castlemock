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

package com.castlemock.web.mock.grpc.engine;

import io.grpc.Grpc;
import io.grpc.HandlerRegistry;
import io.grpc.Metadata;
import io.grpc.MethodDescriptor;
import io.grpc.Server;
import io.grpc.ServerCall;
import io.grpc.ServerCallHandler;
import io.grpc.ServerMethodDefinition;
import io.grpc.Status;
import io.grpc.netty.shaded.io.grpc.netty.NettyServerBuilder;
import io.grpc.netty.shaded.io.netty.util.concurrent.FastThreadLocal;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.File;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * The port the gRPC mocks are called on. gRPC needs HTTP/2, so they have a port of their own
 * next to the one of the web application; all gRPC projects share it. The calls are taken in
 * plain text, or with TLS when a certificate and its key are set (CASTLEMOCK-0065).
 * <p>
 * No method is registered here. Every name a client calls is handed to the
 * {@link GrpcMockHandler}, which looks it up in the projects.
 *
 * @since 2.1
 */
@Component
public class GrpcMockServer {

    private static final Logger LOGGER = LoggerFactory.getLogger(GrpcMockServer.class);
    /** A message larger than this is refused by the server */
    private static final int MAX_MESSAGE_BYTES = 16 * 1024 * 1024;

    /** How long the stop waits for the shared threads of gRPC to end */
    private static final long SHARED_THREADS_WAIT_MILLIS = 4000;

    private final int port;
    private final GrpcMockHandler handler;
    /** The certificate (with its chain) and the private key, both PEM files; null without TLS */
    private final File certificate;
    private final File key;
    private Server server;
    private boolean tls;
    /** Only with TLS: the threads that the calls and the TLS handshakes run on */
    private ExecutorService executor;

    public GrpcMockServer(final int port, final GrpcMockHandler handler) {
        this(port, "", "", handler);
    }

    @Autowired
    public GrpcMockServer(@Value("${castlemock.grpc.port:9090}") final int port,
                          @Value("${castlemock.grpc.tls.certificate:}") final String certificate,
                          @Value("${castlemock.grpc.tls.key:}") final String key,
                          final GrpcMockHandler handler) {
        this.port = port;
        this.handler = handler;
        this.certificate = certificate == null || certificate.isBlank() ? null : new File(certificate.trim());
        this.key = key == null || key.isBlank() ? null : new File(key.trim());
    }

    @PostConstruct
    public synchronized void start() {
        if (port <= 0) {
            LOGGER.info("The gRPC mocks are off: no port is set (CASTLEMOCK_GRPC_PORT)");
            return;
        }
        // Half a setting, or a file that cannot be read, does not fall back to plain text: somebody asked
        // for TLS, and a port that answers without it would hide the mistake
        final String refused = tlsMistake();
        if (refused != null) {
            LOGGER.error("The gRPC mocks are off: {}", refused);
            return;
        }
        try {
            final NettyServerBuilder builder = NettyServerBuilder.forPort(port);
            if (certificate != null) {
                // With TLS gRPC takes its shared executor for the handshakes and gives it back late, which
                // leaves its threads behind at a stop. An executor of our own is ended by us
                executor = Executors.newCachedThreadPool(runnable -> {
                    final Thread thread = new Thread(runnable, "castlemock-grpc-tls");
                    thread.setDaemon(true);
                    return thread;
                });
                builder.useTransportSecurity(certificate, key).executor(executor);
            }
            server = builder
                    .maxInboundMessageSize(MAX_MESSAGE_BYTES)
                    .fallbackHandlerRegistry(new HandlerRegistry() {
                        @Override
                        public ServerMethodDefinition<?, ?> lookupMethod(final String methodName, final String authority) {
                            return ServerMethodDefinition.create(
                                    GrpcWire.method(methodName, MethodDescriptor.MethodType.UNKNOWN), new Handler(methodName));
                        }
                    })
                    .build()
                    .start();
            tls = certificate != null;
            if (tls) {
                // Reading the certificate leaves a value of netty on this thread, the one that starts the
                // web application; Tomcat reports it as a leak when it stops
                FastThreadLocal.removeAll();
            }
            LOGGER.info("The gRPC mocks are called on the port {}, {}", server.getPort(),
                    tls ? "with TLS, the certificate is " + certificate : "in plain text");
        } catch (IOException | RuntimeException exception) {
            // The web application and the other mocks work without it
            server = null;
            tls = false;
            stopExecutor();
            FastThreadLocal.removeAll();
            LOGGER.error("The gRPC mocks are off: the port {} cannot be opened{}: {}", port,
                    certificate != null ? " with the certificate " + certificate + " and the key " + key : "", exception.getMessage());
        }
    }

    private void stopExecutor() {
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
    }

    private String tlsMistake() {
        if (certificate == null && key == null) {
            return null;
        }
        if (certificate == null || key == null) {
            return "TLS needs both CASTLEMOCK_GRPC_TLS_CERTIFICATE and CASTLEMOCK_GRPC_TLS_KEY, only one of them is set";
        }
        for (final File file : new File[]{certificate, key}) {
            if (!file.isFile() || !file.canRead()) {
                return "the file " + file + " of the TLS settings cannot be read";
            }
        }
        return null;
    }

    /** True when the open port takes the calls with TLS */
    public synchronized boolean isTls() {
        return server != null && tls;
    }

    /** The port that is open; 0 when the gRPC mocks are off */
    public synchronized int getPort() {
        return server == null ? 0 : server.getPort();
    }

    @PreDestroy
    public synchronized void stop() {
        if (server == null) {
            return;
        }
        server.shutdown();
        try {
            if (!server.awaitTermination(5, TimeUnit.SECONDS)) {
                server.shutdownNow();
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            server.shutdownNow();
        }
        server = null;
        tls = false;
        stopExecutor();
        FastThreadLocal.removeAll();
        awaitSharedThreads();
    }

    /**
     * gRPC gives its shared threads back about a second after the server has ended, on a thread
     * of its own. Without this wait the web server stops first and reports them as left behind.
     */
    private static void awaitSharedThreads() {
        final long end = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(SHARED_THREADS_WAIT_MILLIS);
        try {
            while (sharedThreadAlive() && System.nanoTime() < end) {
                Thread.sleep(100);
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }

    static boolean sharedThreadAlive() {
        return Thread.getAllStackTraces().keySet().stream()
                .anyMatch(thread -> thread.isAlive() && thread.getName().startsWith("grpc-"));
    }

    private final class Handler implements ServerCallHandler<byte[], byte[]> {

        private final String methodName;

        private Handler(final String methodName) {
            this.methodName = methodName;
        }

        @Override
        public ServerCall.Listener<byte[]> startCall(final ServerCall<byte[], byte[]> call, final Metadata metadata) {
            call.request(1);
            return new ServerCall.Listener<>() {

                private byte[] request = new byte[0];
                private volatile boolean cancelled;

                @Override
                public void onMessage(final byte[] message) {
                    request = message;
                }

                @Override
                public void onCancel() {
                    cancelled = true;
                }

                @Override
                public void onHalfClose() {
                    final GrpcAnswer answer = handler.answer(methodName, request, GrpcWire.headers(metadata), address(call));
                    if (cancelled) {
                        return;
                    }
                    try {
                        call.sendHeaders(GrpcWire.metadata(answer.metadata()));
                        for (byte[] message : answer.messages()) {
                            call.sendMessage(message);
                        }
                        final int code = answer.statusCode() < 0 || answer.statusCode() > GrpcAnswer.MAX
                                ? Status.Code.UNKNOWN.value() : answer.statusCode();
                        call.close(Status.fromCodeValue(code).withDescription(answer.statusMessage()), new Metadata());
                    } catch (IllegalStateException exception) {
                        // The client went away while it was answered
                        LOGGER.debug("The gRPC call of {} ended before its answer was sent: {}", methodName, exception.getMessage());
                    }
                }
            };
        }
    }

    private static String address(final ServerCall<?, ?> call) {
        final SocketAddress address = call.getAttributes().get(Grpc.TRANSPORT_ATTR_REMOTE_ADDR);
        if (address instanceof InetSocketAddress internet && internet.getAddress() != null) {
            return internet.getAddress().getHostAddress();
        }
        return address == null ? null : address.toString();
    }
}
