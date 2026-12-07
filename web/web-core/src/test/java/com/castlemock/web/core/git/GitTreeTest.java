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


package com.castlemock.web.core.git;

import com.castlemock.repository.history.RepositoryChangeListener.State;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GitTreeTest {

    @TempDir
    Path folder;

    private GitTree tree;

    static State soapProject(final String id, final String name) {
        return new State("<soapProject><id>" + id + "</id><name>" + name + "</name></soapProject>", null);
    }

    static State port(final String id, final String name, final String projectId) {
        return new State("<soapPort><id>" + id + "</id><name>" + name + "</name><uri>" + name + "</uri><projectId>"
                + projectId + "</projectId></soapPort>", null);
    }

    static State operation(final String id, final String name, final String portId, final String more) {
        return new State("<soapOperation>\n  <id>" + id + "</id>\n  <name>" + name + "</name>\n  <portId>" + portId
                + "</portId>\n  <status>MOCKED</status>" + more + "\n</soapOperation>", null);
    }

    static State response(final String id, final String name, final String operationId, final String body) {
        return new State("<soapMockResponse><id>" + id + "</id><name>" + name + "</name><body>"
                + body.replace("&", "&amp;").replace("<", "&lt;") + "</body><operationId>" + operationId
                + "</operationId><status>ENABLED</status><httpStatusCode>200</httpStatusCode>"
                + "<httpHeader><name>X-One</name><value>1</value></httpHeader></soapMockResponse>", null);
    }

    static State restResponse(final String id, final String name, final String methodId, final String body) {
        return new State("<restMockResponse><id>" + id + "</id><name>" + name + "</name><body>" + body
                + "</body><methodId>" + methodId + "</methodId><status>ENABLED</status></restMockResponse>", null);
    }

    @BeforeEach
    void setUp() {
        tree = new GitTree(folder);
        tree.apply("SoapProjectFile", "p1", soapProject("p1", "Shop"));
        tree.apply("SoapPortFile", "po1", port("po1", "OrderPort", "p1"));
        tree.apply("SoapOperationFile", "o1", operation("o1", "GetOrder", "po1", ""));
    }

    private List<String> files() throws IOException {
        try (Stream<Path> all = Files.walk(folder)) {
            return all.filter(Files::isRegularFile).map(file -> folder.relativize(file).toString().replace('\\', '/')).sorted().toList();
        }
    }

    private String read(final String file) throws IOException {
        return Files.readString(folder.resolve(file));
    }

    @Test
    @DisplayName("A project is a folder with the structure of the project, and the body of a mock response is a file as it is")
    void structure() throws IOException {
        final String body = "<soap:Envelope xmlns:soap=\"http://schemas.xmlsoap.org/soap/envelope/\">\n  <soap:Body>1 & 2</soap:Body>\n</soap:Envelope>";
        assertEquals(GitTree.Result.WRITTEN, tree.apply("SoapMockResponseFile", "r1", response("r1", "Found", "o1", body)));

        assertEquals(List.of("soap/Shop/OrderPort/GetOrder/operation.xml",
                "soap/Shop/OrderPort/GetOrder/responses/Found.settings.xml",
                "soap/Shop/OrderPort/GetOrder/responses/Found.xml",
                "soap/Shop/OrderPort/port.xml",
                "soap/Shop/project.xml"), files());
        assertEquals(body, read("soap/Shop/OrderPort/GetOrder/responses/Found.xml"));
        final String settings = read("soap/Shop/OrderPort/GetOrder/responses/Found.settings.xml");
        assertFalse(settings.contains("<body>"), settings);
        assertTrue(settings.contains("  <id>r1</id>\n  <name>Found</name>\n"), settings);
        assertTrue(settings.contains("  <httpHeader>\n    <name>X-One</name>\n    <value>1</value>\n  </httpHeader>\n"), settings);
        assertEquals("Shop / OrderPort / GetOrder / Found", tree.path(GitTree.key("SoapMockResponseFile", "r1")));
    }

    @Test
    @DisplayName("The same object again writes nothing, and the counter of the mock calls is not a change")
    void sameAgain() {
        assertEquals(GitTree.Result.SAME, tree.apply("SoapOperationFile", "o1", operation("o1", "GetOrder", "po1", "")));
        assertEquals(GitTree.Result.SAME, tree.apply("SoapOperationFile", "o1",
                operation("o1", "GetOrder", "po1", "\n  <currentResponseSequenceIndex>7</currentResponseSequenceIndex>")));
        assertEquals(GitTree.Result.WRITTEN, tree.apply("SoapOperationFile", "o1",
                operation("o1", "GetOrder", "po1", "\n  <networkDelay>500</networkDelay>")));
    }

    @Test
    @DisplayName("The user and the password of an address are not written")
    void noSecretOfAnAddress() throws IOException {
        tree.apply("SoapOperationFile", "o1", operation("o1", "GetOrder", "po1",
                "\n  <forwardedEndpoint>https://robot:s3cret@backend.example.com/orders</forwardedEndpoint>"));
        final String settings = read("soap/Shop/OrderPort/GetOrder/operation.xml");
        assertFalse(settings.contains("s3cret"), settings);
        assertFalse(settings.contains("robot"), settings);
        assertTrue(settings.contains("<forwardedEndpoint>https://***@backend.example.com/orders</forwardedEndpoint>"), settings);
    }

    @Test
    @DisplayName("A new name moves the folder with everything in it")
    void renamed() throws IOException {
        tree.apply("SoapMockResponseFile", "r1", response("r1", "Found", "o1", "<a/>"));
        assertEquals(GitTree.Result.WRITTEN, tree.apply("SoapPortFile", "po1", port("po1", "Orders v2", "p1")));

        assertTrue(files().contains("soap/Shop/Orders v2/GetOrder/responses/Found.xml"), files().toString());
        assertFalse(Files.exists(folder.resolve("soap/Shop/OrderPort")));
        // What is inside is found at the new place
        assertEquals(GitTree.Result.WRITTEN, tree.apply("SoapMockResponseFile", "r1", response("r1", "Found", "o1", "<b/>")));
        assertEquals("<b/>", read("soap/Shop/Orders v2/GetOrder/responses/Found.xml"));
        assertEquals("Shop / Orders v2 / GetOrder / Found", tree.path(GitTree.key("SoapMockResponseFile", "r1")));
    }

    @Test
    @DisplayName("A mock response with a new name or another kind of body leaves no old file")
    void responseRenamed() throws IOException {
        tree.apply("RestProjectFile", "rp", new State("<restProject><id>rp</id><name>Api</name></restProject>", null));
        tree.apply("RestApplicationFile", "ra", new State("<restApplication><id>ra</id><name>v1</name><projectId>rp</projectId></restApplication>", null));
        tree.apply("RestResourceFile", "rr", new State("<restResource><id>rr</id><name>/orders/{id}</name><uri>/orders/{id}</uri><applicationId>ra</applicationId></restResource>", null));
        tree.apply("RestMethodFile", "rm", new State("<restMethod><id>rm</id><name>GET</name><resourceId>rr</resourceId></restMethod>", null));
        tree.apply("RestMockResponseFile", "r1", restResponse("r1", "OK", "rm", "{\"id\": 1}"));
        final String responses = "rest/Api/v1/orders_{id}/GET/responses/";
        assertTrue(files().contains(responses + "OK.json"), files().toString());

        tree.apply("RestMockResponseFile", "r1", restResponse("r1", "Order found", "rm", "plain text"));

        assertEquals(List.of(responses + "Order found.settings.xml", responses + "Order found.txt"),
                files().stream().filter(file -> file.startsWith(responses)).toList());
    }

    @Test
    @DisplayName("Two objects with the same name in one place get different files, and a name is made safe for a file system")
    void sameNameAndUnsafeName() throws IOException {
        tree.apply("SoapMockResponseFile", "r1", response("r1", "Found", "o1", "<a/>"));
        tree.apply("SoapMockResponseFile", "r2", response("r2", "found", "o1", "<b/>"));
        tree.apply("SoapMockResponseFile", "r3", response("r3", "a/b: c?", "o1", "<c/>"));
        tree.apply("SoapPortFile", "po2", port("po2", "resources", "p1"));

        final List<String> files = files();
        assertTrue(files.contains("soap/Shop/OrderPort/GetOrder/responses/Found.xml"), files.toString());
        assertTrue(files.contains("soap/Shop/OrderPort/GetOrder/responses/found-r2.xml"), files.toString());
        assertTrue(files.contains("soap/Shop/OrderPort/GetOrder/responses/a_b_ c_.xml"), files.toString());
        assertTrue(files.contains("soap/Shop/resources-po2/port.xml"), files.toString());
        assertEquals("fallback", GitTree.clean(" ../. ", "fallback"));
        assertEquals("a_settings", GitTree.clean("a.settings", "x"));
    }

    @Test
    @DisplayName("A WSDL of a project is a file with its own extension")
    void soapResource() throws IOException {
        tree.apply("SoapResourceFile", "w1", new State("<soapResource><id>w1</id><name>orders.wsdl</name><projectId>p1</projectId><type>WSDL</type></soapResource>",
                "<definitions/>"));
        assertTrue(files().containsAll(List.of("soap/Shop/resources/orders.settings.xml", "soap/Shop/resources/orders.wsdl")), files().toString());
        assertEquals("<definitions/>", read("soap/Shop/resources/orders.wsdl"));
    }

    @Test
    @DisplayName("A deleted object takes its files with it, and a deleted project everything in it")
    void deleted() throws IOException {
        tree.apply("SoapMockResponseFile", "r1", response("r1", "Found", "o1", "<a/>"));
        assertTrue(tree.remove(GitTree.key("SoapMockResponseFile", "r1")));
        assertFalse(Files.exists(folder.resolve("soap/Shop/OrderPort/GetOrder/responses")));
        assertFalse(tree.remove(GitTree.key("SoapMockResponseFile", "r1")));

        assertTrue(tree.remove(GitTree.key("SoapProjectFile", "p1")));
        assertEquals(List.of(), files());
        assertNull(tree.path(GitTree.key("SoapOperationFile", "o1")));
        assertEquals(0, tree.size());
    }

    @Test
    @DisplayName("An object whose parent is not there is not written")
    void noParent() {
        assertEquals(GitTree.Result.NO_PARENT, tree.apply("SoapMockResponseFile", "r9", response("r9", "Lost", "nowhere", "<a/>")));
    }

    @Test
    @DisplayName("The folder is read back: every object is found where it is, and what belongs to no object is deleted")
    void readBack() throws IOException {
        tree.apply("SoapMockResponseFile", "r1", response("r1", "Found", "o1", "<a/>"));
        tree.apply("SoapMockResponseFile", "r2", response("r2", "found", "o1", "<b/>"));
        Files.writeString(folder.resolve("soap/Shop/OrderPort/notes.txt"), "left by somebody");
        Files.writeString(folder.resolve("README.md"), "kept");
        final List<String> before = files();

        final GitTree again = new GitTree(folder);
        again.scan();

        assertEquals(5, again.size());
        assertEquals("Shop / OrderPort / GetOrder / found", again.path(GitTree.key("SoapMockResponseFile", "r2")));
        // The same objects again change nothing, and the second response keeps the name it got
        assertEquals(GitTree.Result.SAME, again.apply("SoapMockResponseFile", "r2", response("r2", "found", "o1", "<b/>")));
        assertEquals(GitTree.Result.SAME, again.apply("SoapPortFile", "po1", port("po1", "OrderPort", "p1")));
        assertEquals(before, files());
        assertTrue(again.prune(Set.of()));
        assertFalse(Files.exists(folder.resolve("soap/Shop/OrderPort/notes.txt")));
        assertTrue(Files.exists(folder.resolve("README.md")));
        assertFalse(again.prune(Set.of()));
    }
}
