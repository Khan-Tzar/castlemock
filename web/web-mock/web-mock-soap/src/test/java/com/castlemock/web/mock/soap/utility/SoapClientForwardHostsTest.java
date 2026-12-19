package com.castlemock.web.mock.soap.utility;

import com.castlemock.model.mock.soap.domain.SoapOperation;
import com.castlemock.model.mock.soap.domain.SoapOperationTestBuilder;
import com.castlemock.model.mock.soap.domain.SoapRequestTestBuilder;
import com.castlemock.web.core.forward.ForwardHosts;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.util.concurrent.atomic.AtomicInteger;

/** A SOAP operation is forwarded only to an allowed host (CASTLEMOCK-0073) */
public class SoapClientForwardHostsTest {

    private HttpServer server;
    private final AtomicInteger calls = new AtomicInteger();

    @BeforeEach
    public void setup() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            calls.incrementAndGet();
            exchange.getRequestBody().readAllBytes();
            final byte[] body = "<real/>".getBytes();
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    public void tearDown() {
        server.stop(0);
    }

    private SoapOperation operation() {
        return SoapOperationTestBuilder.builder()
                .forwardedEndpoint("http://127.0.0.1:" + server.getAddress().getPort() + "/service")
                .build();
    }

    @Test
    public void testWithoutTheSettingItIsForwardedAsBefore() {
        final SoapClient client = new SoapClient();
        Assertions.assertEquals("<real/>", client.getResponse(SoapRequestTestBuilder.builder().build(), operation()).orElseThrow().getBody().strip());
        Assertions.assertEquals(1, calls.get());
    }

    @Test
    public void testAHostThatIsNotAllowedIsNotCalled() {
        final SoapClient client = new SoapClient();
        client.setForwardHosts(new ForwardHosts("*.example.com"));
        final ForwardHosts.RefusedException refused = Assertions.assertThrows(ForwardHosts.RefusedException.class,
                () -> client.getResponse(SoapRequestTestBuilder.builder().build(), operation()));
        Assertions.assertTrue(refused.getMessage().contains("CASTLEMOCK_FORWARD_HOSTS"), refused.getMessage());
        Assertions.assertEquals(0, calls.get());

        client.setForwardHosts(new ForwardHosts("127.0.0.1"));
        Assertions.assertEquals("<real/>", client.getResponse(SoapRequestTestBuilder.builder().build(), operation()).orElseThrow().getBody().strip());
        Assertions.assertEquals(1, calls.get());
    }
}
