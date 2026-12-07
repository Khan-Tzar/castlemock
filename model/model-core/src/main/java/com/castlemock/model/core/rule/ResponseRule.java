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

package com.castlemock.model.core.rule;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonPOJOBuilder;

import javax.xml.bind.annotation.XmlAccessType;
import javax.xml.bind.annotation.XmlAccessorType;
import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlRootElement;
import java.util.Date;
import java.util.Objects;

/**
 * A response by test data: a request whose value at the path is the value of the rule gets the
 * mock response of the rule, whether that response is switched on or not. Every other request is
 * answered as without the rule.
 */
@XmlRootElement
@XmlAccessorType(XmlAccessType.NONE)
@JsonDeserialize(builder = ResponseRule.Builder.class)
public class ResponseRule {

    @XmlElement
    private final String id;

    @XmlElement
    private final ResponseRuleSource source;

    /** The XPath, the JSON path or the name of the query parameter */
    @XmlElement
    private final String path;

    /** How the page names the field, for example Envelope/Body/getCustomer/ksvnumber */
    @XmlElement
    private final String label;

    @XmlElement
    private final String value;

    @XmlElement
    private final String mockResponseId;

    @XmlElement
    private final String createdBy;

    @XmlElement
    private final Date created;

    private ResponseRule(final Builder builder) {
        this.id = Objects.requireNonNull(builder.id, "id");
        this.source = Objects.requireNonNull(builder.source, "source");
        this.path = Objects.requireNonNull(builder.path, "path");
        this.label = builder.label == null || builder.label.isBlank() ? builder.path : builder.label;
        this.value = Objects.requireNonNull(builder.value, "value");
        this.mockResponseId = Objects.requireNonNull(builder.mockResponseId, "mockResponseId");
        this.createdBy = builder.createdBy;
        this.created = builder.created;
    }

    public String getId() {
        return id;
    }

    public ResponseRuleSource getSource() {
        return source;
    }

    public String getPath() {
        return path;
    }

    public String getLabel() {
        return label;
    }

    public String getValue() {
        return value;
    }

    public String getMockResponseId() {
        return mockResponseId;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public Date getCreated() {
        return created == null ? null : new Date(created.getTime());
    }

    /** The same field and the same value: the newer of two such rules replaces the older one */
    public boolean sameCase(final ResponseRule other) {
        return source == other.source && path.equals(other.path) && value.equals(other.value);
    }

    public Builder toBuilder() {
        return builder()
                .id(id)
                .source(source)
                .path(path)
                .label(label)
                .value(value)
                .mockResponseId(mockResponseId)
                .createdBy(createdBy)
                .created(created);
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        final ResponseRule that = (ResponseRule) o;
        return Objects.equals(id, that.id) && source == that.source && Objects.equals(path, that.path)
                && Objects.equals(label, that.label) && Objects.equals(value, that.value)
                && Objects.equals(mockResponseId, that.mockResponseId) && Objects.equals(createdBy, that.createdBy)
                && Objects.equals(created, that.created);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, source, path, label, value, mockResponseId, createdBy, created);
    }

    @Override
    public String toString() {
        return "ResponseRule{" +
                "id='" + id + '\'' +
                ", source=" + source +
                ", path='" + path + '\'' +
                ", value='" + value + '\'' +
                ", mockResponseId='" + mockResponseId + '\'' +
                '}';
    }

    public static Builder builder() {
        return new Builder();
    }

    @JsonPOJOBuilder(withPrefix = "")
    public static final class Builder {
        private String id;
        private ResponseRuleSource source;
        private String path;
        private String label;
        private String value;
        private String mockResponseId;
        private String createdBy;
        private Date created;

        private Builder() {
        }

        public Builder id(final String id) {
            this.id = id;
            return this;
        }

        public Builder source(final ResponseRuleSource source) {
            this.source = source;
            return this;
        }

        public Builder path(final String path) {
            this.path = path;
            return this;
        }

        public Builder label(final String label) {
            this.label = label;
            return this;
        }

        public Builder value(final String value) {
            this.value = value;
            return this;
        }

        public Builder mockResponseId(final String mockResponseId) {
            this.mockResponseId = mockResponseId;
            return this;
        }

        public Builder createdBy(final String createdBy) {
            this.createdBy = createdBy;
            return this;
        }

        public Builder created(final Date created) {
            this.created = created == null ? null : new Date(created.getTime());
            return this;
        }

        public ResponseRule build() {
            return new ResponseRule(this);
        }
    }
}
