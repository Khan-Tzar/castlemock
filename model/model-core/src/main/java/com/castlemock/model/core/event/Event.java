/*
 * Copyright 2015 Karl Dahlgren
 *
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

package com.castlemock.model.core.event;

import java.util.Optional;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonPOJOBuilder;

import javax.xml.bind.annotation.XmlAccessType;
import javax.xml.bind.annotation.XmlAccessorType;
import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlRootElement;
import java.util.Date;
import java.util.Objects;

/**
 * The Event DTO is a DTO (Data transfer object) class for the event class
 * @author Karl Dahlgren
 * @since 1.0
 * @see Event
 */
@XmlRootElement
@XmlAccessorType(XmlAccessType.NONE)
@JsonDeserialize(builder = Event.Builder.class)
public abstract class Event {

    @XmlElement
    protected final String id;

    @XmlElement
    protected final String resourceName;

    @XmlElement
    protected final Date startDate;

    @XmlElement
    protected final Date endDate;

    /** The mark of the caller, or its address when the call had no mark. Not set for older events */
    @XmlElement
    @JsonInclude(JsonInclude.Include.NON_NULL)
    protected final String caller;

    /** What gave the response when it was not the strategy: the header of the request or a temporary response */
    @XmlElement
    @JsonInclude(JsonInclude.Include.NON_NULL)
    protected final String chosenBy;

    /** The fault that the mock played for this request, when it played one */
    @XmlElement
    @JsonInclude(JsonInclude.Include.NON_NULL)
    protected final String fault;

    /** What of the request did not match the definition of the project, one problem per line; only when the project is checked */
    @XmlElement
    @JsonInclude(JsonInclude.Include.NON_NULL)
    protected final String definition;

    /** The callbacks that the mock made after its answer, one per line with the result; only when the response has callbacks */
    @XmlElement
    @JsonInclude(JsonInclude.Include.NON_NULL)
    protected final String callbacks;

    protected Event(final Builder<?> builder){
        this.resourceName = Objects.requireNonNull(builder.resourceName, "resourceName");
        this.id = Objects.requireNonNull(builder.id, "id");
        this.startDate = Objects.requireNonNull(builder.startDate, "startDate");
        this.endDate = Objects.requireNonNull(builder.endDate, "endDate");
        this.caller = builder.caller;
        this.chosenBy = builder.chosenBy;
        this.fault = builder.fault;
        this.definition = builder.definition;
        this.callbacks = builder.callbacks;
    }

    public Optional<String> getCallbacks() {
        return Optional.ofNullable(callbacks);
    }

    public Optional<String> getDefinition() {
        return Optional.ofNullable(definition);
    }

    public Optional<String> getFault() {
        return Optional.ofNullable(fault);
    }

    public Optional<String> getCaller() {
        return Optional.ofNullable(caller);
    }

    public Optional<String> getChosenBy() {
        return Optional.ofNullable(chosenBy);
    }


    public String getId() {
        return id;
    }

    public String getResourceName() {
        return resourceName;
    }

    public Date getStartDate() {
        return startDate;
    }

    public Date getEndDate() {
        return endDate;
    }

    @JsonPOJOBuilder(withPrefix = "")
    @SuppressWarnings("unchecked")
    public static class Builder<B extends Builder<B>> {

        private String id;
        private String resourceName;
        private Date startDate;
        private Date endDate;
        private String caller;
        private String chosenBy;
        private String fault;
        private String definition;
        private String callbacks;

        protected Builder() {
        }

        public B id(final String id) {
            this.id = id;
            return (B) this;
        }

        public B resourceName(final String resourceName) {
            this.resourceName = resourceName;
            return (B) this;
        }

        public B startDate(final Date startDate) {
            this.startDate = startDate;
            return (B) this;
        }

        public B endDate(final Date endDate) {
            this.endDate = endDate;
            return (B) this;
        }

        public B caller(final String caller) {
            this.caller = caller;
            return (B) this;
        }

        public B chosenBy(final String chosenBy) {
            this.chosenBy = chosenBy;
            return (B) this;
        }

        public B fault(final String fault) {
            this.fault = fault;
            return (B) this;
        }

        public B definition(final String definition) {
            this.definition = definition;
            return (B) this;
        }

        public B callbacks(final String callbacks) {
            this.callbacks = callbacks;
            return (B) this;
        }

    }
}
