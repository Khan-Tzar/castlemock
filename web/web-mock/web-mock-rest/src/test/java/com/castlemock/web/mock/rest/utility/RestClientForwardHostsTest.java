package com.castlemock.web.mock.rest.utility;

import com.castlemock.model.mock.rest.domain.RestMethod;
import com.castlemock.model.mock.rest.domain.RestMethodTestBuilder;
import com.castlemock.model.mock.rest.domain.RestRequest;
import com.castlemock.model.mock.rest.domain.RestRequestTestBuilder;
import com.castlemock.web.core.forward.ForwardHosts;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.util.concurrent.atomic.AtomicInteger;

/** A REST method is forwarded only to an allowed host (CASTLEMOCK-0073) */
public class RestClientForwardHostsTest {

    private HttpServer server;
    private final AtomicInteger calls = new AtomicInteger();
    private final AtomicInteger secretCalls = new AtomicInteger();

    @BeforeEach
    public void setup() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            calls.incrementAndGet();
            if (exchange.getRequestURI().getPath().startsWith("/moved")) {
                // The allowed host sends the caller on to another address
                exchange.getResponseHeaders().add("Location", "http://127.0.0.1:" + server.getAddress().getPort() + "/secret");
                exchange.sendResponseHeaders(302, -1);
            } else {
                if (exchange.getRequestURI().getPath().startsWith("/secret")) {
                    secretCalls.incrementAndGet();
                }
                final byte[] body = "real".getBytes();
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
            }
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    public void tearDown() {
        server.stop(0);
    }

    private RestMethod method() {
        return RestMethodTestBuilder.builder()
                .forwardedEndpoint("http://127.0.0.1:" + server.getAddress().getPort())
                .build();
    }

    private static RestRequest request(final String uri) {
        return RestRequestTestBuilder.builder().uri(uri).httpMethod(com.castlemock.model.core.http.HttpMethod.GET).build();
    }

    @Test
    public void testWithoutTheSettingItIsForwardedAsBefore() {
        final RestClient client = new RestClient();
        Assertions.assertEquals("real", client.getResponse(request("/orders"), method()).orElseThrow().getBody().orElse("").strip());
        // And a redirect is followed, as before
        Assertions.assertEquals(200, client.getResponse(request("/moved"), method()).orElseThrow().getHttpStatusCode());
        Assertions.assertEquals(1, secretCalls.get());
    }

    @Test
    public void testAHostThatIsNotAllowedIsNotCalled() {
        final RestClient client = new RestClient();
        client.setForwardHosts(new ForwardHosts("api.example.com"));
        final ForwardHosts.RefusedException refused = Assertions.assertThrows(ForwardHosts.RefusedException.class,
                () -> client.getResponse(request("/orders"), method()));
        Assertions.assertTrue(refused.getMessage().contains("127.0.0.1"), refused.getMessage());
        Assertions.assertTrue(refused.getMessage().contains("CASTLEMOCK_FORWARD_HOSTS"), refused.getMessage());
        Assertions.assertEquals(0, calls.get());
    }

    @Test
    public void testAnAllowedHostIsCalledAndItsRedirectIsNotFollowed() {
        final RestClient client = new RestClient();
        client.setForwardHosts(new ForwardHosts("127.0.0.1:" + server.getAddress().getPort()));
        Assertions.assertEquals("real", client.getResponse(request("/orders"), method()).orElseThrow().getBody().orElse("").strip());
        // The redirect comes back as the answer; where it leads is not called
        Assertions.assertEquals(302, client.getResponse(request("/moved"), method()).orElseThrow().getHttpStatusCode());
        Assertions.assertEquals(0, secretCalls.get());
    }
}
