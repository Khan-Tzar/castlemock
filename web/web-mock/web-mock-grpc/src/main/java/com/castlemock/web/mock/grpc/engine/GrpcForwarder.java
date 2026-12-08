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

import com.castlemock.model.core.http.HttpHeader;
import io.grpc.CallOptions;
import io.grpc.ClientCall;
import io.grpc.ManagedChannel;
import io.grpc.Metadata;
import io.grpc.MethodDescriptor;
import io.grpc.Status;
import io.grpc.netty.shaded.io.grpc.netty.NettyChannelBuilder;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Calls the real server of a method that is forwarded or recorded.
 * <p>
 * The address is host:port. Without a scheme, or with grpc:// or http://, the call is made
 * in plain text; with grpcs:// or https:// it is made over TLS.
 *
 * @since 2.1
 */
@Component
public class GrpcForwarder {

    static final int SECONDS = 60;

    private final Map<String, ManagedChannel> channels = new ConcurrentHashMap<>();

    /**
     * @param stream True for a method that answers with a stream
     * @return What the server answered: its messages, its status and its metadata
     * @throws IllegalStateException When the server cannot be reached or does not answer in time
     */
    public GrpcAnswer call(final String endpoint, final String fullName, final byte[] request,
                           final List<HttpHeader> metadata, final boolean stream) {
        final ManagedChannel channel = channels.computeIfAbsent(endpoint, GrpcForwarder::channel);
        final ClientCall<byte[], byte[]> call = channel.newCall(GrpcWire.method(fullName,
                        stream ? MethodDescriptor.MethodType.SERVER_STREAMING : MethodDescriptor.MethodType.UNARY),
                CallOptions.DEFAULT.withDeadlineAfter(SECONDS, TimeUnit.SECONDS));
        final CompletableFuture<GrpcAnswer> done = new CompletableFuture<>();
        final List<byte[]> messages = Collections.synchronizedList(new ArrayList<>());
        final List<HttpHeader> headers = Collections.synchronizedList(new ArrayList<>());
        call.start(new ClientCall.Listener<>() {
            @Override
            public void onHeaders(final Metadata sent) {
                headers.addAll(GrpcWire.headers(sent));
            }

            @Override
            public void onMessage(final byte[] message) {
                messages.add(message);
                call.request(1);
            }

            @Override
            public void onClose(final Status status, final Metadata trailers) {
                if (status.getCode() == Status.Code.UNAVAILABLE || status.getCode() == Status.Code.DEADLINE_EXCEEDED) {
                    done.completeExceptionally(new IllegalStateException(status.getCode() + (status.getDescription() == null
                            ? "" : ": " + status.getDescription())));
                    return;
                }
                done.complete(new GrpcAnswer(List.copyOf(messages), status.getCode().value(), status.getDescription(),
                        List.copyOf(headers)));
            }
        }, GrpcWire.metadata(metadata.stream()
                .filter(entry -> !GrpcMockHandler.PROJECT_METADATA.equalsIgnoreCase(entry.getName()))
                .toList()));
        call.request(1);
        call.sendMessage(request);
        call.halfClose();
        try {
            return done.get(SECONDS + 5L, TimeUnit.SECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            call.cancel("interrupted", exception);
            throw new IllegalStateException("interrupted", exception);
        } catch (TimeoutException exception) {
            call.cancel("no answer in time", exception);
            throw new IllegalStateException("no answer in " + SECONDS + " s", exception);
        } catch (ExecutionException exception) {
            final Throwable cause = exception.getCause() == null ? exception : exception.getCause();
            throw new IllegalStateException(cause.getMessage(), cause);
        }
    }

    private static ManagedChannel channel(final String endpoint) {
        final String address = endpoint.strip();
        final boolean secure = address.startsWith("grpcs://") || address.startsWith("https://");
        final String target = address.replaceFirst("^[a-z]+://", "").replaceFirst("/+$", "");
        final NettyChannelBuilder builder = NettyChannelBuilder.forTarget(target);
        if (!secure) {
            builder.usePlaintext();
        }
        return builder.build();
    }

    @PreDestroy
    public void stop() {
        channels.values().forEach(ManagedChannel::shutdownNow);
        channels.clear();
    }
}
