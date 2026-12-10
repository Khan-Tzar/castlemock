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


package com.castlemock.web.core.controller.rest;

import com.castlemock.web.core.whatsnew.WhatsNew;
import com.castlemock.web.core.whatsnew.WhatsNewStore;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

class WhatsNewCoreRestControllerTest {

    @TempDir
    Path directory;

    private WhatsNewCoreRestController controller;

    @BeforeEach
    void setup() {
        controller = new WhatsNewCoreRestController(new WhatsNewStore(directory.toString(), "2.2"));
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private static void login(final String username) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(username, "", List.of(new SimpleGrantedAuthority("READER"))));
    }

    @Test
    void testEachUserConfirmsForThemselves() {
        login("anna");
        final ResponseEntity<WhatsNew> first = controller.read();
        Assertions.assertEquals(HttpStatus.OK, first.getStatusCode());
        Assertions.assertEquals("2.2", first.getBody().version());
        Assertions.assertFalse(first.getBody().unseen().isEmpty());
        Assertions.assertEquals("2.2", first.getBody().unseen().get(0).version());

        Assertions.assertTrue(controller.seen().getBody().unseen().isEmpty());
        Assertions.assertTrue(controller.read().getBody().unseen().isEmpty());
        Assertions.assertFalse(controller.read().getBody().all().isEmpty());

        login("boris");
        Assertions.assertFalse(controller.read().getBody().unseen().isEmpty());
    }

    @Test
    void testTheNoteIsSavedAndShown() {
        login("admin");
        final ResponseEntity<?> saved = controller.note(new WhatsNewCoreRestController.Note(" Ask DevOps "));
        Assertions.assertEquals(HttpStatus.OK, saved.getStatusCode());
        Assertions.assertEquals(new WhatsNewCoreRestController.Note("Ask DevOps"), saved.getBody());
        login("anna");
        Assertions.assertEquals("Ask DevOps", controller.read().getBody().note());
    }

    @Test
    void testANoteThatIsTooLongIsRefused() {
        login("admin");
        final ResponseEntity<?> refused = controller.note(new WhatsNewCoreRestController.Note("x".repeat(WhatsNewStore.MAX_NOTE + 1)));
        Assertions.assertEquals(HttpStatus.BAD_REQUEST, refused.getStatusCode());
        Assertions.assertTrue(((Map<?, ?>) refused.getBody()).get("message").toString().contains("2000"));
        Assertions.assertEquals("", controller.read().getBody().note());
    }
}
