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

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The help that comes with the application: one file, /castlemock/help.md, read once at the start.
 * A line "# Group" starts a group of the table of contents, a line "## Title {#id}" starts a section,
 * and a line "keywords: ..." right after it gives more words for the search. Lines inside a fenced
 * code block are text of their section, whatever they start with.
 */
@Component
public class HelpStore {

    private static final Logger LOGGER = LoggerFactory.getLogger(HelpStore.class);
    private static final String FILE = "/castlemock/help.md";
    private static final Pattern SECTION = Pattern.compile("## +(.+?) *\\{#([a-z0-9][a-z0-9-]*)}\\s*");
    private static final Pattern GROUP = Pattern.compile("# +(.+?)\\s*");
    private static final String KEYWORDS = "keywords:";

    private final Help help;

    @Autowired
    public HelpStore(@Value("${app.version:Undefined}") final String version) {
        this(version, readFile());
    }

    HelpStore(final String version, final String text) {
        this.help = new Help(version == null ? "" : version.trim(), parse(text));
    }

    public Help read() {
        return help;
    }

    static List<Help.Section> parse(final String text) {
        final List<Help.Section> sections = new ArrayList<>();
        String group = "";
        String id = null;
        String title = null;
        String keywords = "";
        StringBuilder body = new StringBuilder();
        boolean code = false;
        boolean first = false;
        for (final String line : text.replace("\r\n", "\n").split("\n", -1)) {
            if (line.startsWith("```")) {
                code = !code;
            }
            final Matcher section = code ? null : SECTION.matcher(line);
            final Matcher newGroup = code ? null : GROUP.matcher(line);
            if (section != null && section.matches()) {
                add(sections, id, title, group, keywords, body);
                title = section.group(1);
                id = section.group(2);
                keywords = "";
                body = new StringBuilder();
                first = true;
            } else if (newGroup != null && newGroup.matches()) {
                add(sections, id, title, group, keywords, body);
                id = null;
                group = newGroup.group(1);
            } else if (id != null) {
                if (first && line.startsWith(KEYWORDS)) {
                    keywords = line.substring(KEYWORDS.length()).trim();
                } else {
                    body.append(line).append('\n');
                }
                first = false;
            }
        }
        add(sections, id, title, group, keywords, body);
        return List.copyOf(sections);
    }

    private static void add(final List<Help.Section> sections, final String id, final String title, final String group,
                            final String keywords, final StringBuilder body) {
        if (id != null) {
            sections.add(new Help.Section(id, title, group, keywords, body.toString().strip()));
        }
    }

    static String readFile() {
        try (InputStream input = HelpStore.class.getResourceAsStream(FILE)) {
            if (input == null) {
                LOGGER.warn("The help ({}) is missing, the Help page is empty", FILE);
                return "";
            }
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            LOGGER.warn("Unable to read the help ({}), the Help page is empty: {}", FILE, exception.toString());
            return "";
        }
    }
}
