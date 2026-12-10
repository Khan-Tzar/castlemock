/*
 Licensed under the Apache License, Version 2.0 (the "License");
 you may not use this file except in compliance with the License.
 You may obtain a copy of the License at

   http://www.apache.org/licenses/LICENSE-2.0

 Unless required by applicable law or agreed to in writing, software
 distributed under the License is distributed on an "AS IS" BASIS,
 WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 See the License for the specific language governing permissions and
 limitations under the License.
 */

import React from 'react'

/**
 * The address of a help section. The pages use the part of the address after #, so a section
 * is a page address of its own and can be opened in a new tab.
 */
export function helpAddress(sectionId) {
    return "#/web/help/" + encodeURIComponent(sectionId);
}

// `code`, **bold**, *italic* and [text](help:section-id); anything else is text
const INLINE = /(`[^`]+`)|(\*\*[^*]+\*\*)|(\*[^*\s][^*]*\*)|(\[[^\]]+\]\(help:[a-z0-9-]+\))/g;

function inline(text, keyPrefix) {
    const parts = [];
    let last = 0;
    let match;
    let index = 0;
    INLINE.lastIndex = 0;
    while ((match = INLINE.exec(text)) !== null) {
        if (match.index > last) {
            parts.push(text.substring(last, match.index));
        }
        const found = match[0];
        const key = keyPrefix + "-" + (index++);
        if (match[1]) {
            parts.push(<code key={key}>{found.substring(1, found.length - 1)}</code>);
        } else if (match[2]) {
            parts.push(<strong key={key}>{found.substring(2, found.length - 2)}</strong>);
        } else if (match[3]) {
            parts.push(<em key={key}>{found.substring(1, found.length - 1)}</em>);
        } else {
            const close = found.indexOf("](help:");
            parts.push(<a key={key} href={helpAddress(found.substring(close + 7, found.length - 1))}>{found.substring(1, close)}</a>);
        }
        last = match.index + found.length;
    }
    if (last < text.length) {
        parts.push(text.substring(last));
    }
    return parts;
}

/**
 * The text of a help section. It knows a small part of markdown: paragraphs, ### headings,
 * lists with - or 1., fenced code blocks and the inline marks above. Everything is shown as
 * text of the page; the help cannot add markup or outside links.
 */
export default function HelpMarkdown({markdown, idPrefix}) {
    const lines = (markdown || "").split("\n");
    const blocks = [];
    let paragraph = [];
    let list = null;
    const key = () => idPrefix + "-b" + blocks.length;

    const closeParagraph = () => {
        if (paragraph.length > 0) {
            blocks.push(<p key={key()}>{inline(paragraph.join(" "), key())}</p>);
            paragraph = [];
        }
    };
    const closeList = () => {
        if (list) {
            const items = list.items.map((item, index) => <li key={index}>{inline(item, key() + "-" + index)}</li>);
            blocks.push(list.ordered ? <ol key={key()}>{items}</ol> : <ul key={key()}>{items}</ul>);
            list = null;
        }
    };

    for (let index = 0; index < lines.length; index++) {
        const line = lines[index];
        if (line.startsWith("```")) {
            closeParagraph();
            closeList();
            const code = [];
            index++;
            while (index < lines.length && !lines[index].startsWith("```")) {
                code.push(lines[index]);
                index++;
            }
            blocks.push(<pre key={key()} className="help-code"><code>{code.join("\n")}</code></pre>);
            continue;
        }
        const bullet = /^- +(.*)$/.exec(line);
        const numbered = /^\d+\. +(.*)$/.exec(line);
        if (line.startsWith("### ")) {
            closeParagraph();
            closeList();
            blocks.push(<h4 key={key()} className="help-subheading">{inline(line.substring(4).trim(), key())}</h4>);
        } else if (bullet || numbered) {
            closeParagraph();
            const ordered = !!numbered;
            if (list && list.ordered !== ordered) {
                closeList();
            }
            if (!list) {
                list = {ordered: ordered, items: []};
            }
            list.items.push((bullet || numbered)[1]);
        } else if (line.trim() === "") {
            closeParagraph();
            closeList();
        } else if (list && /^\s+\S/.test(line)) {
            // An indented line continues the item before it
            list.items[list.items.length - 1] += " " + line.trim();
        } else {
            closeList();
            paragraph.push(line.trim());
        }
    }
    closeParagraph();
    closeList();
    return <div className="help-text">{blocks}</div>;
}
