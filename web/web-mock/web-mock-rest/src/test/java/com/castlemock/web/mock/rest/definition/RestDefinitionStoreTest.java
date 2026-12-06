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


package com.castlemock.web.mock.rest.definition;

import com.castlemock.model.mock.rest.RestDefinitionType;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public class RestDefinitionStoreTest {

    private static final String API = "openapi: 3.0.3\ninfo: {title: A, version: '1'}\npaths:\n  /a:\n    get:\n      responses:\n        '200': {description: ok}\n";

    @Test
    public void aFileIsKeptAndAFileWithTheSameNameReplacesIt(@TempDir final Path folder) {
        final RestDefinitionStore store = new RestDefinitionStore(folder.toString());
        final long before = store.version("p1");
        final RestDefinitionStore.Entry first = store.keep("p1", "C:\\work\\shop.yaml", RestDefinitionType.OPENAPI, API, "ann");
        Assertions.assertEquals("shop.yaml", first.name());
        Assertions.assertNotEquals(before, store.version("p1"));
        Assertions.assertEquals(API, store.content("p1", first.id()).orElseThrow());

        final RestDefinitionStore.Entry second = store.keep("p1", "SHOP.yaml", RestDefinitionType.OPENAPI, API + "# newer\n", "bob");
        Assertions.assertEquals(first.id(), second.id());
        Assertions.assertEquals(1, store.list("p1").size());
        Assertions.assertEquals("bob", store.list("p1").get(0).username());
        Assertions.assertTrue(store.content("p1", first.id()).orElseThrow().endsWith("# newer\n"));
        Assertions.assertEquals(List.of(), store.list("p2"));

        // Another object on the same folder is the server after a restart
        final RestDefinitionStore restarted = new RestDefinitionStore(folder.toString());
        Assertions.assertEquals(1, restarted.list("p1").size());
        Assertions.assertTrue(restarted.content("p1", first.id()).isPresent());
    }

    @Test
    public void filesAreDeletedOneByOneAndWithTheProject(@TempDir final Path folder) {
        final RestDefinitionStore store = new RestDefinitionStore(folder.toString());
        final RestDefinitionStore.Entry a = store.keep("p1", "a.yaml", RestDefinitionType.OPENAPI, API, "ann");
        store.keep("p1", "b.json", RestDefinitionType.SWAGGER, "{}", "ann");
        Assertions.assertTrue(store.delete("p1", a.id()));
        Assertions.assertFalse(store.delete("p1", a.id()));
        Assertions.assertTrue(store.content("p1", a.id()).isEmpty());
        Assertions.assertEquals(1, store.list("p1").size());
        store.deleteProject("p1");
        Assertions.assertEquals(List.of(), store.list("p1"));
        Assertions.assertFalse(Files.exists(folder.resolve("rest-definition").resolve("p1")));
    }

    @Test
    public void whatCannotBeKeptIsRefusedWithTheReasonAndNoPathLeavesTheFolder(@TempDir final Path folder) {
        final RestDefinitionStore store = new RestDefinitionStore(folder.toString());
        Assertions.assertThrows(RestDefinitionStore.Refused.class, () -> store.keep("../x", "a.yaml", RestDefinitionType.OPENAPI, API, "ann"));
        Assertions.assertThrows(RestDefinitionStore.Refused.class, () -> store.keep("p1", "a.yaml", RestDefinitionType.OPENAPI, " ", "ann"));
        Assertions.assertThrows(RestDefinitionStore.Refused.class, () -> store.keep("p1", "a.yaml", RestDefinitionType.OPENAPI,
                "x".repeat(RestDefinitionStore.MAX_BYTES + 1), "ann"));
        for (int index = 0; index < RestDefinitionStore.MAX_FILES; index++) {
            store.keep("p1", "f" + index + ".yaml", RestDefinitionType.OPENAPI, API, "ann");
        }
        Assertions.assertTrue(Assertions.assertThrows(RestDefinitionStore.Refused.class,
                () -> store.keep("p1", "one-more.yaml", RestDefinitionType.OPENAPI, API, "ann")).getMessage().contains("20 definition files"));
        Assertions.assertTrue(store.content("p1", "../index").isEmpty());
        Assertions.assertEquals(List.of(), store.list("../p1"));
    }

    @Test
    public void theCheckSeesAChangeOfTheFilesAtOnce() {
        final RestDefinitionStore store = new RestDefinitionStore();
        final RestDefinitionCheck check = new RestDefinitionCheck(store);
        Assertions.assertFalse(check.of("p1").usable());
        final RestDefinitionStore.Entry entry = store.keep("p1", "a.yaml", RestDefinitionType.OPENAPI, API, "ann");
        Assertions.assertTrue(check.of("p1").usable());
        Assertions.assertSame(check.of("p1"), check.of("p1"));
        store.delete("p1", entry.id());
        Assertions.assertFalse(check.of("p1").usable());
    }

}
