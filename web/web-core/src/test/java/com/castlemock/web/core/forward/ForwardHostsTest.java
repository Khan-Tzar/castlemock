package com.castlemock.web.core.forward;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

/** The hosts that a mock may forward to (CASTLEMOCK-0073) */
public class ForwardHostsTest {

    @Test
    public void testWithoutTheSettingEveryHostIsAllowed() {
        for (ForwardHosts hosts : new ForwardHosts[]{new ForwardHosts(), new ForwardHosts(null), new ForwardHosts(""), new ForwardHosts(" , ")}) {
            Assertions.assertFalse(hosts.isLimited());
            Assertions.assertNull(hosts.refused("http://169.254.169.254/latest/meta-data"));
            Assertions.assertNull(hosts.refused("localhost:9090"));
            Assertions.assertNull(hosts.refused("not an address at all"));
        }
    }

    @Test
    public void testOnlyTheNamedHostsAreAllowed() {
        final ForwardHosts hosts = new ForwardHosts("api.example.com, Backend:8443 ;*.test.example.com\n10.0.0.5");
        Assertions.assertTrue(hosts.isLimited());
        Assertions.assertEquals(java.util.List.of("api.example.com", "backend:8443", "*.test.example.com", "10.0.0.5"), hosts.getHosts());

        Assertions.assertNull(hosts.refused("http://api.example.com/orders"));
        Assertions.assertNull(hosts.refused("https://API.example.com:9443/orders?x=1"));
        Assertions.assertNull(hosts.refused(" http://10.0.0.5:8080 "));
        Assertions.assertNull(hosts.refused("https://backend:8443/soap"));
        Assertions.assertNull(hosts.refused("http://a.test.example.com/"));
        Assertions.assertNull(hosts.refused("http://b.a.test.example.com/"));

        Assertions.assertNotNull(hosts.refused("http://backend/soap"));
        Assertions.assertNotNull(hosts.refused("https://backend:8444/soap"));
        Assertions.assertNotNull(hosts.refused("http://test.example.com/"));
        Assertions.assertNotNull(hosts.refused("http://eviltest.example.com.attacker.org/"));
        Assertions.assertNotNull(hosts.refused("http://169.254.169.254/latest/meta-data"));
        Assertions.assertNotNull(hosts.refused("http://localhost:8080/castlemock/api/rest/core/user"));
        Assertions.assertNotNull(hosts.refused("http://10.0.0.50/"));
    }

    /** An address that only looks like an allowed one */
    @Test
    public void testAddressesThatHideTheirHost() {
        final ForwardHosts hosts = new ForwardHosts("api.example.com");
        // The allowed name as the user of the URL, the real host after the @
        Assertions.assertNotNull(hosts.refused("http://api.example.com@internal.local/"));
        Assertions.assertNotNull(hosts.refused("http://api.example.com:80@internal.local/"));
        Assertions.assertNotNull(hosts.refused("http://internal.local/?api.example.com"));
        Assertions.assertNotNull(hosts.refused("http://internal.local#api.example.com"));
        Assertions.assertNotNull(hosts.refused("http://api.example.com.internal.local/"));
        // What cannot be read is not forwarded
        Assertions.assertNotNull(hosts.refused("http://api.example.com\\@internal.local/"));
        Assertions.assertNotNull(hosts.refused("http:///path"));
        Assertions.assertNotNull(hosts.refused("file:///etc/passwd"));
        Assertions.assertNotNull(hosts.refused("not an address at all"));
    }

    @Test
    public void testGrpcAddresses() {
        final ForwardHosts hosts = new ForwardHosts("grpc.example.com:9090, other.example.com, [::1]");
        Assertions.assertNull(hosts.refused("grpc.example.com:9090"));
        Assertions.assertNull(hosts.refused("grpcs://grpc.example.com:9090"));
        Assertions.assertNull(hosts.refused("other.example.com:50051"));
        Assertions.assertNull(hosts.refused("[::1]:9090"));
        Assertions.assertNotNull(hosts.refused("grpc.example.com:9091"));
        Assertions.assertNotNull(hosts.refused("localhost:9090"));
        // A name resolver of gRPC with its own form of address
        Assertions.assertNotNull(hosts.refused("dns:///internal.local:9090"));
        Assertions.assertNotNull(hosts.refused("unix:/var/run/x.sock"));
    }

    /** A service of docker compose: an underscore in the name */
    @Test
    public void testANameWithAnUnderscore() {
        final ForwardHosts hosts = new ForwardHosts("real_backend, other_one:8080");
        Assertions.assertNull(hosts.refused("http://real_backend:8080/api"));
        Assertions.assertNull(hosts.refused("http://other_one:8080/api"));
        Assertions.assertNull(hosts.refused("real_backend:9090"));
        Assertions.assertNotNull(hosts.refused("http://other_one:8081/api"));
        Assertions.assertNotNull(hosts.refused("http://real_backend@internal_one/api"));
        Assertions.assertNotNull(hosts.refused("http://internal_one/api"));
    }

    @Test
    public void testTheStarAllowsEveryHostButKeepsTheListVisible() {
        final ForwardHosts hosts = new ForwardHosts("*");
        Assertions.assertTrue(hosts.isLimited());
        Assertions.assertNull(hosts.refused("http://anything.local/"));
    }

    /** The reason is written for the user: it names the host, the allowed hosts and the setting */
    @Test
    public void testTheReasonSaysWhatToDo() {
        final String reason = new ForwardHosts("api.example.com, *.test.example.com").refused("http://internal.local:8080/x?token=secret");
        Assertions.assertTrue(reason.contains("internal.local"), reason);
        Assertions.assertTrue(reason.contains("api.example.com, *.test.example.com"), reason);
        Assertions.assertTrue(reason.contains("CASTLEMOCK_FORWARD_HOSTS"), reason);
        Assertions.assertFalse(reason.contains("secret"), reason);
    }
}
