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

import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.oas.models.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * A JSON value checked against a schema of an OpenAPI definition: the type, the required and the
 * unknown fields, lists of allowed values, lengths, ranges, patterns and the common formats.
 * The schema is the resolved one of the parser: references are already followed.
 *
 * @since 1.86
 */
final class JsonSchemaCheck {

    static final int MAX_PROBLEMS = 30;
    private static final int MAX_DEPTH = 40;

    private JsonSchemaCheck() {
    }

    /**
     * @param path Where the value is, for the message: $ for the whole body, $.customer.id for a field
     */
    static void check(final Schema<?> schema, final JsonNode value, final String path, final List<String> problems) {
        check(schema, value, path, problems, 0);
    }

    @SuppressWarnings("rawtypes")
    private static void check(final Schema<?> schema, final JsonNode value, final String path, final List<String> problems,
                              final int depth) {
        if (schema == null || value == null || problems.size() >= MAX_PROBLEMS || depth > MAX_DEPTH) {
            return;
        }
        final String type = type(schema);
        if (value.isNull()) {
            if (!Boolean.TRUE.equals(schema.getNullable()) && !(schema.getTypes() != null && schema.getTypes().contains("null"))
                    && type != null) {
                problems.add(path + ": null is not allowed, expected " + article(type));
            }
            return;
        }
        if (schema.getAllOf() != null) {
            for (Schema part : schema.getAllOf()) {
                check(part, value, path, problems, depth + 1);
            }
        }
        final List<Schema> alternatives = schema.getOneOf() != null ? schema.getOneOf() : schema.getAnyOf();
        if (alternatives != null && !alternatives.isEmpty()) {
            boolean matches = false;
            for (Schema alternative : alternatives) {
                final List<String> found = new ArrayList<>();
                check(alternative, value, path, found, depth + 1);
                if (found.isEmpty()) {
                    matches = true;
                    break;
                }
            }
            if (!matches) {
                problems.add(path + ": the value matches none of the " + alternatives.size() + " forms that the definition allows");
            }
        }
        if (schema.getEnum() != null && !schema.getEnum().isEmpty()) {
            final String text = value.isValueNode() ? value.asText() : value.toString();
            boolean allowed = false;
            for (Object item : schema.getEnum()) {
                if (item != null && (item.toString().equals(text) || same(item, value))) {
                    allowed = true;
                    break;
                }
            }
            if (!allowed) {
                problems.add(path + ": the value " + shown(value) + " is not one of " + schema.getEnum());
            }
        }
        if (type == null) {
            return;
        }
        switch (type) {
            case "object" -> object(schema, value, path, problems, depth);
            case "array" -> {
                if (!value.isArray()) {
                    problems.add(path + ": expected an array, found " + found(value));
                    return;
                }
                if (schema.getMinItems() != null && value.size() < schema.getMinItems()) {
                    problems.add(path + ": the array has " + value.size() + " items, at least " + schema.getMinItems() + " are expected");
                }
                if (schema.getMaxItems() != null && value.size() > schema.getMaxItems()) {
                    problems.add(path + ": the array has " + value.size() + " items, at most " + schema.getMaxItems() + " are allowed");
                }
                for (int index = 0; index < value.size(); index++) {
                    check(schema.getItems(), value.get(index), path + "[" + index + "]", problems, depth + 1);
                }
            }
            case "string" -> string(schema, value, path, problems);
            case "integer" -> {
                if (!value.isIntegralNumber() && !(value.isNumber() && value.decimalValue().stripTrailingZeros().scale() <= 0)) {
                    problems.add(path + ": expected an integer, found " + found(value));
                    return;
                }
                range(schema, value, path, problems);
            }
            case "number" -> {
                if (!value.isNumber()) {
                    problems.add(path + ": expected a number, found " + found(value));
                    return;
                }
                range(schema, value, path, problems);
            }
            case "boolean" -> {
                if (!value.isBoolean()) {
                    problems.add(path + ": expected a boolean, found " + found(value));
                }
            }
            default -> { }
        }
    }

    @SuppressWarnings("rawtypes")
    private static void object(final Schema<?> schema, final JsonNode value, final String path, final List<String> problems,
                               final int depth) {
        if (!value.isObject()) {
            problems.add(path + ": expected an object, found " + found(value));
            return;
        }
        if (schema.getRequired() != null) {
            for (String name : schema.getRequired()) {
                if (!value.has(name)) {
                    problems.add(path + ": the required field '" + name + "' is missing");
                }
            }
        }
        final Map<String, Schema> properties = schema.getProperties();
        final Object additional = schema.getAdditionalProperties();
        final Iterator<Map.Entry<String, JsonNode>> fields = value.properties().iterator();
        while (fields.hasNext()) {
            final Map.Entry<String, JsonNode> field = fields.next();
            final String here = path + "." + field.getKey();
            final Schema known = properties == null ? null : properties.get(field.getKey());
            if (known != null) {
                check(known, field.getValue(), here, problems, depth + 1);
            } else if (Boolean.FALSE.equals(additional)) {
                problems.add(path + ": the field '" + field.getKey() + "' is not in the definition");
            } else if (additional instanceof Schema<?> others) {
                check(others, field.getValue(), here, problems, depth + 1);
            }
        }
    }

    private static void string(final Schema<?> schema, final JsonNode value, final String path, final List<String> problems) {
        if (!value.isTextual()) {
            problems.add(path + ": expected a string, found " + found(value));
            return;
        }
        final String text = value.asText();
        final int length = text.codePointCount(0, text.length());
        if (schema.getMinLength() != null && length < schema.getMinLength()) {
            problems.add(path + ": the string has " + length + " characters, at least " + schema.getMinLength() + " are expected");
        }
        if (schema.getMaxLength() != null && length > schema.getMaxLength()) {
            problems.add(path + ": the string has " + length + " characters, at most " + schema.getMaxLength() + " are allowed");
        }
        if (schema.getPattern() != null) {
            try {
                if (!Pattern.compile(schema.getPattern()).matcher(text).find()) {
                    problems.add(path + ": the value " + shown(value) + " does not match the pattern " + schema.getPattern());
                }
            } catch (RuntimeException exception) {
                // A pattern of another regular expression dialect than the one of Java: not checked
            }
        }
        if (schema.getFormat() != null) {
            try {
                switch (schema.getFormat()) {
                    case "date" -> LocalDate.parse(text);
                    case "date-time" -> OffsetDateTime.parse(text);
                    case "uuid" -> {
                        if (text.length() != 36) {
                            throw new IllegalArgumentException();
                        }
                        UUID.fromString(text);
                    }
                    default -> { }
                }
            } catch (RuntimeException exception) {
                problems.add(path + ": the value " + shown(value) + " is not a " + schema.getFormat());
            }
        }
    }

    private static void range(final Schema<?> schema, final JsonNode value, final String path, final List<String> problems) {
        final BigDecimal number = value.decimalValue();
        final BigDecimal minimum = schema.getExclusiveMinimumValue() != null ? schema.getExclusiveMinimumValue() : schema.getMinimum();
        final BigDecimal maximum = schema.getExclusiveMaximumValue() != null ? schema.getExclusiveMaximumValue() : schema.getMaximum();
        final boolean aboveOnly = schema.getExclusiveMinimumValue() != null || Boolean.TRUE.equals(schema.getExclusiveMinimum());
        final boolean belowOnly = schema.getExclusiveMaximumValue() != null || Boolean.TRUE.equals(schema.getExclusiveMaximum());
        if (minimum != null && (aboveOnly ? number.compareTo(minimum) <= 0 : number.compareTo(minimum) < 0)) {
            problems.add(path + ": the value " + number.toPlainString() + " is " + (aboveOnly ? "not above " : "below ") + minimum.toPlainString());
        }
        if (maximum != null && (belowOnly ? number.compareTo(maximum) >= 0 : number.compareTo(maximum) > 0)) {
            problems.add(path + ": the value " + number.toPlainString() + " is " + (belowOnly ? "not below " : "above ") + maximum.toPlainString());
        }
        if ("int32".equals(schema.getFormat()) && (number.compareTo(BigDecimal.valueOf(Integer.MAX_VALUE)) > 0
                || number.compareTo(BigDecimal.valueOf(Integer.MIN_VALUE)) < 0)) {
            problems.add(path + ": the value " + number.toPlainString() + " does not fit the format int32");
        }
    }

    /** The type of the schema; an object when it only lists properties */
    static String type(final Schema<?> schema) {
        if (schema.getType() != null) {
            return schema.getType();
        }
        if (schema.getTypes() != null) {
            for (String type : schema.getTypes()) {
                if (!"null".equals(type)) {
                    return type;
                }
            }
        }
        if (schema.getProperties() != null && !schema.getProperties().isEmpty()) {
            return "object";
        }
        return schema.getItems() != null ? "array" : null;
    }

    private static boolean same(final Object item, final JsonNode value) {
        try {
            return value.isNumber() && new BigDecimal(item.toString()).compareTo(value.decimalValue()) == 0;
        } catch (NumberFormatException exception) {
            return false;
        }
    }

    private static String article(final String type) {
        return ("array".equals(type) || "object".equals(type) || "integer".equals(type) ? "an " : "a ") + type;
    }

    private static String found(final JsonNode value) {
        if (value.isObject()) {
            return "an object";
        }
        if (value.isArray()) {
            return "an array";
        }
        return (value.isTextual() ? "the string " : value.isBoolean() ? "the boolean " : "the number ") + shown(value);
    }

    private static String shown(final JsonNode value) {
        final String text = value.toString();
        return text.length() > 80 ? text.substring(0, 80) + "..." : text;
    }

}
