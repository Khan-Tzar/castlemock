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


package com.castlemock.web.core.git;

import com.castlemock.repository.history.RepositoryChangeListener.State;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * The projects as files in a folder, for a git repository: one folder per project, and in it the
 * structure of the project.
 * <pre>
 * soap/&lt;project&gt;/project.xml
 * soap/&lt;project&gt;/resources/&lt;name&gt;.settings.xml and &lt;name&gt;.wsdl
 * soap/&lt;project&gt;/&lt;port&gt;/port.xml
 * soap/&lt;project&gt;/&lt;port&gt;/&lt;operation&gt;/operation.xml
 * soap/&lt;project&gt;/&lt;port&gt;/&lt;operation&gt;/responses/&lt;name&gt;.settings.xml and &lt;name&gt;.xml
 * grpc/&lt;project&gt;/project.xml
 * grpc/&lt;project&gt;/protos/&lt;name&gt;.settings.xml and &lt;name&gt;.proto
 * grpc/&lt;project&gt;/&lt;service&gt;/service.xml
 * grpc/&lt;project&gt;/&lt;service&gt;/&lt;method&gt;/method.xml
 * grpc/&lt;project&gt;/&lt;service&gt;/&lt;method&gt;/responses/&lt;name&gt;.settings.xml and &lt;name&gt;.json
 * mq/&lt;project&gt;/project.xml
 * mq/&lt;project&gt;/&lt;channel&gt;/channel.xml
 * mq/&lt;project&gt;/&lt;channel&gt;/responses/&lt;name&gt;.settings.xml and &lt;name&gt;.xml or .json
 * rest/&lt;project&gt;/&lt;application&gt;/&lt;resource&gt;/&lt;method&gt;/responses/&lt;name&gt;.settings.xml and &lt;name&gt;.json
 * </pre>
 * The settings of an object are its stored file, without what a mock call changes and without
 * the body of a mock response, which is a file of its own, as it is. The id of every object is
 * in its settings, so the folder is read back without anything else.
 * <p>
 * Not safe for more than one thread: the caller uses one thread.
 */
final class GitTree {

    enum Result { WRITTEN, SAME, NO_PARENT }

    record Type(String kind, String level, String parentType, String parentField, int depth, String leafFolder) {

        boolean leaf() {
            return leafFolder != null;
        }
    }

    private record Place(String type, String id, String name, String parentKey, Path home, String base, List<String> files) {
    }

    private record Rendered(String name, String parentId, String settings, String payload, String extension) {
    }

    /**
     * An object as a person left it in the folder of a project: its settings with the id of the
     * folder it is in as its parent, without what a mock call changes and without the body, and
     * the body or the content of a WSDL as it is. The path is the settings file, for a refusal.
     */
    record Found(String type, String id, String path, String settings, String payload) {
    }

    static final Map<String, Type> TYPES = new LinkedHashMap<>();
    private static final Map<String, String> ROOTS = new HashMap<>();
    private static final String SETTINGS = ".settings.xml";
    private static final Set<String> RESERVED = new HashSet<>(Set.of("responses", "resources"));
    /** Moved by every mock call: not a setting */
    private static final Set<String> NOT_WRITTEN = Set.of("currentResponseSequenceIndex");
    /** An address can carry a user and a password */
    private static final Set<String> ADDRESSES = Set.of("forwardedEndpoint", "originalEndpoint");
    private static final int MAX_NAME = 100;
    /** An id is the name of a stored file: nothing that leaves the folder */
    private static final java.util.regex.Pattern ID = java.util.regex.Pattern.compile("[A-Za-z0-9_-]{1,64}");
    private static final Map<String, String> ELEMENTS = new HashMap<>();

    static {
        TYPES.put("RestProjectFile", new Type("rest", "project", null, null, 0, null));
        TYPES.put("SoapProjectFile", new Type("soap", "project", null, null, 0, null));
        TYPES.put("RestApplicationFile", new Type("rest", "application", "RestProjectFile", "projectId", 1, null));
        TYPES.put("SoapPortFile", new Type("soap", "port", "SoapProjectFile", "projectId", 1, null));
        TYPES.put("SoapResourceFile", new Type("soap", "resource", "SoapProjectFile", "projectId", 1, "resources"));
        TYPES.put("RestResourceFile", new Type("rest", "resource", "RestApplicationFile", "applicationId", 2, null));
        TYPES.put("SoapOperationFile", new Type("soap", "operation", "SoapPortFile", "portId", 2, null));
        TYPES.put("RestMethodFile", new Type("rest", "method", "RestResourceFile", "resourceId", 3, null));
        TYPES.put("SoapMockResponseFile", new Type("soap", "mock response", "SoapOperationFile", "operationId", 3, "responses"));
        TYPES.put("RestMockResponseFile", new Type("rest", "mock response", "RestMethodFile", "methodId", 4, "responses"));
        TYPES.put("GrpcProjectFile", new Type("grpc", "project", null, null, 0, null));
        TYPES.put("GrpcProtoServiceFile", new Type("grpc", "service", "GrpcProjectFile", "projectId", 1, null));
        TYPES.put("GrpcProtoFileFile", new Type("grpc", "proto file", "GrpcProjectFile", "projectId", 1, "protos"));
        TYPES.put("GrpcMethodFile", new Type("grpc", "method", "GrpcProtoServiceFile", "protoServiceId", 2, null));
        TYPES.put("GrpcMockResponseFile", new Type("grpc", "mock response", "GrpcMethodFile", "methodId", 3, "responses"));
        TYPES.put("MqProjectFile", new Type("mq", "project", null, null, 0, null));
        TYPES.put("MqChannelFile", new Type("mq", "channel", "MqProjectFile", "projectId", 1, null));
        TYPES.put("MqMockResponseFile", new Type("mq", "mock response", "MqChannelFile", "channelId", 2, "responses"));
        TYPES.forEach((type, info) -> {
            final String element = type.substring(0, type.length() - "File".length());
            ROOTS.put(Character.toLowerCase(element.charAt(0)) + element.substring(1), type);
            ELEMENTS.put(type, Character.toLowerCase(element.charAt(0)) + element.substring(1));
            if (!info.leaf()) {
                RESERVED.add(info.level() + ".xml");
            }
        });
    }

    private final Path root;
    private final Map<String, Place> index = new HashMap<>();
    /** The names taken in a folder, in lower case, with the object that has each */
    private final Map<Path, Map<String, String>> used = new HashMap<>();

    GitTree(final Path root) {
        this.root = root;
    }

    static String key(final String type, final String id) {
        return type + ":" + id;
    }

    Set<String> keys() {
        return new HashSet<>(index.keySet());
    }

    int size() {
        return index.size();
    }

    /** The names from the project down to the object, or null when the object is not in the folder */
    String path(final String key) {
        final List<String> names = new ArrayList<>();
        Place place = index.get(key);
        if (place == null) {
            return null;
        }
        for (int depth = 0; place != null && depth < 8; depth++) {
            names.add(0, place.name() == null || place.name().isBlank() ? place.id() : place.name());
            place = place.parentKey() == null ? null : index.get(place.parentKey());
        }
        return String.join(" / ", names);
    }

    // ------------------------------------------------------------------ reading the folder

    /** Reads the folder: which object is where */
    void scan() {
        index.clear();
        used.clear();
        for (final String kind : List.of("rest", "soap", "grpc", "mq")) {
            final Path top = root.resolve(kind);
            if (!Files.isDirectory(top)) {
                continue;
            }
            final List<Path> files;
            try (Stream<Path> all = Files.walk(top)) {
                files = all.filter(Files::isRegularFile).sorted().toList();
            } catch (IOException exception) {
                throw new UncheckedIOException(exception);
            }
            for (final Path file : files) {
                final String name = file.getFileName().toString();
                final boolean container = RESERVED.contains(name) && name.endsWith(".xml");
                final boolean leaf = name.endsWith(SETTINGS);
                if (container || leaf) {
                    read(file, name, leaf);
                }
            }
        }
    }

    private void read(final Path file, final String fileName, final boolean leaf) {
        final Element element;
        try {
            element = parse(Files.readString(file, StandardCharsets.UTF_8)).getDocumentElement();
        } catch (IOException | RuntimeException exception) {
            // Not a file of ours, or damaged: it is written again or deleted by the next full write
            return;
        }
        final String type = ROOTS.get(element.getNodeName());
        final Type info = type == null ? null : TYPES.get(type);
        final String id = text(element, "id");
        if (info == null || id == null || info.leaf() != leaf || index.containsKey(key(type, id))) {
            return;
        }
        final Path folder = file.getParent();
        final String parentKey = info.parentType() == null ? null : key(info.parentType(), text(element, info.parentField()));
        final Place place;
        if (leaf) {
            if (!folder.getFileName().toString().equals(info.leafFolder())) {
                return;
            }
            final String base = fileName.substring(0, fileName.length() - SETTINGS.length());
            final List<String> files = new ArrayList<>(List.of(fileName));
            try (Stream<Path> siblings = Files.list(folder)) {
                siblings.map(sibling -> sibling.getFileName().toString())
                        .filter(sibling -> sibling.startsWith(base + ".") && sibling.indexOf('.', base.length() + 1) < 0)
                        .sorted().forEach(files::add);
            } catch (IOException exception) {
                throw new UncheckedIOException(exception);
            }
            place = new Place(type, id, text(element, "name"), parentKey, folder, base, files);
        } else {
            if (!fileName.equals(info.level() + ".xml")) {
                return;
            }
            place = new Place(type, id, text(element, "name"), parentKey, folder, folder.getFileName().toString(), List.of(fileName));
        }
        put(place);
    }

    // ------------------------------------------------------------------ writing

    /**
     * Writes an object as it is stored now: a new object, a changed one, or one with a new name,
     * which moves its files.
     */
    Result apply(final String type, final String id, final State state) {
        final Type info = TYPES.get(type);
        final Rendered rendered = render(info, state, true);
        final String key = key(type, id);
        final Path siblings;
        final String parentKey;
        if (info.parentType() == null) {
            siblings = root.resolve(info.kind());
            parentKey = null;
        } else {
            parentKey = key(info.parentType(), rendered.parentId());
            final Place parent = index.get(parentKey);
            if (parent == null) {
                return Result.NO_PARENT;
            }
            siblings = info.leaf() ? parent.home().resolve(info.leafFolder()) : parent.home();
        }
        Place existing = index.get(key);
        if (existing != null && !siblings(existing).equals(siblings)) {
            remove(key);
            existing = null;
        }
        String wanted = rendered.name() == null ? "" : rendered.name();
        if (rendered.extension() != null && ("SoapResourceFile".equals(type) || "GrpcProtoFileFile".equals(type))
                && wanted.toLowerCase(Locale.ROOT).endsWith("." + rendered.extension())) {
            wanted = wanted.substring(0, wanted.length() - rendered.extension().length() - 1);
        }
        final String safeId = clean(id, "object");
        final String desired = clean(wanted, safeId);
        final String base;
        if (existing != null && (existing.base().equals(desired) || existing.base().equals(desired + "-" + safeId))) {
            base = existing.base();
        } else {
            final String holder = used.getOrDefault(siblings, Map.of()).get(desired.toLowerCase(Locale.ROOT));
            base = RESERVED.contains(desired.toLowerCase(Locale.ROOT)) || (holder != null && !holder.equals(key))
                    ? desired + "-" + safeId : desired;
        }
        try {
            boolean written = false;
            final Place place;
            if (info.leaf()) {
                final Map<String, String> files = new LinkedHashMap<>();
                files.put(base + SETTINGS, rendered.settings());
                if (rendered.payload() != null) {
                    files.put(base + "." + rendered.extension(), rendered.payload());
                }
                if (existing != null) {
                    for (final String old : existing.files()) {
                        if (!files.containsKey(old)) {
                            written |= Files.deleteIfExists(existing.home().resolve(old));
                        }
                    }
                }
                Files.createDirectories(siblings);
                for (final Map.Entry<String, String> file : files.entrySet()) {
                    written |= write(siblings.resolve(file.getKey()), file.getValue());
                }
                place = new Place(type, id, rendered.name(), parentKey, siblings, base, new ArrayList<>(files.keySet()));
            } else {
                final Path home = siblings.resolve(base);
                if (existing != null && !existing.home().equals(home)) {
                    Files.createDirectories(siblings);
                    Files.move(existing.home(), home, StandardCopyOption.ATOMIC_MOVE);
                    moved(existing.home(), home);
                    written = true;
                }
                Files.createDirectories(home);
                final String fileName = info.level() + ".xml";
                written |= write(home.resolve(fileName), rendered.settings());
                place = new Place(type, id, rendered.name(), parentKey, home, base, List.of(fileName));
            }
            forget(index.get(key));
            put(place);
            return written ? Result.WRITTEN : Result.SAME;
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    /** Deletes the files of an object and, for a project, a port and the like, everything in it */
    boolean remove(final String key) {
        final Place place = index.get(key);
        if (place == null) {
            return false;
        }
        try {
            if (TYPES.get(place.type()).leaf()) {
                for (final String file : place.files()) {
                    Files.deleteIfExists(place.home().resolve(file));
                }
                deleteIfEmpty(place.home());
                forget(place);
            } else {
                deleteFolder(place.home());
                for (final Place inside : new ArrayList<>(index.values())) {
                    if (inside.home().startsWith(place.home())) {
                        forget(inside);
                    }
                }
            }
            return true;
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    /**
     * Deletes what is in the folders of the projects and belongs to no object. After every object
     * was written, the folder is then exactly what Castle Mock has.
     */
    boolean prune(final Set<String> keptProjects) {
        final Set<Path> kept = new HashSet<>();
        keptProjects.stream().map(index::get).filter(java.util.Objects::nonNull).forEach(place -> kept.add(place.home()));
        final Set<Path> owned = new HashSet<>();
        index.values().forEach(place -> place.files().forEach(file -> owned.add(place.home().resolve(file))));
        boolean deleted = false;
        try {
            for (final String kind : List.of("rest", "soap", "grpc", "mq")) {
                final Path top = root.resolve(kind);
                if (!Files.isDirectory(top)) {
                    continue;
                }
                final List<Path> all;
                try (Stream<Path> walk = Files.walk(top)) {
                    all = walk.sorted(Comparator.reverseOrder()).toList();
                }
                for (final Path path : all) {
                    if (kept.stream().anyMatch(path::startsWith)) {
                        continue;
                    }
                    if (Files.isRegularFile(path) && !owned.contains(path)) {
                        Files.delete(path);
                        deleted = true;
                    } else if (Files.isDirectory(path)) {
                        deleteIfEmpty(path);
                    }
                }
            }
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        return deleted;
    }

    // ------------------------------------------------------------------ reading a project back

    /** The project that an object in the folder belongs to, by the folder it is in; null when it is not in the folder */
    String projectOf(final String key) {
        final Place place = index.get(key);
        if (place == null) {
            return null;
        }
        if (TYPES.get(place.type()).parentType() == null) {
            return key;
        }
        for (final Place project : index.values()) {
            if (TYPES.get(project.type()).parentType() == null && place.home().startsWith(project.home())) {
                return key(project.type(), project.id());
            }
        }
        return null;
    }

    /** The folder of a project or another object, from the top of the repository, or null */
    String folder(final String key) {
        final Place place = index.get(key);
        return place == null ? null : relative(place.home());
    }

    /** The key of the parent that a stored object names, or null for a project */
    static String parentKey(final String type, final String content) {
        final Type info = TYPES.get(type);
        if (info == null || info.parentType() == null) {
            return null;
        }
        return key(info.parentType(), text(parse(content).getDocumentElement(), info.parentField()));
    }

    /**
     * Reads the folder of a project as a person left it in the branch, every object of it by its
     * key. The structure of the folder decides where an object belongs, not what its file says.
     *
     * @throws IllegalArgumentException with the reason and the file, when the folder cannot be
     *                                  loaded: a file that is missing or cannot be read, an id that is used twice
     */
    Map<String, Found> read(final String projectKey) {
        final Place project = index.get(projectKey);
        if (project == null) {
            throw new IllegalArgumentException("The folder of the project is not in the branch");
        }
        final Map<String, Found> found = new LinkedHashMap<>();
        container(project.type(), project.home(), null, found);
        if (!found.containsKey(projectKey)) {
            throw new IllegalArgumentException(relative(project.home().resolve(TYPES.get(project.type()).level() + ".xml"))
                    + ": the id of the project was changed. The id of a project stays as it is");
        }
        return found;
    }

    private void container(final String type, final Path folder, final String parentId, final Map<String, Found> found) {
        final Type info = TYPES.get(type);
        final Path file = folder.resolve(info.level() + ".xml");
        if (!Files.isRegularFile(file)) {
            throw new IllegalArgumentException(relative(folder) + ": the folder has no " + info.level() + ".xml");
        }
        final String id = one(type, file, parentId, null, found);
        for (final Path inside : list(folder)) {
            if (!Files.isDirectory(inside)) {
                continue;
            }
            final String name = inside.getFileName().toString();
            String leafType = null;
            String containerType = null;
            for (final Map.Entry<String, Type> child : TYPES.entrySet()) {
                if (type.equals(child.getValue().parentType())) {
                    if (child.getValue().leaf() && name.equals(child.getValue().leafFolder())) {
                        leafType = child.getKey();
                    } else if (!child.getValue().leaf()) {
                        containerType = child.getKey();
                    }
                }
            }
            if (leafType != null) {
                leaves(leafType, inside, id, found);
            } else if (containerType != null) {
                container(containerType, inside, id, found);
            } else {
                throw new IllegalArgumentException(relative(inside) + ": a " + info.level() + " has no folders but "
                        + TYPES.values().stream().filter(child -> child.leaf() && type.equals(child.parentType()))
                        .map(child -> "\"" + child.leafFolder() + "\"").findFirst().orElse("none"));
            }
        }
    }

    private void leaves(final String type, final Path folder, final String parentId, final Map<String, Found> found) {
        final Type info = TYPES.get(type);
        final List<Path> files = list(folder);
        final List<String> bases = new ArrayList<>();
        for (final Path file : files) {
            final String name = file.getFileName().toString();
            if (Files.isDirectory(file)) {
                throw new IllegalArgumentException(relative(file) + ": the folder \"" + info.leafFolder() + "\" has files only");
            }
            if (name.endsWith(SETTINGS)) {
                bases.add(name.substring(0, name.length() - SETTINGS.length()));
            }
        }
        final Map<String, Path> payloads = new HashMap<>();
        for (final Path file : files) {
            final String name = file.getFileName().toString();
            if (name.endsWith(SETTINGS)) {
                continue;
            }
            final String base = bases.stream()
                    .filter(one -> name.startsWith(one + ".") && name.indexOf('.', one.length() + 1) < 0)
                    .findFirst().orElse(null);
            if (base == null) {
                throw new IllegalArgumentException(relative(file) + ": the file belongs to no " + info.level()
                        + ". A " + info.level() + " is <name>" + SETTINGS + " with "
                        + ("mock response".equals(info.level()) ? "its body in <name>.xml, <name>.json or <name>.txt" : "its content in <name>.wsdl or <name>.xsd"));
            }
            if (payloads.put(base, file) != null) {
                throw new IllegalArgumentException(relative(file) + ": the " + info.level() + " \"" + base + "\" has more than one file next to its settings");
            }
        }
        for (final String base : bases) {
            final Path payload = payloads.get(base);
            if (payload == null && !"mock response".equals(info.level())) {
                throw new IllegalArgumentException(relative(folder.resolve(base + SETTINGS)) + ": the content of the "
                        + info.level() + " is missing: " + base + ".wsdl or " + base + ".xsd");
            }
            one(type, folder.resolve(base + SETTINGS), parentId, payload, found);
        }
    }

    private String one(final String type, final Path file, final String parentId, final Path payloadFile, final Map<String, Found> found) {
        final Type info = TYPES.get(type);
        final String path = relative(file);
        final Document document;
        final String payload;
        try {
            document = parse(Files.readString(file, StandardCharsets.UTF_8));
            payload = payloadFile == null ? null : Files.readString(payloadFile, StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new IllegalArgumentException(path + ": the file cannot be read: " + exception.getMessage(), exception);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException(path + ": the file is not XML that can be read: "
                    + exception.getMessage().replace("The stored file could not be read: ", ""), exception);
        }
        final Element element = document.getDocumentElement();
        if (!ELEMENTS.get(type).equals(element.getNodeName())) {
            throw new IllegalArgumentException(path + ": the file is a <" + element.getNodeName() + ">, a <"
                    + ELEMENTS.get(type) + "> belongs here");
        }
        final String id = text(element, "id");
        if (id == null || !ID.matcher(id.trim()).matches()) {
            throw new IllegalArgumentException(path + ": " + (id == null || id.isBlank() ? "the file has no <id>"
                    : "the id \"" + id + "\" has other characters than letters, digits, - and _ or is longer than 64"));
        }
        final String key = key(type, id.trim());
        final Found same = found.get(key);
        if (same != null) {
            throw new IllegalArgumentException(path + ": the id " + id.trim() + " is used by " + same.path()
                    + " too. Every " + info.level() + " has an id of its own");
        }
        for (Node child = element.getFirstChild(); child != null; ) {
            final Node next = child.getNextSibling();
            if (child.getNodeType() == Node.ELEMENT_NODE) {
                final String name = child.getNodeName();
                if (NOT_WRITTEN.contains(name) || name.equals(info.parentField())
                        || ("body".equals(name) && payloadFile != null)) {
                    element.removeChild(child);
                } else if ("id".equals(name)) {
                    child.setTextContent(id.trim());
                }
            }
            child = next;
        }
        if (info.parentField() != null) {
            final Element parent = document.createElement(info.parentField());
            parent.setTextContent(parentId);
            element.appendChild(parent);
        }
        String body = payload;
        if ("mock response".equals(info.level()) && payloadFile == null) {
            // The body written in the settings themselves
            for (Node child = element.getFirstChild(); child != null; child = child.getNextSibling()) {
                if (child.getNodeType() == Node.ELEMENT_NODE && "body".equals(child.getNodeName())) {
                    body = child.getTextContent();
                    element.removeChild(child);
                    break;
                }
            }
        }
        found.put(key, new Found(type, id.trim(), path, serialize(document), body));
        return id.trim();
    }

    /**
     * The stored file of an object loaded from the folder: its settings, the body put back, what a
     * mock call changes and the user and password of an address taken from the object as Castle
     * Mock has it now (null for a new object).
     *
     * @throws IllegalArgumentException when an address hides a user and password that Castle Mock does not have
     */
    static State stored(final Found found, final State current) {
        final Type info = TYPES.get(found.type());
        final Document document = parse(found.settings());
        final Element element = document.getDocumentElement();
        final Element now = current == null ? null : parse(current.content()).getDocumentElement();
        for (Node child = element.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child.getNodeType() == Node.ELEMENT_NODE && ADDRESSES.contains(child.getNodeName())
                    && child.getTextContent().contains("://***@")) {
                final String before = now == null ? null : text(now, child.getNodeName());
                if (before == null || !withoutUser(before).equals(child.getTextContent())) {
                    throw new IllegalArgumentException(found.path() + ": the address in <" + child.getNodeName()
                            + "> hides a user and password with ***, and Castle Mock has no such address to take them from. "
                            + "Write the address without *** (with the user and password, or without them)");
                }
                child.setTextContent(before);
            }
        }
        for (final String name : NOT_WRITTEN) {
            final String before = now == null ? null : text(now, name);
            if (before != null || "SoapOperationFile".equals(found.type()) || "RestMethodFile".equals(found.type())
                    || "GrpcMethodFile".equals(found.type()) || "MqChannelFile".equals(found.type())) {
                final Element kept = document.createElement(name);
                kept.setTextContent(before == null ? "0" : before);
                element.appendChild(kept);
            }
        }
        String attachment = null;
        if ("mock response".equals(info.level())) {
            if (found.payload() != null) {
                final Element body = document.createElement("body");
                body.setTextContent(found.payload());
                element.appendChild(body);
            }
        } else if (info.leaf()) {
            attachment = found.payload();
        }
        return new State(serialize(document), attachment);
    }

    /** The settings and the body of a stored object as one text, to see whether two states are the same */
    static String comparable(final String type, final State state) {
        final Rendered rendered = render(TYPES.get(type), state, false);
        // The order of the settings does not matter: the loaded ones have the parent at the end
        final Document document = parse(rendered.settings());
        final Element element = document.getDocumentElement();
        final List<Node> children = new ArrayList<>();
        for (Node child = element.getFirstChild(); child != null; child = child.getNextSibling()) {
            children.add(child);
        }
        children.forEach(element::removeChild);
        children.stream().filter(child -> child.getNodeType() == Node.ELEMENT_NODE)
                .sorted(Comparator.comparing(Node::getNodeName)).forEach(element::appendChild);
        return serialize(document) + "\u0000" + (rendered.payload() == null ? "" : rendered.payload());
    }

    private String relative(final Path path) {
        return root.relativize(path).toString().replace('\\', '/');
    }

    // What is in a folder, without what git and editors keep (names that start with a dot)
    private static List<Path> list(final Path folder) {
        try (Stream<Path> inside = Files.list(folder)) {
            return inside.filter(path -> !path.getFileName().toString().startsWith(".")).sorted().toList();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    // ------------------------------------------------------------------ helpers

    private static Path siblings(final Place place) {
        return TYPES.get(place.type()).leaf() ? place.home() : place.home().getParent();
    }

    private void put(final Place place) {
        index.put(key(place.type(), place.id()), place);
        used.computeIfAbsent(siblings(place), folder -> new HashMap<>())
                .put(place.base().toLowerCase(Locale.ROOT), key(place.type(), place.id()));
    }

    private void forget(final Place place) {
        if (place == null) {
            return;
        }
        final String key = key(place.type(), place.id());
        index.remove(key);
        final Map<String, String> names = used.get(siblings(place));
        if (names != null) {
            names.remove(place.base().toLowerCase(Locale.ROOT), key);
            if (names.isEmpty()) {
                used.remove(siblings(place));
            }
        }
    }

    // A folder was moved: everything in it is at the new place
    private void moved(final Path from, final Path to) {
        final List<Place> places = new ArrayList<>(index.values());
        index.clear();
        used.clear();
        for (final Place place : places) {
            put(place.home().startsWith(from)
                    ? new Place(place.type(), place.id(), place.name(), place.parentKey(),
                            to.resolve(from.relativize(place.home())), place.home().equals(from) ? to.getFileName().toString() : place.base(),
                            place.files())
                    : place);
        }
    }

    private static boolean write(final Path file, final String content) throws IOException {
        final byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        if (Files.isRegularFile(file) && Arrays.equals(Files.readAllBytes(file), bytes)) {
            return false;
        }
        Files.write(file, bytes);
        return true;
    }

    private static void deleteIfEmpty(final Path folder) throws IOException {
        if (Files.isDirectory(folder)) {
            try (Stream<Path> inside = Files.list(folder)) {
                if (inside.findAny().isPresent()) {
                    return;
                }
            }
            Files.delete(folder);
        }
    }

    private static void deleteFolder(final Path folder) throws IOException {
        if (!Files.exists(folder)) {
            return;
        }
        final List<Path> all;
        try (Stream<Path> walk = Files.walk(folder)) {
            all = walk.sorted(Comparator.reverseOrder()).toList();
        }
        for (final Path path : all) {
            Files.deleteIfExists(path);
        }
    }

    /**
     * A name as a file name: what a file system or git does not take is replaced, and a name
     * that leaves nothing gets the fallback.
     */
    static String clean(final String name, final String fallback) {
        final StringBuilder result = new StringBuilder();
        boolean space = false;
        for (final int point : (name == null ? "" : name).codePoints().toArray()) {
            if (Character.isWhitespace(point)) {
                space = result.length() > 0;
                continue;
            }
            if (space) {
                result.append(' ');
                space = false;
            }
            if (point < 0x20 || point == 0x7f || "<>:\"/\\|?*".indexOf(point) >= 0) {
                result.append('_');
            } else {
                result.appendCodePoint(point);
            }
        }
        String text = result.toString().replaceAll("^[._ ]+", "");
        if (text.length() > MAX_NAME) {
            text = text.substring(0, MAX_NAME);
        }
        text = text.replaceAll("[. ]+$", "");
        if (text.toLowerCase(Locale.ROOT).endsWith(".settings")) {
            text = text.substring(0, text.length() - ".settings".length()) + "_settings";
        }
        return text.isEmpty() ? fallback : text;
    }

    private static Rendered render(final Type info, final State state, final boolean hideUsers) {
        final Document document = parse(state.content());
        final Element element = document.getDocumentElement();
        final String name = text(element, "name");
        final String parentId = info.parentField() == null ? null : text(element, info.parentField());
        String payload = null;
        String extension = null;
        if ("mock response".equals(info.level())) {
            payload = text(element, "body");
            extension = payload == null ? null : extension(payload);
        } else if (info.leaf()) {
            payload = state.attachment();
            final String resourceType = text(element, "type");
            extension = "WSDL".equals(resourceType) ? "wsdl" : "SCHEMA".equals(resourceType) ? "xsd"
                    : "PROTO".equals(resourceType) ? "proto" : "xml";
        }
        for (Node child = element.getFirstChild(); child != null; ) {
            final Node next = child.getNextSibling();
            if (child.getNodeType() == Node.ELEMENT_NODE) {
                if (NOT_WRITTEN.contains(child.getNodeName()) || ("body".equals(child.getNodeName()) && payload != null)) {
                    element.removeChild(child);
                } else if (hideUsers && ADDRESSES.contains(child.getNodeName())) {
                    child.setTextContent(withoutUser(child.getTextContent()));
                }
            }
            child = next;
        }
        return new Rendered(name, parentId, serialize(document), payload, extension);
    }

    /** The user and the password of an address are not written: https://user:secret@host becomes https://***@host */
    static String withoutUser(final String address) {
        return address == null ? null : address.replaceAll("(?<=://)[^/@\\s]+@", "***@");
    }

    private static String extension(final String body) {
        final String start = body.stripLeading();
        return start.startsWith("<") ? "xml" : start.startsWith("{") || start.startsWith("[") ? "json" : "txt";
    }

    private static String text(final Element element, final String name) {
        for (Node child = element.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child.getNodeType() == Node.ELEMENT_NODE && child.getNodeName().equals(name)) {
                return child.getTextContent();
            }
        }
        return null;
    }

    private static Document parse(final String content) {
        try {
            final DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            return factory.newDocumentBuilder().parse(new InputSource(new StringReader(content)));
        } catch (Exception exception) {
            throw new IllegalArgumentException("The stored file could not be read: " + exception.getMessage(), exception);
        }
    }

    private static String serialize(final Document document) {
        strip(document.getDocumentElement());
        document.setXmlStandalone(true);
        try {
            final TransformerFactory factory = TransformerFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            final Transformer transformer = factory.newTransformer();
            transformer.setOutputProperty(OutputKeys.INDENT, "yes");
            transformer.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
            transformer.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "2");
            final StringWriter writer = new StringWriter();
            transformer.transform(new DOMSource(document), new StreamResult(writer));
            final String text = writer.toString().replace("\r\n", "\n").replaceFirst("\\?>(?=<)", "?>\n");
            return text.endsWith("\n") ? text : text + "\n";
        } catch (Exception exception) {
            throw new IllegalStateException("The settings could not be written: " + exception.getMessage(), exception);
        }
    }

    // The line breaks between the elements are written again by the indentation
    private static void strip(final Element element) {
        boolean elements = false;
        for (Node child = element.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child.getNodeType() == Node.ELEMENT_NODE) {
                elements = true;
                strip((Element) child);
            }
        }
        if (!elements) {
            return;
        }
        for (Node child = element.getFirstChild(); child != null; ) {
            final Node next = child.getNextSibling();
            if (child.getNodeType() == Node.TEXT_NODE && child.getTextContent().isBlank()) {
                element.removeChild(child);
            }
            child = next;
        }
    }
}
