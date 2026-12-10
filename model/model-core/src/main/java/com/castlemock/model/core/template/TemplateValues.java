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

package com.castlemock.model.core.template;

import com.castlemock.model.core.template.TemplateContext.Problem;
import org.w3c.dom.Node;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.MathContext;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.Temporal;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * How the values of a template are read as text, numbers, conditions and dates.
 */
final class TemplateValues {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final Pattern NUMBER = Pattern.compile("-?\\d+(\\.\\d+)?");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private TemplateValues() {
    }

    static String text(final Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof String text) {
            return text;
        }
        if (value instanceof BigDecimal number) {
            return number.toPlainString();
        }
        if (value instanceof Node node) {
            return node.getTextContent() == null ? "" : node.getTextContent();
        }
        if (value instanceof LocalDateTime dateTime) {
            return DATE_TIME.format(dateTime);
        }
        if (value instanceof OffsetDateTime dateTime) {
            return DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(dateTime.withNano(0));
        }
        if (value instanceof Map || value instanceof List) {
            try {
                return JSON.writeValueAsString(value);
            } catch (JacksonException exception) {
                return String.valueOf(value);
            }
        }
        return String.valueOf(value);
    }

    /** A number as it is, or a text that is written as a number */
    static boolean numeric(final Object value) {
        return value instanceof Number || (!(value instanceof Boolean) && NUMBER.matcher(text(value).trim()).matches());
    }

    static BigDecimal number(final Object value) {
        if (value instanceof BigDecimal number) {
            return number;
        }
        final String text = text(value).trim();
        try {
            if (value instanceof Number) {
                return new BigDecimal(text);
            }
            if (!(value instanceof Boolean) && NUMBER.matcher(text).matches()) {
                return new BigDecimal(text);
            }
        } catch (NumberFormatException exception) {
            // falls through to the problem
        }
        throw new Problem("'" + shorten(text) + "' is not a number");
    }

    static long whole(final Object value) {
        try {
            return number(value).longValueExact();
        } catch (ArithmeticException exception) {
            throw new Problem("'" + shorten(text(value)) + "' is not a whole number");
        }
    }

    static BigDecimal divide(final BigDecimal left, final BigDecimal right) {
        if (right.signum() == 0) {
            throw new Problem("a division by zero");
        }
        final BigDecimal result = left.divide(right, MathContext.DECIMAL64).stripTrailingZeros();
        return result.scale() < 0 ? result.setScale(0) : result;
    }

    static boolean condition(final Object value) {
        if (value instanceof Boolean condition) {
            return condition;
        }
        final String text = text(value).trim();
        if ("true".equalsIgnoreCase(text)) {
            return true;
        }
        if ("false".equalsIgnoreCase(text)) {
            return false;
        }
        throw new Problem("'" + shorten(text) + "' is not a condition: true or false is expected");
    }

    static boolean empty(final Object value) {
        if (value instanceof List<?> list) {
            return list.isEmpty();
        }
        if (value instanceof Map<?, ?> map) {
            return map.isEmpty();
        }
        return text(value).isBlank();
    }

    /** Two values are the same number when one of them is a number, and the same text otherwise */
    static boolean same(final Object left, final Object right) {
        if ((left instanceof Number || right instanceof Number) && numeric(left) && numeric(right)) {
            return number(left).compareTo(number(right)) == 0;
        }
        return text(left).equals(text(right));
    }

    /** Numbers are compared as numbers, everything else as text; dates in the ISO form compare by time */
    static int compare(final Object left, final Object right) {
        if (numeric(left) && numeric(right)) {
            return number(left).compareTo(number(right));
        }
        return text(left).compareTo(text(right));
    }

    static Temporal date(final Object value) {
        if (value instanceof Temporal temporal) {
            return temporal;
        }
        final String text = text(value).trim();
        try {
            if (text.length() <= 10) {
                return LocalDate.parse(text);
            }
            try {
                return OffsetDateTime.parse(text);
            } catch (DateTimeException exception) {
                return LocalDateTime.parse(text);
            }
        } catch (DateTimeException exception) {
            throw new Problem("'" + shorten(text) + "' is not a date: 2026-12-31 or 2026-12-31T10:15:30 is expected");
        }
    }

    static String shorten(final String text) {
        return text.length() > 60 ? text.substring(0, 60) + "..." : text;
    }
}
