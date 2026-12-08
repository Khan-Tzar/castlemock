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

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.time.temporal.Temporal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * The expression inside a tag of a template: values of the request, comparisons, calculations
 * and functions. It is read once, when the template is read, and every name, function and
 * path that is written out is checked then.
 */
final class TemplateExpression {

    /** One part of an expression that gives a value for an answer */
    @FunctionalInterface
    interface Value {
        Object of(TemplateContext context);
    }

    /** A value that is written out in the template, so it can be checked when the template is read */
    private record Literal(Object value) implements Value {
        @Override
        public Object of(final TemplateContext context) {
            return value;
        }
    }

    @FunctionalInterface
    private interface Call {
        Object apply(TemplateContext context, Object[] arguments);
    }

    /** Checks the arguments that are written out; an argument that is not is null */
    @FunctionalInterface
    private interface Check {
        void check(Object[] written);
    }

    private record Function(int least, int most, Call call, Check check) {
    }

    private enum Kind { NAME, NUMBER, TEXT, SIGN, END }

    private record Token(Kind kind, String text) {
    }

    static final Set<String> WORDS = Set.of("and", "or", "not", "in", "true", "false", "if", "else", "end", "for");
    private static final int MAX_MATCHED = 10_000;
    private static final Map<String, Function> FUNCTIONS = new TreeMap<>();

    private static void function(final String name, final int least, final int most, final Call call) {
        FUNCTIONS.put(name, new Function(least, most, call, null));
    }

    private static void function(final String name, final int least, final int most, final Call call, final Check check) {
        FUNCTIONS.put(name, new Function(least, most, call, check));
    }

    private static String text(final Object value) {
        return TemplateValues.text(value);
    }

    private static Object first(final Object[] arguments) {
        if (arguments.length == 2 && arguments[0] == null) {
            throw new Problem("the element that " + text(arguments[1]) + " is read from is empty");
        }
        return arguments.length == 2 ? arguments[0] : null;
    }

    private static String last(final Object[] arguments) {
        return text(arguments[arguments.length - 1]);
    }

    private static Check path(final java.util.function.Consumer<String> check) {
        return written -> {
            final Object path = written[written.length - 1];
            if (path != null) {
                check.accept(text(path));
            }
        };
    }

    static {
        // Values of the request
        function("xpath", 1, 2, (context, a) -> context.xpath(first(a), last(a)), path(TemplateContext::checkXPath));
        function("xpathList", 1, 2, (context, a) -> context.xpathList(first(a), last(a)), path(TemplateContext::checkXPath));
        function("jsonPath", 1, 2, (context, a) -> context.jsonPath(first(a), last(a)), path(TemplateContext::checkJsonPath));
        function("jsonPathList", 1, 2, (context, a) -> context.jsonPathList(first(a), last(a)), path(TemplateContext::checkJsonPath));
        function("query", 1, 1, (context, a) -> context.request.queryParameters().get(text(a[0])));
        function("pathParameter", 1, 1, (context, a) -> context.request.pathParameters().get(text(a[0])));
        function("header", 1, 1, (context, a) -> context.request.header(text(a[0])));
        function("url", 0, 0, (context, a) -> context.request.url());
        function("body", 0, 0, (context, a) -> context.request.body());

        // Conditions
        function("empty", 1, 1, (context, a) -> TemplateValues.empty(a[0]));
        function("matches", 2, 2, (context, a) -> {
            final String value = text(a[0]);
            if (value.length() > MAX_MATCHED) {
                throw new Problem("a text of more than " + MAX_MATCHED + " characters is not matched with a pattern");
            }
            return pattern(text(a[1])).matcher(value).matches();
        }, written -> {
            if (written[1] != null) {
                pattern(text(written[1]));
            }
        });
        function("contains", 2, 2, (context, a) -> text(a[0]).contains(text(a[1])));
        function("startsWith", 2, 2, (context, a) -> text(a[0]).startsWith(text(a[1])));
        function("endsWith", 2, 2, (context, a) -> text(a[0]).endsWith(text(a[1])));

        // Text
        function("length", 1, 1, (context, a) -> BigDecimal.valueOf(a[0] instanceof List<?> list ? list.size() : text(a[0]).length()));
        function("count", 1, 1, (context, a) -> BigDecimal.valueOf(a[0] instanceof List<?> list ? list.size() : TemplateValues.empty(a[0]) ? 0 : 1));
        function("upper", 1, 1, (context, a) -> text(a[0]).toUpperCase(Locale.ROOT));
        function("lower", 1, 1, (context, a) -> text(a[0]).toLowerCase(Locale.ROOT));
        function("trim", 1, 1, (context, a) -> text(a[0]).trim());
        function("concat", 1, 20, (context, a) -> {
            final StringBuilder builder = new StringBuilder();
            for (Object argument : a) {
                builder.append(text(argument));
            }
            return builder.toString();
        });
        function("substring", 2, 3, (context, a) -> {
            final String value = text(a[0]);
            final long start = Math.max(1, TemplateValues.whole(a[1]));
            final long end = a.length == 3 ? Math.min(value.length(), start - 1 + Math.max(0, TemplateValues.whole(a[2]))) : value.length();
            return start > value.length() || end < start ? "" : value.substring((int) start - 1, (int) end);
        });
        function("default", 2, 2, (context, a) -> TemplateValues.empty(a[0]) ? a[1] : a[0]);
        function("escapeXml", 1, 1, (context, a) -> text(a[0]).replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&apos;"));
        function("escapeJson", 1, 1, (context, a) -> escapeJson(text(a[0])));

        // Numbers
        function("number", 1, 1, (context, a) -> TemplateValues.number(a[0]));
        function("round", 1, 2, (context, a) -> {
            final long digits = a.length == 2 ? TemplateValues.whole(a[1]) : 0;
            if (digits < 0 || digits > 20) {
                throw new Problem("round takes 0 to 20 digits after the point");
            }
            return TemplateValues.number(a[0]).setScale((int) digits, RoundingMode.HALF_UP);
        });
        function("formatNumber", 2, 3, (context, a) -> numberFormat(text(a[1]), a.length == 3 ? text(a[2]) : null)
                .format(TemplateValues.number(a[0])), written -> {
            if (written[1] != null) {
                numberFormat(text(written[1]), null);
            }
        });

        // Dates
        function("today", 0, 0, (context, a) -> LocalDate.now(context.clock));
        function("now", 0, 0, (context, a) -> LocalDateTime.now(context.clock).truncatedTo(ChronoUnit.SECONDS));
        function("date", 1, 2, (context, a) -> {
            if (a.length == 1) {
                return TemplateValues.date(a[0]);
            }
            try {
                return (Temporal) dateFormat(text(a[1]), null).parseBest(text(a[0]).trim(),
                        OffsetDateTime::from, LocalDateTime::from, LocalDate::from);
            } catch (DateTimeException exception) {
                throw new Problem("'" + TemplateValues.shorten(text(a[0])) + "' is not a date in the format " + text(a[1]));
            }
        }, written -> {
            if (written.length == 2 && written[1] != null) {
                dateFormat(text(written[1]), null);
            }
        });
        function("formatDate", 2, 3, (context, a) -> {
            final Temporal date = TemplateValues.date(a[0]);
            final DateTimeFormatter format = dateFormat(text(a[1]), a.length == 3 ? text(a[2]) : null);
            try {
                return format.format(date);
            } catch (DateTimeException exception) {
                if (date instanceof LocalDate day) {
                    try {
                        return format.format(day.atStartOfDay());
                    } catch (DateTimeException second) {
                        // falls through to the problem
                    }
                }
                throw new Problem("the date " + text(date) + " cannot be written in the format " + text(a[1]));
            }
        }, written -> {
            if (written[1] != null) {
                dateFormat(text(written[1]), null);
            }
        });
        function("addDays", 2, 2, (context, a) -> plus(a, ChronoUnit.DAYS));
        function("addMonths", 2, 2, (context, a) -> plus(a, ChronoUnit.MONTHS));
        function("addYears", 2, 2, (context, a) -> plus(a, ChronoUnit.YEARS));
        function("addHours", 2, 2, (context, a) -> plus(a, ChronoUnit.HOURS));
        function("addMinutes", 2, 2, (context, a) -> plus(a, ChronoUnit.MINUTES));
    }

    static Set<String> functions() {
        return FUNCTIONS.keySet();
    }

    private static Temporal plus(final Object[] arguments, final ChronoUnit unit) {
        Temporal date = TemplateValues.date(arguments[0]);
        if (date instanceof LocalDate day && unit.isTimeBased()) {
            date = day.atStartOfDay();
        }
        try {
            return date.plus(TemplateValues.whole(arguments[1]), unit);
        } catch (DateTimeException | ArithmeticException exception) {
            throw new Problem("the date " + text(arguments[0]) + " cannot be moved by " + text(arguments[1]) + " " + unit);
        }
    }

    private static Pattern pattern(final String pattern) {
        try {
            return Pattern.compile(pattern);
        } catch (PatternSyntaxException exception) {
            throw new Problem("the pattern " + pattern + " cannot be read");
        }
    }

    private static Locale locale(final String tag) {
        return tag == null || tag.isBlank() ? Locale.ROOT : Locale.forLanguageTag(tag.replace('_', '-'));
    }

    private static DecimalFormat numberFormat(final String pattern, final String locale) {
        try {
            final DecimalFormat format = new DecimalFormat(pattern, DecimalFormatSymbols.getInstance(locale(locale)));
            format.setRoundingMode(RoundingMode.HALF_UP);
            return format;
        } catch (IllegalArgumentException exception) {
            throw new Problem("the number format " + pattern + " cannot be read");
        }
    }

    private static DateTimeFormatter dateFormat(final String pattern, final String locale) {
        try {
            return DateTimeFormatter.ofPattern(pattern, locale(locale));
        } catch (IllegalArgumentException exception) {
            throw new Problem("the date format " + pattern + " cannot be read");
        }
    }

    private static String escapeJson(final String value) {
        final StringBuilder builder = new StringBuilder(value.length() + 8);
        for (int index = 0; index < value.length(); index++) {
            final char character = value.charAt(index);
            switch (character) {
                case '"' -> builder.append("\\\"");
                case '\\' -> builder.append("\\\\");
                case '\n' -> builder.append("\\n");
                case '\r' -> builder.append("\\r");
                case '\t' -> builder.append("\\t");
                default -> {
                    if (character < 0x20) {
                        builder.append(String.format("\\u%04x", (int) character));
                    } else {
                        builder.append(character);
                    }
                }
            }
        }
        return builder.toString();
    }

    private final List<Token> tokens;
    private final Set<String> names;
    private int position;

    private TemplateExpression(final List<Token> tokens, final Set<String> names) {
        this.tokens = tokens;
        this.names = names;
    }

    /**
     * Reads an expression.
     *
     * @param source the text of the expression
     * @param names  the names of the loops that are open where the expression stands
     */
    static Value read(final String source, final Set<String> names) {
        final TemplateExpression expression = new TemplateExpression(tokens(source), names);
        if (expression.peek().kind() == Kind.END) {
            throw new Problem("an expression is expected");
        }
        final Value value = expression.or();
        if (expression.peek().kind() != Kind.END) {
            throw new Problem("'" + expression.peek().text() + "' is not expected here");
        }
        return value;
    }

    private static List<Token> tokens(final String source) {
        final List<Token> tokens = new ArrayList<>();
        int index = 0;
        while (index < source.length()) {
            final char character = source.charAt(index);
            if (Character.isWhitespace(character)) {
                index++;
            } else if (Character.isLetter(character) || character == '_') {
                final int start = index;
                while (index < source.length() && (Character.isLetterOrDigit(source.charAt(index)) || source.charAt(index) == '_')) {
                    index++;
                }
                tokens.add(new Token(Kind.NAME, source.substring(start, index)));
            } else if (character >= '0' && character <= '9') {
                final int start = index;
                while (index < source.length() && Character.isDigit(source.charAt(index))) {
                    index++;
                }
                if (index + 1 < source.length() && source.charAt(index) == '.' && Character.isDigit(source.charAt(index + 1))) {
                    index++;
                    while (index < source.length() && Character.isDigit(source.charAt(index))) {
                        index++;
                    }
                }
                tokens.add(new Token(Kind.NUMBER, source.substring(start, index)));
            } else if (character == '\'' || character == '"') {
                final StringBuilder text = new StringBuilder();
                index++;
                while (true) {
                    if (index >= source.length()) {
                        throw new Problem("a text that starts with " + character + " is not closed");
                    }
                    final char next = source.charAt(index++);
                    if (next == character) {
                        break;
                    }
                    if (next == '\\' && index < source.length()) {
                        final char escaped = source.charAt(index++);
                        switch (escaped) {
                            case 'n' -> text.append('\n');
                            case 't' -> text.append('\t');
                            case '\\', '\'', '"' -> text.append(escaped);
                            default -> text.append('\\').append(escaped);
                        }
                    } else {
                        text.append(next);
                    }
                }
                tokens.add(new Token(Kind.TEXT, text.toString()));
            } else {
                final String two = index + 1 < source.length() ? source.substring(index, index + 2) : "";
                if (two.equals("==") || two.equals("!=") || two.equals(">=") || two.equals("<=")) {
                    tokens.add(new Token(Kind.SIGN, two));
                    index += 2;
                } else if ("<>+-*/(),".indexOf(character) >= 0) {
                    tokens.add(new Token(Kind.SIGN, String.valueOf(character)));
                    index++;
                } else if (character == '=') {
                    throw new Problem("'=' is not expected here: two values are compared with ==");
                } else {
                    throw new Problem("'" + character + "' is not expected here");
                }
            }
        }
        tokens.add(new Token(Kind.END, "the end of the tag"));
        return tokens;
    }

    private Token peek() {
        return tokens.get(position);
    }

    private boolean sign(final String text) {
        if (peek().kind() == Kind.SIGN && peek().text().equals(text)) {
            position++;
            return true;
        }
        return false;
    }

    private boolean word(final String text) {
        if (peek().kind() == Kind.NAME && peek().text().equals(text)) {
            position++;
            return true;
        }
        return false;
    }

    private Value or() {
        Value left = and();
        while (word("or")) {
            final Value first = left;
            final Value second = and();
            left = context -> TemplateValues.condition(first.of(context)) || TemplateValues.condition(second.of(context));
        }
        return left;
    }

    private Value and() {
        Value left = not();
        while (word("and")) {
            final Value first = left;
            final Value second = not();
            left = context -> TemplateValues.condition(first.of(context)) && TemplateValues.condition(second.of(context));
        }
        return left;
    }

    private Value not() {
        if (word("not")) {
            final Value value = not();
            return context -> !TemplateValues.condition(value.of(context));
        }
        return comparison();
    }

    private Value comparison() {
        final Value left = sum();
        if (peek().kind() != Kind.SIGN) {
            return left;
        }
        final String sign = peek().text();
        if (!Set.of("==", "!=", ">", "<", ">=", "<=").contains(sign)) {
            return left;
        }
        position++;
        final Value right = sum();
        return switch (sign) {
            case "==" -> context -> TemplateValues.same(left.of(context), right.of(context));
            case "!=" -> context -> !TemplateValues.same(left.of(context), right.of(context));
            case ">" -> context -> TemplateValues.compare(left.of(context), right.of(context)) > 0;
            case "<" -> context -> TemplateValues.compare(left.of(context), right.of(context)) < 0;
            case ">=" -> context -> TemplateValues.compare(left.of(context), right.of(context)) >= 0;
            default -> context -> TemplateValues.compare(left.of(context), right.of(context)) <= 0;
        };
    }

    private Value sum() {
        Value left = product();
        while (true) {
            final Value first = left;
            if (sign("+")) {
                final Value second = product();
                left = context -> TemplateValues.number(first.of(context)).add(TemplateValues.number(second.of(context)));
            } else if (sign("-")) {
                final Value second = product();
                left = context -> TemplateValues.number(first.of(context)).subtract(TemplateValues.number(second.of(context)));
            } else {
                return left;
            }
        }
    }

    private Value product() {
        Value left = sign();
        while (true) {
            final Value first = left;
            if (sign("*")) {
                final Value second = sign();
                left = context -> TemplateValues.number(first.of(context)).multiply(TemplateValues.number(second.of(context)));
            } else if (sign("/")) {
                final Value second = sign();
                left = context -> TemplateValues.divide(TemplateValues.number(first.of(context)), TemplateValues.number(second.of(context)));
            } else {
                return left;
            }
        }
    }

    private Value sign() {
        if (sign("-")) {
            final Value value = sign();
            return context -> TemplateValues.number(value.of(context)).negate();
        }
        return single();
    }

    private Value single() {
        final Token token = peek();
        position++;
        switch (token.kind()) {
            case NUMBER:
                return new Literal(new BigDecimal(token.text()));
            case TEXT:
                return new Literal(token.text());
            case SIGN:
                if (token.text().equals("(")) {
                    final Value value = or();
                    if (!sign(")")) {
                        throw new Problem("a ) is missing");
                    }
                    return value;
                }
                throw new Problem("'" + token.text() + "' is not expected here");
            case NAME:
                if (token.text().equals("true") || token.text().equals("false")) {
                    return new Literal(Boolean.valueOf(token.text()));
                }
                if (sign("(")) {
                    return call(token.text());
                }
                if (WORDS.contains(token.text())) {
                    throw new Problem("'" + token.text() + "' is not expected here");
                }
                if (!names.contains(token.text())) {
                    throw new Problem("'" + token.text() + "' is not known: it is not the name of a loop around this tag"
                            + (FUNCTIONS.containsKey(token.text()) ? ", and the function " + token.text() + " is written with ( )" : ""));
                }
                final String name = token.text();
                return context -> context.variables.get(name);
            default:
                throw new Problem("the expression is not complete");
        }
    }

    private Value call(final String name) {
        final Function function = FUNCTIONS.get(name);
        if (function == null) {
            throw new Problem("the function " + name + " is not known. The functions are: " + String.join(", ", FUNCTIONS.keySet()));
        }
        final List<Value> arguments = new ArrayList<>();
        if (!sign(")")) {
            do {
                arguments.add(or());
            } while (sign(","));
            if (!sign(")")) {
                throw new Problem("a ) is missing after the values of " + name);
            }
        }
        if (arguments.size() < function.least() || arguments.size() > function.most()) {
            throw new Problem("the function " + name + " takes " + (function.least() == function.most() ? String.valueOf(function.least())
                    : function.least() + " to " + function.most()) + " values, and " + arguments.size() + " are given");
        }
        if (function.check() != null) {
            final Object[] written = new Object[arguments.size()];
            for (int index = 0; index < written.length; index++) {
                written[index] = arguments.get(index) instanceof Literal literal ? literal.value() : null;
            }
            function.check().check(written);
        }
        final Value[] values = arguments.toArray(new Value[0]);
        return context -> {
            final Object[] given = new Object[values.length];
            for (int index = 0; index < values.length; index++) {
                given[index] = values[index].of(context);
            }
            return function.call().apply(context, given);
        };
    }
}
