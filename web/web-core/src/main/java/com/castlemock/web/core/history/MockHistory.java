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


package com.castlemock.web.core.history;

import com.castlemock.repository.history.ChangeContext;
import com.castlemock.repository.history.RepositoryChangeListener;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import java.util.stream.Stream;

/**
 * The history of the changes of the projects: who changed what and when, with the object as it
 * was stored before and after. An earlier version of an object can be put back from it.
 * <p>
 * The changes come from the file repositories, so every way of changing an object is covered:
 * the pages, the REST API, an import and what a mock call itself stores. Each change is one line
 * of a file per day in the folder <code>history</code> of the data folder. The files older than
 * the kept number of days are deleted.
 */
@Component
public final class MockHistory implements RepositoryChangeListener {

    public enum Action { CREATED, CHANGED, SWITCHED, DELETED, IMPORTED, RESTORED }

    /** A change without the stored object, as the lists show it */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Entry(String id, long at, String user, Action action, String kind, String level, String objectId,
                        String name, String projectId, String parentId, String path, String batch,
                        List<String> fields, String summary) {
    }

    /** One field of an object in two versions */
    public record Row(String field, String before, String after, boolean changed) {
    }

    public record Detail(Entry entry, Entry other, List<Row> rows) {
    }

    public record Restored(int objects, String message) {
    }

    /** A change as it is written: one line of the file of its day */
    @JsonIgnoreProperties(ignoreUnknown = true)
    private record Line(Entry entry, State before, State after) {
    }

    private record Type(String kind, String level, String parentType, String parentField, int depth) {
    }

    private record Known(String name, String parentId) {
    }

    /** What the user asked for cannot be done; the message is for the user */
    public static final class HistoryException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        public HistoryException(final String message) {
            super(message);
        }
    }

    public static final String CONTENT_FIELD = "(content of the file)";

    private static final Logger LOGGER = LoggerFactory.getLogger(MockHistory.class);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final String EXTENSION = ".jsonl";
    private static final String SYSTEM_USER = "(system)";
    private static final String MOCK_CALL_USER = "(mock call)";
    /** Written by a mock call or by every save: they are not a change that somebody made */
    private static final Set<String> NOT_A_CHANGE = Set.of("currentResponseSequenceIndex", "updated");
    private static final Map<String, Type> TYPES = new LinkedHashMap<>();

    static {
        TYPES.put("RestProjectFile", new Type("REST", "PROJECT", null, null, 0));
        TYPES.put("RestApplicationFile", new Type("REST", "APPLICATION", "RestProjectFile", "projectId", 1));
        TYPES.put("RestResourceFile", new Type("REST", "RESOURCE", "RestApplicationFile", "applicationId", 2));
        TYPES.put("RestMethodFile", new Type("REST", "METHOD", "RestResourceFile", "resourceId", 3));
        TYPES.put("RestMockResponseFile", new Type("REST", "MOCKRESPONSE", "RestMethodFile", "methodId", 4));
        TYPES.put("SoapProjectFile", new Type("SOAP", "PROJECT", null, null, 0));
        TYPES.put("SoapPortFile", new Type("SOAP", "PORT", "SoapProjectFile", "projectId", 1));
        TYPES.put("SoapResourceFile", new Type("SOAP", "RESOURCE", "SoapProjectFile", "projectId", 1));
        TYPES.put("SoapOperationFile", new Type("SOAP", "OPERATION", "SoapPortFile", "portId", 2));
        TYPES.put("SoapMockResponseFile", new Type("SOAP", "MOCKRESPONSE", "SoapOperationFile", "operationId", 3));
        TYPES.put("GrpcProjectFile", new Type("GRPC", "PROJECT", null, null, 0));
        TYPES.put("GrpcProtoServiceFile", new Type("GRPC", "SERVICE", "GrpcProjectFile", "projectId", 1));
        TYPES.put("GrpcProtoFileFile", new Type("GRPC", "PROTOFILE", "GrpcProjectFile", "projectId", 1));
        TYPES.put("GrpcMethodFile", new Type("GRPC", "METHOD", "GrpcProtoServiceFile", "protoServiceId", 2));
        TYPES.put("GrpcMockResponseFile", new Type("GRPC", "MOCKRESPONSE", "GrpcMethodFile", "methodId", 3));
        TYPES.put("MqProjectFile", new Type("MQ", "PROJECT", null, null, 0));
        TYPES.put("MqChannelFile", new Type("MQ", "CHANNEL", "MqProjectFile", "projectId", 1));
        TYPES.put("MqMockResponseFile", new Type("MQ", "MOCKRESPONSE", "MqChannelFile", "channelId", 2));
    }

    private final Path folder;
    private final int days;
    private final ObjectMapper mapper = JsonMapper.builderWithJackson2Defaults().build();
    private final Object lock = new Object();
    private final List<Entry> entries = new ArrayList<>();
    private final Map<String, Known> known = new ConcurrentHashMap<>();
    private final Map<String, Restorer> restorers = new ConcurrentHashMap<>();
    private final ScheduledExecutorService cleaner;
    private LongSupplier clock = System::currentTimeMillis;
    private String currentDay;
    private int currentLines;

    /** For tests: nothing is read and no cleaning is planned */
    MockHistory(final Path folder, final int days, final LongSupplier clock) {
        this.folder = folder;
        this.days = days;
        this.clock = clock;
        this.cleaner = null;
        read();
    }

    @Autowired
    public MockHistory(@Value("${base.file.directory}") final String baseFileDirectory,
                       @Value("${castlemock.history.days:90}") final int days) {
        this.folder = Path.of(baseFileDirectory, "history");
        this.days = Math.max(0, days);
        if (this.days == 0) {
            LOGGER.info("The history of the changes is switched off (castlemock.history.days is 0)");
            this.cleaner = null;
            return;
        }
        read();
        clean();
        LOGGER.info("The history of the changes is kept for {} days: {} changes in {}", this.days, entries.size(), folder);
        this.cleaner = Executors.newSingleThreadScheduledExecutor(runnable -> {
            final Thread thread = new Thread(runnable, "mock-history-cleaner");
            thread.setDaemon(true);
            return thread;
        });
        this.cleaner.scheduleWithFixedDelay(this::clean, 6, 6, TimeUnit.HOURS);
    }

    /** Stops the thread of the cleaning, so that the server does not find it left behind at its stop */
    @PreDestroy
    public void stop() {
        if (cleaner != null) {
            cleaner.shutdownNow();
        }
    }

    public int getDays() {
        return days;
    }

    /** The time of the oldest change that is kept, or null when there is none */
    public Long getSince() {
        synchronized (lock) {
            return entries.isEmpty() ? null : entries.get(0).at();
        }
    }

    // ------------------------------------------------------------------ the repositories

    @Override
    public boolean tracks(final String type) {
        return days > 0 && TYPES.containsKey(type);
    }

    @Override
    public void register(final String type, final Restorer restorer) {
        restorers.put(type, restorer);
    }

    @Override
    public void loaded(final String type, final Object entity) {
        final Type info = TYPES.get(type);
        if (info == null || entity == null) {
            return;
        }
        final String id = text(entity, "getId");
        if (id != null) {
            known.put(key(type, id), new Known(text(entity, "getName"),
                    info.parentField() == null ? null : text(entity, getter(info.parentField()))));
        }
    }

    @Override
    public void changed(final Change change) {
        final Type info = TYPES.get(change.type());
        if (info == null || days == 0) {
            return;
        }
        final Map<String, String> before = fields(change.before());
        final Map<String, String> after = fields(change.after());
        final List<String> changed = changedFields(before, after);
        if (change.before() != null && change.after() != null && changed.isEmpty()) {
            // Saved again as it was, or only a counter of the mock calls moved
            return;
        }
        final Map<String, String> present = change.after() != null ? after : before;
        final String name = present.get("name");
        final String parentId = info.parentField() == null ? null : present.get(info.parentField());
        known.put(key(change.type(), change.id()), new Known(name, parentId));

        final ChangeContext.Call call = ChangeContext.current();
        final Action action;
        String summary = null;
        final boolean imported = call != null && call.operation() != null && call.operation().startsWith("Import");
        if (call != null && call.restore()) {
            action = Action.RESTORED;
        } else if (imported && change.after() != null) {
            action = Action.IMPORTED;
        } else if (change.before() == null) {
            action = Action.CREATED;
        } else if (change.after() == null) {
            action = Action.DELETED;
        } else if (changed.equals(List.of("status"))) {
            action = Action.SWITCHED;
            summary = before.get("status") + " → " + after.get("status");
        } else {
            action = Action.CHANGED;
        }
        final String[] place = place(change.type(), change.id());
        final long now = clock.getAsLong();
        synchronized (lock) {
            final String day = DAY.format(LocalDate.ofInstant(java.time.Instant.ofEpochMilli(now), ZoneOffset.UTC));
            try {
                if (!day.equals(currentDay)) {
                    Files.createDirectories(folder);
                    final Path file = folder.resolve(day + EXTENSION);
                    currentLines = Files.isRegularFile(file) ? countLines(file) : 0;
                    currentDay = day;
                }
                final Entry entry = new Entry(day + "-" + currentLines, now, user(), action, info.kind(), info.level(),
                        change.id(), name, place[0], parentId, place[1], call == null ? null : call.batch(),
                        change.before() == null || change.after() == null ? List.of() : changed, summary);
                final String line = mapper.writeValueAsString(new Line(entry, change.before(), change.after())) + "\n";
                Files.writeString(folder.resolve(day + EXTENSION), line, StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE, StandardOpenOption.APPEND);
                currentLines++;
                entries.add(entry);
            } catch (IOException | JacksonException exception) {
                LOGGER.warn("A change could not be written to the history in {}: {}", folder, exception.getMessage());
            }
        }
    }

    // ------------------------------------------------------------------ reading

    /** The changes of one object, the newest first */
    public List<Entry> ofObject(final String kind, final String level, final String objectId) {
        return select(entry -> entry.kind().equalsIgnoreCase(kind) && entry.level().equalsIgnoreCase(level)
                && entry.objectId().equals(objectId), Integer.MAX_VALUE);
    }

    /** The changes of a project and of everything in it, also of what was deleted, the newest first */
    public List<Entry> ofProject(final String kind, final String projectId, final int limit) {
        return select(entry -> entry.kind().equalsIgnoreCase(kind) && projectId.equals(entry.projectId()), limit);
    }

    /** The latest changes of all projects, the newest first */
    public List<Entry> latest(final String user, final String project, final Long from, final Long to, final int limit) {
        final String wantedUser = user == null ? "" : user.trim().toLowerCase(Locale.ROOT);
        final String wantedProject = project == null ? "" : project.trim().toLowerCase(Locale.ROOT);
        return select(entry -> (wantedUser.isEmpty() || entry.user().toLowerCase(Locale.ROOT).contains(wantedUser))
                && (wantedProject.isEmpty() || wantedProject.equals(String.valueOf(entry.projectId()).toLowerCase(Locale.ROOT))
                    || (entry.path() != null && projectName(entry.path()).toLowerCase(Locale.ROOT).contains(wantedProject)))
                && (from == null || entry.at() >= from)
                && (to == null || entry.at() <= to), limit);
    }

    /** One change with the fields of the object before and after it */
    public Detail detail(final String id) {
        final Line line = line(id);
        return new Detail(line.entry(), null, rows(line.before(), line.after()));
    }

    /** Two versions of one object next to each other: the object as it was after each of the two changes */
    public Detail compare(final String firstId, final String secondId) {
        final Line first = line(firstId);
        final Line second = line(secondId);
        if (!sameObject(first.entry(), second.entry())) {
            throw new HistoryException("The two changes are not of the same object");
        }
        final Line older = first.entry().at() <= second.entry().at() ? first : second;
        final Line newer = older == first ? second : first;
        return new Detail(newer.entry(), older.entry(), rows(older.after(), newer.after()));
    }

    // ------------------------------------------------------------------ restoring

    /**
     * The fields of the version that {@link #restore(String)} would put back for the given change.
     */
    public Map<String, String> restoredFields(final String id) {
        final Line line = line(id);
        final State state = line.entry().action() == Action.DELETED ? line.before() : line.after();
        return state == null ? Map.of() : fields(state);
    }

    /**
     * Puts an object back as it was after the given change. For a change that deleted the object
     * it is put back as it was before, together with what was deleted with it.
     */
    public Restored restore(final String id) {
        final Line line = line(id);
        final Entry entry = line.entry();
        final String type = type(entry);
        final List<Line> lines = new ArrayList<>();
        lines.add(line);
        if (entry.action() == Action.DELETED && entry.batch() != null) {
            lines.addAll(deletedWith(entry));
        }
        final State first = entry.action() == Action.DELETED ? line.before() : line.after();
        if (first == null) {
            throw new HistoryException("This change has no version of the object that can be restored");
        }
        final Type info = TYPES.get(type);
        if (info.parentType() != null) {
            final String parentId = fields(first).get(info.parentField());
            final Restorer parent = restorers.get(info.parentType());
            if (parent == null || parentId == null || !parent.exists(parentId)) {
                throw new HistoryException("The " + TYPES.get(info.parentType()).level().toLowerCase(Locale.ROOT)
                        + " that it belongs to does not exist any more. Restore that one first, from the history of the project or from the page of all changes");
            }
        }
        final int sizeBefore;
        synchronized (lock) {
            sizeBefore = entries.size();
        }
        final boolean started = ChangeContext.begin("RestoreHistory", true);
        try {
            lines.sort(Comparator.comparingInt(one -> TYPES.get(type(one.entry())).depth()));
            for (final Line one : lines) {
                final State state = one.entry().action() == Action.DELETED ? one.before() : one.after();
                final Restorer restorer = restorers.get(type(one.entry()));
                if (state == null || restorer == null) {
                    continue;
                }
                restorer.restore(state);
            }
        } finally {
            if (started) {
                ChangeContext.end();
            }
        }
        final int written;
        synchronized (lock) {
            written = entries.size() - sizeBefore;
        }
        return new Restored(written, written == 0 ? "The object is the same as this version already, nothing was changed"
                : written == 1 ? "The version was restored" : written + " objects were restored");
    }

    /** What was deleted in the same step as the given object and was inside it */
    private List<Line> deletedWith(final Entry top) {
        final List<Entry> same = select(entry -> entry.action() == Action.DELETED && top.batch().equals(entry.batch())
                && !entry.id().equals(top.id()), Integer.MAX_VALUE);
        final Map<String, Entry> byKey = new HashMap<>();
        same.forEach(entry -> byKey.put(key(type(entry), entry.objectId()), entry));
        final String topKey = key(type(top), top.objectId());
        final List<Line> inside = new ArrayList<>();
        for (final Entry entry : same) {
            Entry current = entry;
            for (int depth = 0; current != null && depth < 6; depth++) {
                final Type info = TYPES.get(type(current));
                if (info.parentType() == null || current.parentId() == null) {
                    break;
                }
                final String parentKey = key(info.parentType(), current.parentId());
                if (parentKey.equals(topKey)) {
                    inside.add(line(entry.id()));
                    break;
                }
                current = byKey.get(parentKey);
            }
        }
        return inside;
    }

    // ------------------------------------------------------------------ helpers

    private List<Entry> select(final java.util.function.Predicate<Entry> wanted, final int limit) {
        final List<Entry> result = new ArrayList<>();
        synchronized (lock) {
            for (int index = entries.size() - 1; index >= 0 && result.size() < limit; index--) {
                Entry entry = entries.get(index);
                if (entry.projectId() == null) {
                    // Written before its project was known, in an import for example
                    final String[] place = place(type(entry), entry.objectId());
                    if (place[0] != null) {
                        entry = new Entry(entry.id(), entry.at(), entry.user(), entry.action(), entry.kind(), entry.level(),
                                entry.objectId(), entry.name(), place[0], entry.parentId(), place[1], entry.batch(),
                                entry.fields(), entry.summary());
                        entries.set(index, entry);
                    }
                }
                if (wanted.test(entry)) {
                    result.add(entry);
                }
            }
        }
        return result;
    }

    private Line line(final String id) {
        final int dash = id == null ? -1 : id.indexOf('-');
        if (dash != 8 || !id.matches("\\d{8}-\\d{1,9}")) {
            throw new HistoryException("There is no such change");
        }
        final Path file = folder.resolve(id.substring(0, 8) + EXTENSION);
        final int number = Integer.parseInt(id.substring(9));
        synchronized (lock) {
            if (Files.isRegularFile(file)) {
                try (Stream<String> lines = Files.lines(file, StandardCharsets.UTF_8)) {
                    final String text = lines.skip(number).findFirst().orElse(null);
                    if (text != null) {
                        final Line line = mapper.readValue(text, Line.class);
                        // The entry in memory knows the project when the line was written without it
                        final Entry current = entries.stream().filter(entry -> entry.id().equals(id)).findFirst().orElse(line.entry());
                        return new Line(current, line.before(), line.after());
                    }
                } catch (IOException | JacksonException exception) {
                    throw new HistoryException("The change could not be read: " + exception.getMessage());
                }
            }
        }
        throw new HistoryException("There is no such change. The history is kept for " + days + " days");
    }

    private static boolean sameObject(final Entry first, final Entry second) {
        return first.kind().equals(second.kind()) && first.level().equals(second.level())
                && first.objectId().equals(second.objectId());
    }

    private static String type(final Entry entry) {
        for (final Map.Entry<String, Type> type : TYPES.entrySet()) {
            if (type.getValue().kind().equals(entry.kind()) && type.getValue().level().equals(entry.level())) {
                return type.getKey();
            }
        }
        throw new HistoryException("Unknown type of object: " + entry.kind() + " " + entry.level());
    }

    private static String key(final String type, final String id) {
        return type + ":" + id;
    }

    private static String getter(final String field) {
        return "get" + Character.toUpperCase(field.charAt(0)) + field.substring(1);
    }

    private static String text(final Object entity, final String getter) {
        try {
            final Method method = entity.getClass().getMethod(getter);
            final Object value = method.invoke(entity);
            return value == null ? null : value.toString();
        } catch (ReflectiveOperationException | RuntimeException exception) {
            return null;
        }
    }

    private static String projectName(final String path) {
        final int slash = path.indexOf(" / ");
        return slash < 0 ? path : path.substring(0, slash);
    }

    /** The id of the project of an object and the names from the project down to the object */
    private String[] place(final String type, final String id) {
        final List<String> names = new ArrayList<>();
        String currentType = type;
        String currentId = id;
        String projectId = null;
        for (int depth = 0; depth < 6 && currentType != null && currentId != null; depth++) {
            final Known one = known.get(key(currentType, currentId));
            final Type info = TYPES.get(currentType);
            if (one == null) {
                break;
            }
            names.add(0, one.name() == null ? currentId : one.name());
            if (info.parentType() == null) {
                projectId = currentId;
                break;
            }
            currentType = info.parentType();
            currentId = one.parentId();
        }
        return new String[]{projectId, projectId == null ? null : String.join(" / ", names)};
    }

    private static String user() {
        final Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return SYSTEM_USER;
        }
        if (authentication instanceof AnonymousAuthenticationToken) {
            return MOCK_CALL_USER;
        }
        return Objects.requireNonNullElse(authentication.getName(), SYSTEM_USER);
    }

    private static List<String> changedFields(final Map<String, String> before, final Map<String, String> after) {
        final Set<String> names = new LinkedHashSet<>(before.keySet());
        names.addAll(after.keySet());
        final List<String> changed = new ArrayList<>();
        for (final String name : names) {
            if (!NOT_A_CHANGE.contains(name) && differs(before.get(name), after.get(name))) {
                changed.add(name);
            }
        }
        return changed;
    }

    /** An empty value and no value are the same: an empty list is stored both ways */
    private static boolean differs(final String first, final String second) {
        return !Objects.requireNonNullElse(first, "").equals(Objects.requireNonNullElse(second, ""));
    }

    private static List<Row> rows(final State before, final State after) {
        final Map<String, String> first = fields(before);
        final Map<String, String> second = fields(after);
        final Set<String> names = new LinkedHashSet<>(second.keySet());
        names.addAll(first.keySet());
        final List<Row> rows = new ArrayList<>();
        for (final String name : names) {
            rows.add(new Row(name, first.get(name), second.get(name),
                    !NOT_A_CHANGE.contains(name) && differs(first.get(name), second.get(name))));
        }
        return rows;
    }

    /**
     * The stored object as a list of its fields. A value inside another one gets the names of both,
     * and the entries of a list are numbered.
     */
    static Map<String, String> fields(final State state) {
        final Map<String, String> fields = new LinkedHashMap<>();
        if (state == null || state.content() == null) {
            return fields;
        }
        try {
            final DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setExpandEntityReferences(false);
            final Element root = factory.newDocumentBuilder()
                    .parse(new InputSource(new StringReader(state.content()))).getDocumentElement();
            walk(root, "", fields);
        } catch (Exception exception) {
            fields.put("(not readable)", state.content());
        }
        if (state.attachment() != null) {
            fields.put(CONTENT_FIELD, state.attachment());
        }
        return fields;
    }

    private static void walk(final Element element, final String path, final Map<String, String> fields) {
        final NamedNodeMap attributes = element.getAttributes();
        for (int index = 0; index < attributes.getLength(); index++) {
            final Node attribute = attributes.item(index);
            if (!attribute.getNodeName().startsWith("xmlns")) {
                fields.put(path + (path.isEmpty() ? "" : ".") + "@" + attribute.getNodeName(), attribute.getNodeValue());
            }
        }
        final List<Element> children = new ArrayList<>();
        final NodeList nodes = element.getChildNodes();
        for (int index = 0; index < nodes.getLength(); index++) {
            if (nodes.item(index) instanceof Element child) {
                children.add(child);
            }
        }
        if (children.isEmpty()) {
            if (!path.isEmpty()) {
                fields.put(path, element.getTextContent());
            }
            return;
        }
        final Map<String, Integer> total = new HashMap<>();
        children.forEach(child -> total.merge(child.getNodeName(), 1, Integer::sum));
        final Map<String, Integer> seen = new HashMap<>();
        for (final Element child : children) {
            final String name = child.getNodeName();
            final int number = seen.merge(name, 1, Integer::sum);
            final String step = total.get(name) > 1 ? name + "[" + number + "]" : name;
            walk(child, path.isEmpty() ? step : path + "." + step, fields);
        }
    }

    private static int countLines(final Path file) throws IOException {
        try (Stream<String> lines = Files.lines(file, StandardCharsets.UTF_8)) {
            return (int) lines.count();
        }
    }

    private void read() {
        if (!Files.isDirectory(folder)) {
            return;
        }
        final List<Path> files;
        try (Stream<Path> list = Files.list(folder)) {
            files = list.filter(file -> file.getFileName().toString().matches("\\d{8}\\" + EXTENSION)).sorted().toList();
        } catch (IOException exception) {
            LOGGER.warn("The history in {} could not be read: {}", folder, exception.getMessage());
            return;
        }
        int broken = 0;
        for (final Path file : files) {
            final String day = file.getFileName().toString().substring(0, 8);
            int number = 0;
            try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                for (String text = reader.readLine(); text != null; text = reader.readLine(), number++) {
                    try {
                        final Line line = mapper.readValue(text, Line.class);
                        final Entry stored = line.entry();
                        // The place in the file is the id, whatever the line says
                        final Entry entry = new Entry(day + "-" + number, stored.at(), stored.user(), stored.action(),
                                stored.kind(), stored.level(), stored.objectId(), stored.name(), stored.projectId(),
                                stored.parentId(), stored.path(), stored.batch(),
                                stored.fields() == null ? List.of() : stored.fields(), stored.summary());
                        entries.add(entry);
                        known.putIfAbsent(key(type(entry), entry.objectId()), new Known(entry.name(), entry.parentId()));
                    } catch (RuntimeException exception) {
                        broken++;
                    }
                }
            } catch (IOException exception) {
                LOGGER.warn("The history file {} could not be read: {}", file, exception.getMessage());
            }
        }
        if (broken > 0) {
            LOGGER.warn("{} lines of the history in {} could not be read and are left out", broken, folder);
        }
    }

    /** Deletes the files of the days that are older than the kept number of days */
    void clean() {
        if (days == 0 || !Files.isDirectory(folder)) {
            return;
        }
        final long now = clock.getAsLong();
        final String oldest = DAY.format(LocalDate.ofInstant(java.time.Instant.ofEpochMilli(now), ZoneOffset.UTC).minusDays(days));
        synchronized (lock) {
            final Set<String> removed = new HashSet<>();
            try (Stream<Path> list = Files.list(folder)) {
                for (final Path file : list.toList()) {
                    final String name = file.getFileName().toString();
                    if (name.matches("\\d{8}\\" + EXTENSION) && name.substring(0, 8).compareTo(oldest) < 0) {
                        Files.deleteIfExists(file);
                        removed.add(name.substring(0, 8));
                    }
                }
            } catch (IOException exception) {
                LOGGER.warn("The old history in {} could not be deleted: {}", folder, exception.getMessage());
            }
            if (!removed.isEmpty()) {
                entries.removeIf(entry -> removed.contains(entry.id().substring(0, 8)));
                LOGGER.info("The history of {} days older than {} days was deleted", removed.size(), days);
            }
        }
    }
}
