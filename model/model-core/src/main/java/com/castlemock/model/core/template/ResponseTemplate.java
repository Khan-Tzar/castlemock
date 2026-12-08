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
import java.time.Clock;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;

/**
 * An advanced template of a mock response: the body of the response with tags between
 * <code>{{</code> and <code>}}</code>.
 * <ul>
 *   <li><code>{{if condition}} ... {{else if condition}} ... {{else}} ... {{end}}</code> gives a part
 *       only when a condition is met</li>
 *   <li><code>{{for item in list}} ... {{end}}</code> repeats a part for every element of a list of the
 *       request; <code>{{for item, number in list}}</code> also counts the elements from 1</li>
 *   <li><code>{{expression}}</code> writes a value: a value of the request, a calculation, a date or
 *       number in a format</li>
 *   <li><code>{{! text}}</code> is a comment</li>
 * </ul>
 * Everything outside the tags is given as it is. A tag of a condition, loop or comment that stands
 * alone on its line leaves no empty line behind.
 */
public final class ResponseTemplate {

    /** The most rounds that all loops of one answer make together */
    public static final int MAX_ROUNDS = 10_000;
    /** The most characters of one answer */
    public static final int MAX_ANSWER = 10 * 1024 * 1024;
    private static final int MAX_DEPTH = 20;
    private static final String OPEN = "{{";
    private static final String CLOSE = "}}";

    private sealed interface Part permits Text, Print, Choice, Loop {
    }

    private record Text(String text) implements Part {
    }

    private record Print(int line, TemplateExpression.Value value) implements Part {
    }

    private record Branch(int line, TemplateExpression.Value condition, List<Part> parts) {
    }

    private record Choice(List<Branch> branches, List<Part> otherwise) implements Part {
    }

    private record Loop(int line, String item, String number, TemplateExpression.Value list, List<Part> parts) implements Part {
    }

    /** A piece of the text: what is outside the tags, or the inside of one tag */
    private static final class Piece {
        private final boolean tag;
        private final int line;
        private String text;

        private Piece(final boolean tag, final int line, final String text) {
            this.tag = tag;
            this.line = line;
            this.text = text;
        }

        private boolean block() {
            return tag && (text.startsWith("!") || text.equals("else") || text.equals("end") || word(text, "if")
                    || word(text, "for") || word(text, "else"));
        }
    }

    /** A condition or loop that is open while the template is read */
    private static final class Open {
        private final int line;
        private final boolean loop;
        private final List<Part> into;
        private final List<Branch> branches = new ArrayList<>();
        private final Set<String> names;
        private List<Part> current = new ArrayList<>();
        private TemplateExpression.Value condition;
        private int conditionLine;
        private boolean otherwise;
        private String item;
        private String number;

        private Open(final int line, final boolean loop, final List<Part> into, final Set<String> names) {
            this.line = line;
            this.loop = loop;
            this.into = into;
            this.names = names;
        }
    }

    private final List<Part> parts;

    private ResponseTemplate(final List<Part> parts) {
        this.parts = parts;
    }

    /**
     * Reads a template.
     *
     * @throws TemplateException when the template cannot be read, with the line and the reason
     */
    public static ResponseTemplate read(final String text) {
        final List<Piece> pieces = pieces(text == null ? "" : text);
        final List<Part> top = new ArrayList<>();
        final Deque<Open> open = new ArrayDeque<>();
        for (Piece piece : pieces) {
            final List<Part> into = open.isEmpty() ? top : open.peek().current;
            final Set<String> names = open.isEmpty() ? Set.of() : open.peek().names;
            if (!piece.tag) {
                if (!piece.text.isEmpty()) {
                    into.add(new Text(piece.text));
                }
                continue;
            }
            try {
                tag(piece, into, names, open);
            } catch (Problem problem) {
                throw new TemplateException(piece.line, problem.getMessage());
            }
        }
        if (!open.isEmpty()) {
            throw new TemplateException(open.peek().line, "the " + (open.peek().loop ? "for" : "if") + " of this line has no {{end}}");
        }
        return new ResponseTemplate(top);
    }

    /** The reason why a template cannot be read, or nothing when it can */
    public static Optional<String> problem(final String text) {
        try {
            read(text);
            return Optional.empty();
        } catch (TemplateException exception) {
            return Optional.of(exception.getMessage());
        }
    }

    /**
     * Whether a mock response is an advanced template, for the place where it is saved. A
     * response that was never asked stays without an answer.
     *
     * @throws TemplateException when it is one and its body cannot be read
     */
    public static Boolean checked(final Boolean advanced, final String body) {
        if (Boolean.TRUE.equals(advanced)) {
            try {
                read(body);
            } catch (TemplateException exception) {
                throw new TemplateException("The advanced template cannot be read: " + exception.getMessage());
            }
        }
        return advanced;
    }

    private static boolean word(final String text, final String word) {
        return text.startsWith(word) && text.length() > word.length() && Character.isWhitespace(text.charAt(word.length()));
    }

    private static void tag(final Piece piece, final List<Part> into, final Set<String> names, final Deque<Open> open) {
        final String text = piece.text;
        if (text.startsWith("!")) {
            return;
        }
        if (text.isEmpty()) {
            throw new Problem("the tag is empty");
        }
        if (text.equals("if")) {
            throw new Problem("after if a condition is expected");
        }
        if (text.equals("for")) {
            throw new Problem("a loop is written as: for item in list");
        }
        if (word(text, "if")) {
            if (open.size() >= MAX_DEPTH) {
                throw new Problem("more than " + MAX_DEPTH + " conditions and loops are inside each other");
            }
            final Open choice = new Open(piece.line, false, into, names);
            choice.condition = TemplateExpression.read(text.substring(2), names);
            choice.conditionLine = piece.line;
            open.push(choice);
        } else if (word(text, "for")) {
            if (open.size() >= MAX_DEPTH) {
                throw new Problem("more than " + MAX_DEPTH + " conditions and loops are inside each other");
            }
            loop(piece, into, names, open);
        } else if (text.equals("else") || word(text, "else")) {
            final Open choice = open.peek();
            if (choice == null || choice.loop) {
                throw new Problem("this else has no if before it");
            }
            if (choice.otherwise) {
                throw new Problem("the if of line " + choice.line + " has an else already");
            }
            if (choice.condition != null) {
                choice.branches.add(new Branch(choice.conditionLine, choice.condition, choice.current));
            }
            choice.current = new ArrayList<>();
            final String rest = text.substring(4).trim();
            if (rest.isEmpty()) {
                choice.otherwise = true;
                choice.condition = null;
            } else if (word(rest, "if")) {
                choice.condition = TemplateExpression.read(rest.substring(2), names);
                choice.conditionLine = piece.line;
            } else {
                throw new Problem("after else only if and a condition can stand");
            }
        } else if (text.equals("end")) {
            final Open closed = open.poll();
            if (closed == null) {
                throw new Problem("this end has no if or for before it");
            }
            if (closed.loop) {
                closed.into.add(new Loop(closed.line, closed.item, closed.number, closed.condition, closed.current));
            } else {
                if (closed.condition != null) {
                    closed.branches.add(new Branch(closed.conditionLine, closed.condition, closed.current));
                }
                closed.into.add(new Choice(closed.branches, closed.otherwise ? closed.current : List.of()));
            }
        } else if (word(text, "end")) {
            throw new Problem("a condition and a loop are closed with {{end}} alone");
        } else {
            into.add(new Print(piece.line, TemplateExpression.read(text, names)));
        }
    }

    private static void loop(final Piece piece, final List<Part> into, final Set<String> names, final Deque<Open> open) {
        final String text = piece.text.substring(3).trim();
        int in = -1;
        for (int index = 0; index + 4 <= text.length(); index++) {
            if (Character.isWhitespace(text.charAt(index)) && text.startsWith("in", index + 1)
                    && index + 3 < text.length() && Character.isWhitespace(text.charAt(index + 3))) {
                in = index;
                break;
            }
        }
        if (in < 0) {
            throw new Problem("a loop is written as: for item in list");
        }
        final String[] given = text.substring(0, in).split(",", -1);
        if (given.length > 2) {
            throw new Problem("a loop has one name, or two: for item, number in list");
        }
        final Set<String> inside = new HashSet<>(names);
        for (int index = 0; index < given.length; index++) {
            given[index] = given[index].trim();
            if (!given[index].matches("[A-Za-z_][A-Za-z0-9_]*") || TemplateExpression.WORDS.contains(given[index])) {
                throw new Problem("'" + given[index] + "' cannot be the name of a loop: a name is letters, digits and _, and not a word of the template");
            }
            if (TemplateExpression.functions().contains(given[index])) {
                throw new Problem("'" + given[index] + "' cannot be the name of a loop: it is the name of a function");
            }
            if (!inside.add(given[index])) {
                throw new Problem("the name " + given[index] + " is used already by this loop or a loop around it");
            }
        }
        final Open loop = new Open(piece.line, true, into, Set.copyOf(inside));
        loop.item = given[0];
        loop.number = given.length == 2 ? given[1] : null;
        loop.condition = TemplateExpression.read(text.substring(in + 3), names);
        open.push(loop);
    }

    /** Cuts the text into what is outside the tags and the inside of every tag */
    private static List<Piece> pieces(final String text) {
        final List<Piece> pieces = new ArrayList<>();
        int position = 0;
        int line = 1;
        while (position < text.length()) {
            final int start = text.indexOf(OPEN, position);
            if (start < 0) {
                break;
            }
            final String before = text.substring(position, start);
            pieces.add(new Piece(false, line, before));
            line += lines(before);
            final int end = close(text, start + OPEN.length());
            if (end < 0) {
                throw new TemplateException(line, "the tag that starts with {{ is not closed with }}, or a text in quotes inside it is not closed");
            }
            final String inside = text.substring(start + OPEN.length(), end);
            pieces.add(new Piece(true, line, inside.trim()));
            line += lines(inside);
            position = end + CLOSE.length();
        }
        pieces.add(new Piece(false, line, text.substring(position)));
        alone(pieces);
        return pieces;
    }

    /** The place of the }} that closes a tag; a }} inside a text in quotes does not close it */
    private static int close(final String text, final int from) {
        char quote = 0;
        int start = from;
        while (start < text.length() && Character.isWhitespace(text.charAt(start))) {
            start++;
        }
        if (start < text.length() && text.charAt(start) == '!') {
            return text.indexOf(CLOSE, start);
        }
        for (int index = from; index < text.length(); index++) {
            final char character = text.charAt(index);
            if (quote != 0) {
                if (character == '\\') {
                    index++;
                } else if (character == quote) {
                    quote = 0;
                }
            } else if (character == '\'' || character == '"') {
                quote = character;
            } else if (text.startsWith(CLOSE, index)) {
                return index;
            } else if (text.startsWith(OPEN, index)) {
                return -1;
            }
        }
        return -1;
    }

    private static int lines(final String text) {
        int lines = 0;
        for (int index = 0; index < text.length(); index++) {
            if (text.charAt(index) == '\n') {
                lines++;
            }
        }
        return lines;
    }

    /** A tag of a condition, loop or comment that is alone on its line takes the line with it */
    private static void alone(final List<Piece> pieces) {
        final int[] from = new int[pieces.size()];
        final int[] to = new int[pieces.size()];
        for (int index = 0; index < pieces.size(); index++) {
            to[index] = pieces.get(index).text.length();
        }
        for (int index = 1; index < pieces.size() - 1; index++) {
            if (!pieces.get(index).block()) {
                continue;
            }
            final String before = pieces.get(index - 1).text;
            final String after = pieces.get(index + 1).text;
            final int lineStart = before.lastIndexOf('\n') + 1;
            final boolean first = lineStart > 0 || index == 1;
            int lineEnd = after.indexOf('\n');
            final boolean last = lineEnd >= 0 || index == pieces.size() - 2;
            if (lineEnd < 0) {
                lineEnd = after.length() - 1;
            }
            if (first && last && before.substring(lineStart).isBlank() && after.substring(0, lineEnd + 1).isBlank()) {
                to[index - 1] = Math.min(to[index - 1], lineStart);
                from[index + 1] = Math.max(from[index + 1], lineEnd + 1);
            }
        }
        for (int index = 0; index < pieces.size(); index += 2) {
            final Piece piece = pieces.get(index);
            piece.text = from[index] >= to[index] ? "" : piece.text.substring(from[index], to[index]);
        }
    }

    /** One answer while it is written */
    private static final class Answer {
        private final StringBuilder text = new StringBuilder();
        private final TemplateContext context;
        private final UnaryOperator<String> outside;
        private int rounds;

        private Answer(final TemplateContext context, final UnaryOperator<String> outside) {
            this.context = context;
            this.outside = outside;
        }

        private void add(final String part) {
            if (text.length() + part.length() > MAX_ANSWER) {
                throw new TemplateException("the answer of the template is longer than " + MAX_ANSWER + " characters");
            }
            text.append(part);
        }
    }

    /**
     * Gives the answer of the template for a request.
     *
     * @param outside what is done with the text outside the tags before it is given, for example
     *                the expressions of the form ${...}; it is done again in every round of a loop
     * @throws TemplateException when the template cannot be answered for this request, with the line and the reason
     */
    public String answer(final TemplateRequest request, final UnaryOperator<String> outside) {
        return answer(request, outside, Clock.systemDefaultZone());
    }

    String answer(final TemplateRequest request, final UnaryOperator<String> outside, final Clock clock) {
        final Answer answer = new Answer(new TemplateContext(request, clock), outside == null ? UnaryOperator.identity() : outside);
        write(parts, answer);
        return answer.text.toString();
    }

    private static void write(final List<Part> parts, final Answer answer) {
        for (Part part : parts) {
            if (part instanceof Text text) {
                final String given = answer.outside.apply(text.text());
                answer.add(given == null ? "" : given);
            } else if (part instanceof Print print) {
                answer.add(TemplateValues.text(value(print.line(), print.value(), answer)));
            } else if (part instanceof Choice choice) {
                boolean met = false;
                for (Branch branch : choice.branches()) {
                    if (condition(branch, answer)) {
                        write(branch.parts(), answer);
                        met = true;
                        break;
                    }
                }
                if (!met) {
                    write(choice.otherwise(), answer);
                }
            } else if (part instanceof Loop loop) {
                loop(loop, answer);
            }
        }
    }

    private static Object value(final int line, final TemplateExpression.Value value, final Answer answer) {
        try {
            return value.of(answer.context);
        } catch (Problem problem) {
            throw new TemplateException(line, problem.getMessage());
        }
    }

    private static boolean condition(final Branch branch, final Answer answer) {
        final Object value = value(branch.line(), branch.condition(), answer);
        try {
            return TemplateValues.condition(value);
        } catch (Problem problem) {
            throw new TemplateException(branch.line(), problem.getMessage());
        }
    }

    private static void loop(final Loop loop, final Answer answer) {
        final Object value = value(loop.line(), loop.list(), answer);
        if (!(value instanceof List<?> list)) {
            throw new TemplateException(loop.line(), "a loop goes over a list, and '"
                    + TemplateValues.shorten(TemplateValues.text(value)) + "' is not one: use xpathList or jsonPathList");
        }
        int number = 0;
        for (Object item : list) {
            if (++answer.rounds > MAX_ROUNDS) {
                throw new TemplateException(loop.line(), "the loops of the template make more than " + MAX_ROUNDS + " rounds");
            }
            answer.context.variables.put(loop.item(), item);
            if (loop.number() != null) {
                answer.context.variables.put(loop.number(), BigDecimal.valueOf(++number));
            }
            write(loop.parts(), answer);
        }
        answer.context.variables.remove(loop.item());
        if (loop.number() != null) {
            answer.context.variables.remove(loop.number());
        }
    }
}
