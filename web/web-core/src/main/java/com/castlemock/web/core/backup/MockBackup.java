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



package com.castlemock.web.core.backup;

import com.castlemock.model.core.project.OverviewProject;
import com.castlemock.model.core.service.project.ExportedProject;
import com.castlemock.model.core.service.project.ProjectServiceFacade;
import com.castlemock.repository.backup.RepositoryStores;
import com.castlemock.repository.history.ChangeContext;
import com.castlemock.service.core.event.EventRetention;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * The backup of Castle Mock as one file, and the restore from such a file.
 * <p>
 * The file is a zip archive: every project in the format of an exported project
 * (<code>projects/rest/&lt;id&gt;.xml</code>), which the page of the projects imports one by one
 * as well; the users as their stored files, with the passwords as the hashes they are kept as;
 * the settings; and <code>backup.json</code> that lists what is inside. Nothing in it is
 * needed to read the data folder, and the data folder is not changed by a backup.
 */
@Component
public final class MockBackup implements RepositoryStores {

    private static final Logger LOGGER = LoggerFactory.getLogger(MockBackup.class);

    public static final int FORMAT = 1;
    private static final String MANIFEST = "backup.json";
    private static final String USERS = "UserFile";
    private static final String CONFIGURATION = "ConfigurationGroupFile";
    /** The settings that are kept as a file of their own in the data folder, and put back as that file */
    private static final List<String> SETTING_FILES = List.of("contact.properties", "event-retention.properties", "whats-new.properties");
    /** Kept in the backup for a restore by hand; they are counters and settings for a time, not put back by the page */
    private static final Set<String> NOT_COPIED = Set.of("rest", "soap", "grpc", "mq", "user", "configuration", "token", "tmpFiles",
            "history", "backup", "git");
    private static final Pattern PROJECT = Pattern.compile("projects/(rest|soap|grpc|mq)/([A-Za-z0-9_-]{1,64})\\.xml");
    private static final Pattern STORED = Pattern.compile("(users|configuration)/([A-Za-z0-9 ._-]{1,128})\\.xml");
    private static final Pattern NAME = Pattern.compile("<name>([^<]*)</name>");
    private static final Pattern USERNAME = Pattern.compile("<username>([^<]*)</username>");
    private static final String SEQUENCE_INDEX = "currentResponseSequenceIndex";
    private static final String SCHEDULED = "castlemock-backup-";
    private static final String BEFORE_RESTORE = "castlemock-before-restore-";
    private static final long MAX_ENTRY = 200L * 1024 * 1024;
    private static final int MAX_ENTRIES = 100_000;
    private static final long PLAN_MINUTES = 60;

    public enum Action { ADD, REPLACE, SAME }

    public record ProjectLine(String type, String id, String name, String ownerTeam) {
    }

    public record Manifest(int format, String version, long created, String createdBy, List<ProjectLine> projects,
                           List<String> users, List<String> settings, List<String> files, List<String> leftOut) {
    }

    /** The last scheduled backup */
    public record Stored(String name, long at, long size) {
    }

    /** leftOut: what the last backup written by this Castle Mock left out, as in its backup.json */
    public record Info(boolean scheduled, String folder, int keep, int hours, Stored last, int stored, String lastError,
                       List<String> leftOut, boolean users) {
    }

    public record PlanLine(String type, String id, String name, Action action) {
    }

    /** What a restore of the uploaded file would do. The token names the uploaded file for the restore itself */
    public record Plan(String token, int format, String version, long created, String createdBy,
                       List<PlanLine> projects, List<PlanLine> users, List<PlanLine> settings, List<String> notRestored,
                       List<String> leftOut) {
    }

    public record Restored(int projectsAdded, int projectsReplaced, int users, int settings, String before, String message) {
    }

    public static final class BackupException extends RuntimeException {

        private static final long serialVersionUID = 1L;

        public BackupException(final String message) {
            super(message);
        }
    }

    private record Upload(Path file, long at) {
    }

    private final Path data;
    private final Path folder;
    private final int keep;
    private final int hours;
    private final String version;
    private final ProjectServiceFacade projectServiceFacade;
    private final EventRetention eventRetention;
    private final Map<String, Store> stores = new ConcurrentHashMap<>();
    private final Map<String, Upload> uploads = new ConcurrentHashMap<>();
    private final ObjectMapper objectMapper = JsonMapper.builderWithJackson2Defaults().build();
    private volatile List<String> lastLeftOut = List.of();
    private final ScheduledExecutorService scheduler;
    private volatile String lastError;
    private final boolean scheduledUsers;

    public MockBackup(@Value("${base.file.directory}") final String baseFileDirectory,
                      @Value("${castlemock.backup.folder:}") final String folder,
                      @Value("${castlemock.backup.keep:7}") final int keep,
                      @Value("${castlemock.backup.hours:24}") final int hours,
                      @Value("${castlemock.backup.users:true}") final String users,
                      @Value("${app.version:Undefined}") final String version,
                      final ProjectServiceFacade projectServiceFacade,
                      final EventRetention eventRetention) {
        this.data = Path.of(baseFileDirectory);
        this.folder = folder == null || folder.isBlank() ? null : Path.of(folder.trim());
        this.keep = Math.max(1, keep);
        this.hours = Math.max(1, hours);
        // Only "false" leaves the users out, so a value with a typing mistake does not make the backups smaller
        this.scheduledUsers = users == null || !"false".equalsIgnoreCase(users.trim());
        this.version = version;
        this.projectServiceFacade = Objects.requireNonNull(projectServiceFacade, "projectServiceFacade");
        this.eventRetention = eventRetention;
        if (this.folder == null) {
            this.scheduler = null;
        } else {
            this.scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
                final Thread thread = new Thread(runnable, "castlemock-backup");
                thread.setDaemon(true);
                return thread;
            });
            this.scheduler.scheduleWithFixedDelay(this::scheduled, firstDelayMinutes(), this.hours * 60L, TimeUnit.MINUTES);
            LOGGER.info("A backup is written to {} every {} hours, the latest {} are kept, {}", this.folder, this.hours, this.keep,
                    this.scheduledUsers ? "with the users and their password hashes" : "without the users (CASTLEMOCK_BACKUP_USERS=false)");
        }
    }

    @PreDestroy
    public void stop() {
        if (scheduler != null) {
            scheduler.shutdownNow();
        }
    }

    @Override
    public void register(final String type, final Store store) {
        stores.put(type, store);
    }

    // The first one soon after the start when the last is older than the interval, else when it is due
    private long firstDelayMinutes() {
        final long age = scheduledFiles().stream().findFirst()
                .map(stored -> (System.currentTimeMillis() - stored.at()) / 60_000)
                .orElse(Long.MAX_VALUE);
        return Math.max(5, hours * 60L - age);
    }

    public Info info() {
        final List<Stored> files = scheduledFiles();
        return new Info(folder != null, folder == null ? null : folder.toString(), keep, hours,
                files.isEmpty() ? null : files.get(0), files.size(), lastError, lastLeftOut, scheduledUsers);
    }

    /**
     * Writes a backup into the folder of the scheduled backups now, as the schedule does.
     */
    public Info writeScheduled(final String user) {
        if (folder == null) {
            throw new BackupException("There is no folder for the backups: it is the setting CASTLEMOCK_BACKUP_FOLDER");
        }
        try {
            final Path file = writeInto(folder, SCHEDULED, user, scheduledUsers);
            prune(folder, SCHEDULED);
            lastError = null;
            LOGGER.info("The user {} wrote the backup {}, {} bytes", user, file, Files.size(file));
        } catch (IOException exception) {
            throw new BackupException("The backup could not be written to " + folder + ": " + exception.getMessage());
        }
        return info();
    }

    // Keeps the newest files with the prefix, as many as the setting says
    private void prune(final Path directory, final String prefix) throws IOException {
        final List<Path> files;
        try (Stream<Path> all = Files.list(directory)) {
            files = all.filter(file -> file.getFileName().toString().startsWith(prefix) && file.getFileName().toString().endsWith(".zip"))
                    .sorted(Comparator.comparing((Path file) -> file.getFileName().toString()).reversed())
                    .toList();
        }
        for (final Path old : files.subList(Math.min(keep, files.size()), files.size())) {
            Files.deleteIfExists(old);
        }
    }

    private static String reason(final Throwable exception) {
        Throwable cause = exception;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        final String message = cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
        return message.length() > 300 ? message.substring(0, 300) : message;
    }

    private void scheduled() {
        try {
            final Path file = writeInto(folder, SCHEDULED, "the schedule", scheduledUsers);
            prune(folder, SCHEDULED);
            lastError = null;
            LOGGER.info("The scheduled backup {} was written, {} bytes", file, Files.size(file));
        } catch (Exception exception) {
            lastError = new Date() + ": " + exception.getMessage();
            LOGGER.error("The scheduled backup could not be written to {}: {}", folder, exception.toString());
        }
    }

    // The scheduled backups in the folder, the newest first
    private List<Stored> scheduledFiles() {
        if (folder == null || !Files.isDirectory(folder)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(folder)) {
            return files
                    .filter(file -> file.getFileName().toString().startsWith(SCHEDULED)
                            && file.getFileName().toString().endsWith(".zip"))
                    .map(file -> {
                        try {
                            return new Stored(file.getFileName().toString(), Files.getLastModifiedTime(file).toMillis(), Files.size(file));
                        } catch (IOException exception) {
                            return null;
                        }
                    })
                    .filter(Objects::nonNull)
                    .sorted(Comparator.comparingLong(Stored::at).reversed())
                    .toList();
        } catch (IOException exception) {
            return List.of();
        }
    }

    private Path writeInto(final Path directory, final String prefix, final String user) throws IOException {
        // The state before a restore is written whole, the users too: it is what the restore is undone with
        return writeInto(directory, prefix, user, true);
    }

    private Path writeInto(final Path directory, final String prefix, final String user, final boolean withUsers) throws IOException {
        Files.createDirectories(directory);
        final String name = prefix + new SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date()) + ".zip";
        final Path temporary = directory.resolve(name + ".tmp");
        try (OutputStream output = Files.newOutputStream(temporary)) {
            write(output, user, withUsers);
        }
        return Files.move(temporary, directory.resolve(name), StandardCopyOption.REPLACE_EXISTING);
    }

    /**
     * Writes a backup of everything, as it is now. What cannot be read (a resource whose file is
     * missing, a project that cannot be exported, a file that is being replaced) does not stop it:
     * it is left out, named in backup.json and logged as one WARN line. The stored objects of
     * projects that no longer exist are not in a backup, since only the projects are exported.
     */
    public Manifest write(final OutputStream output, final String user) throws IOException {
        return write(output, user, true);
    }

    /**
     * @param withUsers False leaves the users out: their files hold the password hashes, and a file
     *                  that is passed on should not carry them (CASTLEMOCK-0064). A restore of such
     *                  a file leaves the users as they are.
     */
    public synchronized Manifest write(final OutputStream output, final String user, final boolean withUsers) throws IOException {
        final List<ProjectLine> projects = new ArrayList<>();
        final List<String> leftOut = new ArrayList<>();
        final Map<String, String> entries = new LinkedHashMap<>();
        for (final OverviewProject project : projectServiceFacade.findAll().stream()
                .sorted(Comparator.comparing(OverviewProject::getType).thenComparing(OverviewProject::getName)).toList()) {
            final Optional<ExportedProject> exported;
            try {
                exported = projectServiceFacade.exportProjectForBackup(project.getType(), project.getId());
            } catch (RuntimeException exception) {
                final String reason = "The " + project.getType().toUpperCase() + " project " + project.getName() + " ("
                        + project.getId() + ") is left out: " + reason(exception);
                LOGGER.warn(reason);
                leftOut.add(reason);
                continue;
            }
            if (exported.isPresent()) {
                entries.put("projects/" + project.getType() + "/" + project.getId() + ".xml", exported.get().project());
                leftOut.addAll(exported.get().leftOut());
                projects.add(new ProjectLine(project.getType(), project.getId(), project.getName(),
                        project.getOwnerTeam().orElse(null)));
            }
        }
        final List<String> users = new ArrayList<>();
        (withUsers ? stored(USERS) : Map.<String, String>of()).forEach((id, content) -> {
            entries.put("users/" + id + ".xml", content);
            users.add(first(USERNAME, content, id));
        });
        final List<String> settings = new ArrayList<>();
        stored(CONFIGURATION).forEach((id, content) -> {
            entries.put("configuration/" + id + ".xml", content);
            settings.add(id);
        });
        final Map<String, Path> files = new TreeMap<>();
        for (final String name : SETTING_FILES) {
            if (Files.isRegularFile(data.resolve(name))) {
                files.put("settings/" + name, data.resolve(name));
                settings.add(name);
            }
        }
        final List<String> others = new ArrayList<>();
        try (Stream<Path> top = Files.list(data)) {
            for (final Path path : top.sorted().toList()) {
                final String name = path.getFileName().toString();
                if (NOT_COPIED.contains(name) || SETTING_FILES.contains(name) || name.endsWith(".tmp")) {
                    continue;
                }
                if (Files.isRegularFile(path)) {
                    files.put("files/" + name, path);
                    others.add(name);
                } else if (Files.isDirectory(path)) {
                    try (Stream<Path> inside = Files.walk(path)) {
                        for (final Path file : inside.filter(Files::isRegularFile).sorted().toList()) {
                            final String relative = data.relativize(file).toString().replace('\\', '/');
                            files.put("files/" + relative, file);
                            others.add(relative);
                        }
                    }
                }
            }
        }
        // The files are read before backup.json is written, so that it names the ones that could not be
        final Map<String, byte[]> copied = new LinkedHashMap<>();
        for (final Map.Entry<String, Path> entry : files.entrySet()) {
            try {
                copied.put(entry.getKey(), Files.readAllBytes(entry.getValue()));
            } catch (IOException exception) {
                // A file that is being replaced at this moment is left out, the backup is not stopped for it
                final String reason = "The file " + data.relativize(entry.getValue()) + " is left out: " + exception;
                LOGGER.warn(reason);
                leftOut.add(reason);
                final String listed = entry.getKey().substring(entry.getKey().indexOf('/') + 1);
                (entry.getKey().startsWith("settings/") ? settings : others).remove(listed);
            }
        }
        final Manifest manifest = new Manifest(FORMAT, version, System.currentTimeMillis(), user, projects, users, settings,
                others, List.copyOf(leftOut));
        try (ZipOutputStream zip = new ZipOutputStream(output, StandardCharsets.UTF_8)) {
            zip.putNextEntry(new ZipEntry(MANIFEST));
            zip.write(objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(manifest));
            zip.closeEntry();
            for (final Map.Entry<String, String> entry : entries.entrySet()) {
                zip.putNextEntry(new ZipEntry(entry.getKey()));
                zip.write(entry.getValue().getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
            for (final Map.Entry<String, byte[]> entry : copied.entrySet()) {
                zip.putNextEntry(new ZipEntry(entry.getKey()));
                zip.write(entry.getValue());
                zip.closeEntry();
            }
        }
        lastLeftOut = manifest.leftOut();
        return manifest;
    }

    /**
     * Keeps an uploaded backup file for a restore and tells what the restore would do.
     */
    public Plan plan(final InputStream upload) throws IOException {
        forgetOldUploads();
        final Path file = Files.createTempFile("castlemock-restore-", ".zip");
        Files.copy(upload, file, StandardCopyOption.REPLACE_EXISTING);
        final String token = UUID.randomUUID().toString();
        try {
            final Plan plan = plan(token, file);
            uploads.put(token, new Upload(file, System.currentTimeMillis()));
            return plan;
        } catch (RuntimeException | IOException exception) {
            Files.deleteIfExists(file);
            throw exception;
        }
    }

    private Plan plan(final String token, final Path file) throws IOException {
        final Content content = read(file);
        final Map<String, String> existingProjects = new LinkedHashMap<>();
        projectServiceFacade.findAll().forEach(project -> existingProjects.put(project.getType() + "/" + project.getId(), project.getName()));
        final List<PlanLine> projects = new ArrayList<>();
        content.projects().forEach((key, exported) -> {
            final String[] parts = key.split("/");
            final Action action = !existingProjects.containsKey(key) ? Action.ADD
                    : projectServiceFacade.exportProjectForBackup(parts[0], parts[1]).map(current -> sameProject(current.project(), exported)).orElse(false)
                    ? Action.SAME : Action.REPLACE;
            projects.add(new PlanLine(parts[0], parts[1], content.projectNames().getOrDefault(key, first(NAME, exported, parts[1])), action));
        });
        final List<PlanLine> users = lines("user", content.users(), stored(USERS), USERNAME);
        final List<PlanLine> settings = new ArrayList<>(lines("configuration", content.configuration(), stored(CONFIGURATION), null));
        content.settingFiles().forEach((name, bytes) -> {
            final Path current = data.resolve(name);
            Action action = Action.ADD;
            try {
                if (Files.isRegularFile(current)) {
                    action = java.util.Arrays.equals(Files.readAllBytes(current), bytes) ? Action.SAME : Action.REPLACE;
                }
            } catch (IOException exception) {
                action = Action.REPLACE;
            }
            settings.add(new PlanLine("file", name, name, action));
        });
        final Manifest manifest = content.manifest();
        return new Plan(token, manifest.format(), manifest.version(), manifest.created(), manifest.createdBy(),
                projects, users, settings, manifest.files() == null ? List.of() : manifest.files(),
                manifest.leftOut() == null ? List.of() : manifest.leftOut());
    }

    /**
     * Two exported projects hold the same when they differ only in the order of their parts: the
     * order in which the applications, methods and responses are written is not kept by an export,
     * and the counter of the response strategy Sequence moves with the calls.
     */
    static boolean sameProject(final String first, final String second) {
        if (first.equals(second)) {
            return true;
        }
        try {
            return canonical(parse(first)).equals(canonical(parse(second)));
        } catch (Exception exception) {
            return false;
        }
    }

    private static Element parse(final String xml) throws Exception {
        final DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);
        return factory.newDocumentBuilder().parse(new InputSource(new StringReader(xml))).getDocumentElement();
    }

    private static String canonical(final Element element) {
        final List<String> children = new ArrayList<>();
        final StringBuilder text = new StringBuilder();
        final NodeList nodes = element.getChildNodes();
        for (int index = 0; index < nodes.getLength(); index++) {
            final Node node = nodes.item(index);
            if (node instanceof Element child) {
                // The counter that the response strategy Sequence moves at each call is not a difference
                if (!SEQUENCE_INDEX.equals(child.getNodeName())) {
                    children.add(canonical(child));
                }
            } else if (node.getNodeType() == Node.TEXT_NODE || node.getNodeType() == Node.CDATA_SECTION_NODE) {
                text.append(node.getNodeValue());
            }
        }
        children.sort(Comparator.naturalOrder());
        final List<String> attributes = new ArrayList<>();
        for (int index = 0; index < element.getAttributes().getLength(); index++) {
            final Node attribute = element.getAttributes().item(index);
            attributes.add(attribute.getNodeName() + "=" + attribute.getNodeValue());
        }
        attributes.sort(Comparator.naturalOrder());
        // The text of an element with children is the white space between them
        return "<" + element.getNodeName() + attributes + ">" + (children.isEmpty() ? text.toString() : String.join("", children))
                + "</" + element.getNodeName() + ">";
    }

    private static List<PlanLine> lines(final String type, final Map<String, String> backup, final Map<String, String> current,
                                        final Pattern name) {
        final List<PlanLine> lines = new ArrayList<>();
        backup.forEach((id, content) -> lines.add(new PlanLine(type, id, name == null ? id : first(name, content, id),
                !current.containsKey(id) ? Action.ADD : current.get(id).equals(content) ? Action.SAME : Action.REPLACE)));
        return lines;
    }

    /**
     * Restores from the uploaded file that the token of a plan names: everything, or the given
     * projects ("rest/id", "soap/id", "grpc/id", "mq/id"). What is the same already is left as it is, and nothing that
     * is not in the file is deleted. A restore of everything writes a backup of the current state first.
     */
    public synchronized Restored restore(final String token, final boolean everything, final List<String> chosen,
                                         final String user) throws IOException {
        final Upload upload = token == null ? null : uploads.get(token);
        if (upload == null || !Files.isRegularFile(upload.file())) {
            throw new BackupException("The uploaded backup file is not there any more. Choose the file again");
        }
        final Plan plan = plan(token, upload.file());
        final Content content = read(upload.file());
        if (!everything) {
            if (chosen == null || chosen.isEmpty()) {
                throw new BackupException("Choose the projects to restore");
            }
            for (final String key : chosen) {
                if (!content.projects().containsKey(key)) {
                    throw new BackupException("The project " + key + " is not in the backup file");
                }
            }
        }
        final boolean differs = Stream.of(plan.projects(), plan.users(), plan.settings())
                .flatMap(List::stream)
                .anyMatch(line -> line.action() != Action.SAME);
        String before = null;
        if (everything && differs) {
            final Path directory = folder != null ? folder : data.resolve("backup");
            before = writeInto(directory, BEFORE_RESTORE, user).toString();
            prune(directory, BEFORE_RESTORE);
            LOGGER.info("Before the restore of everything by {} the current state was written to {}", user, before);
        }
        int added = 0;
        int replaced = 0;
        int users = 0;
        int settings = 0;
        final boolean started = ChangeContext.begin("ImportFromBackup", false);
        try {
            for (final PlanLine line : plan.projects()) {
                final String key = line.type() + "/" + line.id();
                if (line.action() == Action.SAME || (!everything && !chosen.contains(key))) {
                    continue;
                }
                // A project of the file that cannot be loaded leaves the project that is here as it was
                final Optional<String> current = line.action() == Action.REPLACE
                        ? projectServiceFacade.exportProjectForBackup(line.type(), line.id()).map(ExportedProject::project) : Optional.empty();
                if (line.action() == Action.REPLACE) {
                    projectServiceFacade.deleteProject(line.type(), line.id());
                }
                try {
                    projectServiceFacade.importProject(line.type(), content.projects().get(key));
                } catch (RuntimeException exception) {
                    LOGGER.warn("The {} project {} ({}) of the backup could not be loaded: {}", line.type(), line.name(),
                            line.id(), exception.toString());
                    current.ifPresent(exported -> projectServiceFacade.importProject(line.type(), exported));
                    throw new BackupException("The project " + line.name() + " of the backup file cannot be loaded, "
                            + "so it was left as it was and the restore stopped there"
                            + (added + replaced > 0 ? " after " + (added + replaced) + " projects" : "")
                            + ": " + reason(exception));
                }
                if (line.action() == Action.REPLACE) {
                    replaced++;
                } else {
                    added++;
                }
                LOGGER.info("The user {} restored the {} project {} ({}) from a backup of {}: {}", user,
                        line.type().toUpperCase(java.util.Locale.ROOT), line.name(), line.id(),
                        new Date(plan.created()), line.action() == Action.REPLACE ? "replaced" : "added");
            }
        } finally {
            if (started) {
                ChangeContext.end();
            }
        }
        if (everything) {
            users = restoreStored(USERS, content.users(), plan.users());
            settings = restoreStored(CONFIGURATION, content.configuration(), plan.settings());
            for (final PlanLine line : plan.settings()) {
                if ("file".equals(line.type()) && line.action() != Action.SAME) {
                    Files.write(data.resolve(line.id()), content.settingFiles().get(line.id()));
                    settings++;
                }
            }
            if (eventRetention != null) {
                eventRetention.reload();
            }
            LOGGER.info("The user {} restored everything from a backup of {}: {} projects added, {} replaced, {} users, {} settings",
                    user, new Date(plan.created()), added, replaced, users, settings);
        }
        final int total = added + replaced + users + settings;
        return new Restored(added, replaced, users, settings, before, total == 0
                ? "Everything was the same as in the backup already, nothing was changed"
                : "Restored: " + added + " projects added, " + replaced + " replaced"
                + (everything ? ", " + users + " users and " + settings + " settings written" : ""));
    }

    private int restoreStored(final String type, final Map<String, String> backup, final List<PlanLine> lines) {
        final Store store = stores.get(type);
        int written = 0;
        if (store == null) {
            return written;
        }
        for (final PlanLine line : lines) {
            if (line.action() != Action.SAME && backup.containsKey(line.id()) && !"file".equals(line.type())) {
                store.restore(backup.get(line.id()));
                written++;
            }
        }
        return written;
    }

    private record Content(Manifest manifest, Map<String, String> projects, Map<String, String> projectNames,
                           Map<String, String> users, Map<String, String> configuration, Map<String, byte[]> settingFiles) {
    }

    // Only the entries with the names a backup has are read; anything else in the file is not touched
    private Content read(final Path file) throws IOException {
        Manifest manifest = null;
        final Map<String, String> projects = new TreeMap<>();
        final Map<String, String> users = new TreeMap<>();
        final Map<String, String> configuration = new TreeMap<>();
        final Map<String, byte[]> settingFiles = new TreeMap<>();
        try (ZipFile zip = new ZipFile(file.toFile(), StandardCharsets.UTF_8)) {
            if (zip.size() > MAX_ENTRIES) {
                throw new BackupException("The file has too many entries to be a backup of Castle Mock");
            }
            for (final ZipEntry entry : zip.stream().toList()) {
                final String name = entry.getName();
                final Matcher project = PROJECT.matcher(name);
                final Matcher stored = STORED.matcher(name);
                final boolean setting = name.startsWith("settings/") && SETTING_FILES.contains(name.substring(9));
                if (entry.isDirectory() || !(MANIFEST.equals(name) || project.matches() || stored.matches() || setting)) {
                    continue;
                }
                if (entry.getSize() > MAX_ENTRY) {
                    throw new BackupException("The entry " + name + " of the file is too large");
                }
                final byte[] bytes;
                try (InputStream input = zip.getInputStream(entry)) {
                    bytes = input.readNBytes((int) Math.min(Integer.MAX_VALUE, MAX_ENTRY + 1));
                }
                if (bytes.length > MAX_ENTRY) {
                    throw new BackupException("The entry " + name + " of the file is too large");
                }
                if (MANIFEST.equals(name)) {
                    manifest = objectMapper.readValue(bytes, Manifest.class);
                } else if (project.matches()) {
                    projects.put(project.group(1) + "/" + project.group(2), new String(bytes, StandardCharsets.UTF_8));
                } else if (stored.matches()) {
                    ("users".equals(stored.group(1)) ? users : configuration).put(stored.group(2), new String(bytes, StandardCharsets.UTF_8));
                } else {
                    settingFiles.put(name.substring(9), bytes);
                }
            }
        } catch (java.util.zip.ZipException exception) {
            throw new BackupException("The file is not a zip archive: " + exception.getMessage());
        } catch (tools.jackson.core.JacksonException exception) {
            throw new BackupException("The file backup.json of the archive cannot be read: " + exception.getOriginalMessage());
        }
        if (manifest == null) {
            throw new BackupException("The file is not a backup of Castle Mock: there is no backup.json in it");
        }
        if (manifest.format() > FORMAT) {
            throw new BackupException("The backup was made by a newer version of Castle Mock (" + manifest.version() + ") and cannot be read by this one");
        }
        final Map<String, String> names = new TreeMap<>();
        if (manifest.projects() != null) {
            manifest.projects().forEach(line -> names.put(line.type() + "/" + line.id(), line.name()));
        }
        return new Content(manifest, projects, names, users, configuration, settingFiles);
    }

    /** The stored files of every object of a type, by the id of the object */
    public Map<String, String> contents(final String type) {
        return stored(type);
    }

    /** The second file of an object, for the types that have one, else null */
    public String attachment(final String type, final String id) {
        final Store store = stores.get(type);
        return store == null ? null : store.attachment(id);
    }

    private Map<String, String> stored(final String type) {
        final Store store = stores.get(type);
        return store == null ? Map.of() : store.all();
    }

    private static String first(final Pattern pattern, final String content, final String otherwise) {
        final Matcher matcher = pattern.matcher(content);
        return matcher.find() ? matcher.group(1) : otherwise;
    }

    private void forgetOldUploads() {
        final long limit = System.currentTimeMillis() - PLAN_MINUTES * 60_000;
        uploads.entrySet().removeIf(entry -> {
            if (entry.getValue().at() < limit) {
                try {
                    Files.deleteIfExists(entry.getValue().file());
                } catch (IOException exception) {
                    LOGGER.debug("Unable to delete {}", entry.getValue().file());
                }
                return true;
            }
            return false;
        });
    }

}
