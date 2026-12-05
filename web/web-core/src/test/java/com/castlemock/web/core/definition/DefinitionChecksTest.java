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


package com.castlemock.web.core.definition;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class DefinitionChecksTest {

    @Test
    public void aProjectWithoutASettingIsNotChecked() {
        final DefinitionChecks checks = new DefinitionChecks();
        Assertions.assertEquals(DefinitionChecks.Mode.OFF, checks.mode("SOAP", "abc123"));
        Assertions.assertEquals(DefinitionChecks.Mode.OFF, checks.mode(null, null));
    }

    @Test
    public void theSettingIsKeptPerKindAndProjectAndSurvivesARestart(@TempDir final Path folder) throws Exception {
        final DefinitionChecks checks = new DefinitionChecks(folder.toString());
        checks.set("soap", "abc123", DefinitionChecks.Mode.REFUSE);
        checks.set("REST", "abc123", DefinitionChecks.Mode.WARN);
        Assertions.assertEquals(DefinitionChecks.Mode.REFUSE, checks.mode("SOAP", "abc123"));
        Assertions.assertEquals(DefinitionChecks.Mode.WARN, checks.mode("REST", "abc123"));
        Assertions.assertEquals(DefinitionChecks.Mode.OFF, checks.mode("SOAP", "other"));

        final DefinitionChecks restarted = new DefinitionChecks(folder.toString());
        Assertions.assertEquals(DefinitionChecks.Mode.REFUSE, restarted.mode("SOAP", "abc123"));
        restarted.set("SOAP", "abc123", DefinitionChecks.Mode.OFF);
        Assertions.assertEquals(DefinitionChecks.Mode.OFF, new DefinitionChecks(folder.toString()).mode("SOAP", "abc123"));
        Assertions.assertFalse(Files.readString(folder.resolve("definition-checks.json")).contains("SOAP:abc123"));
    }

    @Test
    public void aFileThatCannotBeReadMeansThatNothingIsChecked(@TempDir final Path folder) throws Exception {
        Files.writeString(folder.resolve("definition-checks.json"), "{ broken");
        Assertions.assertEquals(DefinitionChecks.Mode.OFF, new DefinitionChecks(folder.toString()).mode("SOAP", "abc123"));
    }

    @Test
    public void aWrongValueIsRefusedWithTheReason() {
        final DefinitionChecks checks = new DefinitionChecks();
        Assertions.assertThrows(IllegalArgumentException.class, () -> checks.set("FTP", "abc123", DefinitionChecks.Mode.WARN));
        Assertions.assertThrows(IllegalArgumentException.class, () -> checks.set("SOAP", "../abc", DefinitionChecks.Mode.WARN));
        Assertions.assertThrows(IllegalArgumentException.class, () -> checks.set("SOAP", "abc123", null));
    }

    @Test
    public void theTextOfAnEventHoldsTheFirstProblemsOnly() {
        Assertions.assertNull(DefinitionChecks.text(List.of()));
        Assertions.assertEquals("one\ntwo", DefinitionChecks.text(List.of("one", "two")));
        final List<String> many = new ArrayList<>();
        for (int index = 0; index < DefinitionChecks.MAX_PROBLEMS + 3; index++) {
            many.add("problem " + index);
        }
        final String text = DefinitionChecks.text(many);
        Assertions.assertEquals(DefinitionChecks.MAX_PROBLEMS + 1, text.split("\n").length);
        Assertions.assertTrue(text.endsWith("... and 3 more"));
        Assertions.assertTrue(DefinitionChecks.text(List.of("x".repeat(1000))).length() < 500);
    }

}
