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

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import org.junit.jupiter.api.io.TempDir;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManagerFactory;
import java.io.InputStream;
import java.net.ServerSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.util.Base64;

class GrpcMockServerTest {

    @Test
    void stopLeavesNoThreadOfGrpcBehind() throws Exception {
        final int port;
        try (ServerSocket socket = new ServerSocket(0)) {
            port = socket.getLocalPort();
        }
        final GrpcMockServer server = new GrpcMockServer(port, Mockito.mock(GrpcMockHandler.class));
        server.start();
        Assertions.assertEquals(port, server.getPort());
        Assertions.assertTrue(GrpcMockServer.sharedThreadAlive(), "the server runs on threads of gRPC");

        server.stop();

        Assertions.assertEquals(0, server.getPort());
        Assertions.assertFalse(GrpcMockServer.sharedThreadAlive(), GrpcMockServerTest::grpcThreads);
    }

    @Test
    void stopDoesNothingWhenThePortIsOff() {
        final GrpcMockServer server = new GrpcMockServer(0, Mockito.mock(GrpcMockHandler.class));
        server.start();
        server.stop();
        Assertions.assertEquals(0, server.getPort());
    }

    /** CASTLEMOCK-0065: with a certificate and its key the port speaks TLS, and HTTP/2 over it */
    @Test
    void theCallsAreTakenWithTlsWhenACertificateIsSet(@TempDir final Path directory) throws Exception {
        final Path store = directory.resolve("server.p12");
        final Process keytool = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "keytool").toString(),
                "-genkeypair", "-alias", "mock", "-keyalg", "RSA", "-keysize", "2048", "-validity", "2",
                "-dname", "CN=localhost", "-ext", "SAN=dns:localhost", "-storetype", "PKCS12",
                "-keystore", store.toString(), "-storepass", "changeit").inheritIO().start();
        Assertions.assertEquals(0, keytool.waitFor());
        final KeyStore keyStore = KeyStore.getInstance("PKCS12");
        try (InputStream input = Files.newInputStream(store)) {
            keyStore.load(input, "changeit".toCharArray());
        }
        final Path certificate = Files.writeString(directory.resolve("server.crt"),
                pem("CERTIFICATE", keyStore.getCertificate("mock").getEncoded()));
        final Path key = Files.writeString(directory.resolve("server.key"),
                pem("PRIVATE KEY", keyStore.getKey("mock", "changeit".toCharArray()).getEncoded()));

        final GrpcMockServer server = new GrpcMockServer(freePort(), certificate.toString(), key.toString(),
                Mockito.mock(GrpcMockHandler.class));
        server.start();
        try {
            Assertions.assertTrue(server.getPort() > 0);
            Assertions.assertTrue(server.isTls());

            final KeyStore trusted = KeyStore.getInstance(KeyStore.getDefaultType());
            trusted.load(null, null);
            trusted.setCertificateEntry("mock", keyStore.getCertificate("mock"));
            final TrustManagerFactory trust = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            trust.init(trusted);
            final SSLContext context = SSLContext.getInstance("TLS");
            context.init(null, trust.getTrustManagers(), null);
            try (SSLSocket socket = (SSLSocket) context.getSocketFactory().createSocket("localhost", server.getPort())) {
                final SSLParameters parameters = socket.getSSLParameters();
                parameters.setApplicationProtocols(new String[]{"h2"});
                socket.setSSLParameters(parameters);
                socket.startHandshake();
                Assertions.assertEquals("h2", socket.getApplicationProtocol());
                Assertions.assertEquals("CN=localhost",
                        ((java.security.cert.X509Certificate) socket.getSession().getPeerCertificates()[0]).getSubjectX500Principal().getName());
            }
        } finally {
            server.stop();
        }
        Assertions.assertFalse(server.isTls());
        // A stop with TLS leaves no thread behind either (CASTLEMOCK-0007)
        Assertions.assertFalse(GrpcMockServer.sharedThreadAlive(), GrpcMockServerTest::grpcThreads);
        Assertions.assertTrue(Thread.getAllStackTraces().keySet().stream()
                .noneMatch(thread -> thread.isAlive() && thread.getName().equals("castlemock-grpc-tls")));
    }

    @Test
    void halfATlsSettingDoesNotFallBackToPlainText(@TempDir final Path directory) throws Exception {
        final Path certificate = Files.writeString(directory.resolve("server.crt"), "not read");
        // Only the certificate, only the key, and a key file that is not there
        for (final String[] files : new String[][]{{certificate.toString(), ""}, {"", certificate.toString()},
                {certificate.toString(), directory.resolve("missing.key").toString()}}) {
            final GrpcMockServer server = new GrpcMockServer(freePort(), files[0], files[1], Mockito.mock(GrpcMockHandler.class));
            server.start();
            Assertions.assertEquals(0, server.getPort());
            Assertions.assertFalse(server.isTls());
            server.stop();
        }
        // Without the two settings it is plain text, as before
        final GrpcMockServer plain = new GrpcMockServer(freePort(), " ", null, Mockito.mock(GrpcMockHandler.class));
        plain.start();
        Assertions.assertTrue(plain.getPort() > 0);
        Assertions.assertFalse(plain.isTls());
        plain.stop();
    }

    private static String grpcThreads() {
        return "threads of gRPC that are still alive: " + Thread.getAllStackTraces().entrySet().stream()
                .filter(entry -> entry.getKey().isAlive() && entry.getKey().getName().startsWith("grpc-"))
                .map(entry -> entry.getKey().getName() + " at "
                        + java.util.Arrays.stream(entry.getValue()).limit(6).map(String::valueOf).toList())
                .toList();
    }

    private static int freePort() throws Exception {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    private static String pem(final String type, final byte[] content) {
        return "-----BEGIN " + type + "-----\n"
                + Base64.getMimeEncoder(64, new byte[]{'\n'}).encodeToString(content)
                + "\n-----END " + type + "-----\n";
    }
}
