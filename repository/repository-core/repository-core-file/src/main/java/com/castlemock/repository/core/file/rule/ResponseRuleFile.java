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

package com.castlemock.repository.core.file.rule;

import com.castlemock.model.core.rule.ResponseRule;
import com.castlemock.model.core.rule.ResponseRuleSource;

import javax.xml.bind.annotation.XmlAccessType;
import javax.xml.bind.annotation.XmlAccessorType;
import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlRootElement;
import java.util.Date;
import java.util.List;
import java.util.Objects;

/**
 * A {@link ResponseRule} as it is stored in the file of its operation or method.
 */
@XmlRootElement(name = "responseRule")
@XmlAccessorType(XmlAccessType.NONE)
public class ResponseRuleFile {

    @XmlElement
    private String id;
    @XmlElement
    private ResponseRuleSource source;
    @XmlElement
    private String path;
    @XmlElement
    private String label;
    @XmlElement
    private String value;
    @XmlElement
    private String mockResponseId;
    @XmlElement
    private String createdBy;
    @XmlElement
    private Date created;

    private ResponseRuleFile() {
    }

    public static ResponseRuleFile of(final ResponseRule rule) {
        final ResponseRuleFile file = new ResponseRuleFile();
        file.id = rule.getId();
        file.source = rule.getSource();
        file.path = rule.getPath();
        file.label = rule.getLabel();
        file.value = rule.getValue();
        file.mockResponseId = rule.getMockResponseId();
        file.createdBy = rule.getCreatedBy();
        file.created = rule.getCreated();
        return file;
    }

    public ResponseRule toRule() {
        return ResponseRule.builder()
                .id(id)
                .source(source)
                .path(path)
                .label(label)
                .value(value)
                .mockResponseId(mockResponseId)
                .createdBy(createdBy)
                .created(created)
                .build();
    }

    /** The rules of a stored file; an older file has none */
    public static List<ResponseRule> toRules(final List<ResponseRuleFile> files) {
        return files == null ? List.of() : files.stream().filter(Objects::nonNull).map(ResponseRuleFile::toRule).toList();
    }

    /** The rules as they are stored; null when there are none, so that a file without rules stays as it was */
    public static List<ResponseRuleFile> ofRules(final List<ResponseRule> rules) {
        return rules == null || rules.isEmpty() ? null : rules.stream().map(ResponseRuleFile::of).toList();
    }
}
