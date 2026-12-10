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


package com.castlemock.web.core.help;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class HelpStoreTest {

    private static final String TEXT = String.join("\n",
            "Text before the first section is left out",
            "# Projects",
            "## REST projects {#rest-projects}",
            "keywords: openapi, swagger",
            "A REST project.",
            "",
            "```",
            "# a comment of a script, not a group",
            "## not a section {#nope}",
            "curl http://localhost:8080/castlemock/mock/rest",
            "```",
            "### Resources",
            "- one",
            "## SOAP projects {#soap-projects}",
            "From a WSDL, see [REST](help:rest-projects).",
            "# Administration",
            "## Backup {#backup}",
            "keywords: are not on the first line",
            "",
            "keywords: this is text",
            "");

    @Test
    public void testSectionsGroupsAndKeywords() {
        final List<Help.Section> sections = HelpStore.parse(TEXT);
        Assertions.assertEquals(List.of("rest-projects", "soap-projects", "backup"), sections.stream().map(Help.Section::id).toList());
        Assertions.assertEquals(List.of("Projects", "Projects", "Administration"), sections.stream().map(Help.Section::group).toList());
        Assertions.assertEquals("REST projects", sections.get(0).title());
        Assertions.assertEquals("openapi, swagger", sections.get(0).keywords());
        Assertions.assertEquals("", sections.get(1).keywords());
        Assertions.assertEquals("From a WSDL, see [REST](help:rest-projects).", sections.get(1).markdown());
    }

    @Test
    public void testACodeBlockIsTextOfItsSection() {
        final String markdown = HelpStore.parse(TEXT).get(0).markdown();
        Assertions.assertTrue(markdown.startsWith("A REST project."), markdown);
        Assertions.assertTrue(markdown.contains("# a comment of a script, not a group\n## not a section {#nope}\ncurl "), markdown);
        Assertions.assertTrue(markdown.endsWith("### Resources\n- one"), markdown);
    }

    @Test
    public void testKeywordsOnlyRightAfterTheHeading() {
        final Help.Section backup = HelpStore.parse(TEXT).get(2);
        Assertions.assertEquals("are not on the first line", backup.keywords());
        Assertions.assertEquals("keywords: this is text", backup.markdown());
    }

    @Test
    public void testNoHelpIsAnEmptyList() {
        Assertions.assertTrue(new HelpStore("2.4", "").read().sections().isEmpty());
        Assertions.assertEquals("2.4", new HelpStore(" 2.4 ", "").read().version());
    }

    @Test
    public void testTheHelpThatComesWithTheApplication() {
        final List<Help.Section> sections = new HelpStore("2.4").read().sections();
        Assertions.assertTrue(sections.size() >= 20, "sections: " + sections.size());
        final Set<String> ids = new HashSet<>();
        for (final Help.Section section : sections) {
            Assertions.assertTrue(ids.add(section.id()), "the id " + section.id() + " is used twice");
            Assertions.assertFalse(section.title().isBlank(), section.id());
            Assertions.assertFalse(section.group().isBlank(), section.id());
            Assertions.assertFalse(section.markdown().isBlank(), section.id());
        }
        // The pages link to these sections
        for (final String id : List.of("message-queue-projects", "grpc-projects", "callbacks", "advanced-templates",
                "a-response-only-for-your-test", "received-requests")) {
            Assertions.assertTrue(ids.contains(id), id);
        }
        final Pattern link = Pattern.compile("\\]\\(([^)]*)\\)");
        final Pattern address = Pattern.compile("https?://([A-Za-z0-9.-]+)");
        for (final Help.Section section : sections) {
            final Matcher links = link.matcher(section.markdown());
            while (links.find()) {
                final String target = links.group(1);
                // A ]( inside an example is not a link of the help
                if (target.startsWith("help:")) {
                    Assertions.assertTrue(ids.contains(target.substring(5)), section.id() + " links to " + target);
                } else {
                    Assertions.assertFalse(target.startsWith("http"), section.id() + " has an outside link: " + target);
                }
            }
            // The help needs no internet: an address in it is an example
            final Matcher addresses = address.matcher(section.markdown());
            while (addresses.find()) {
                final String host = addresses.group(1);
                Assertions.assertTrue(host.equals("localhost") || host.equals("example.com") || host.endsWith(".example.com")
                        || host.equals("example.org") || host.endsWith(".example.org") || host.matches("[0-9.]+"),
                        section.id() + " names the outside address " + host);
            }
            Assertions.assertFalse(section.markdown().toLowerCase().contains("github"), section.id());
        }
    }

    @Test
    public void testEveryHeadingOfTheFileHasAnId() {
        boolean code = false;
        for (final String line : HelpStore.readFile().split("\n")) {
            if (line.startsWith("```")) {
                code = !code;
            } else if (!code && line.startsWith("## ")) {
                Assertions.assertTrue(line.matches("## +.+ \\{#[a-z0-9][a-z0-9-]*}\\s*"), line);
            }
        }
        Assertions.assertFalse(code, "a code block of the help is not closed");
    }
}
