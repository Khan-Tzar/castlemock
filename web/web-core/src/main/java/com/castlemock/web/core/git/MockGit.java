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

import com.castlemock.model.core.ServiceProcessor;
import com.castlemock.repository.history.ChangeContext;
import com.castlemock.repository.history.RepositoryChangeListener;
import com.castlemock.service.core.user.input.ReadUserByUsernameInput;
import com.castlemock.service.core.user.output.ReadUserByUsernameOutput;
import com.castlemock.web.core.backup.MockBackup;
import jakarta.annotation.PreDestroy;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.RebaseCommand;
import org.eclipse.jgit.api.RebaseResult;
import org.eclipse.jgit.api.ResetCommand;
import org.eclipse.jgit.api.errors.GitAPIException;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.lib.RefUpdate;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.lib.StoredConfig;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.transport.CredentialsProvider;
import org.eclipse.jgit.transport.PushResult;
import org.eclipse.jgit.transport.RefSpec;
import org.eclipse.jgit.transport.RemoteRefUpdate;
import org.eclipse.jgit.transport.UsernamePasswordCredentialsProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * A copy of every project in a git repository, written by Castle Mock after each change.
 * <p>
 * With the address of a repository in the settings, every project is a folder of files in it
 * ({@link GitTree}), and a change of a project is a commit with the user who made it as the
 * author. The changes come from the file repositories, as for the history, so every way of
 * changing an object is covered. They are collected for a short time and written by one thread;
 * a repository that cannot be reached never stops a change: the commits are kept in the folder
 * <code>git</code> of the data folder and pushed later.
 * <p>
 * Castle Mock only writes here. What somebody else pushed to the branch stays in the history of
 * the branch, and the files of the projects are written again as Castle Mock has them.
 */
@Component
public class MockGit implements RepositoryChangeListener {

    public record Status(boolean enabled, String url, String branch, int objects, int pending, int unpushed,
                         String lastCommit, String lastCommitMessage, Long lastCommitAt, Long lastPushAt, String lastError,
                         int pollSeconds, List<Managed> managed) {
    }

    /**
     * A project that is managed in git: the folder it is read from, the last change that was
     * loaded, and the last change that was refused with its reason (empty once a change is loaded).
     */
    public record Managed(String kind, String projectId, String name, String folder, String loadedCommit, Long loadedAt,
                          String refused, String refusedCommit, Long refusedAt) {
    }

    private record Pending(Change change, String user, String email, String batch, String operation, boolean restore) {
    }

    private static final Logger LOGGER = LoggerFactory.getLogger(MockGit.class);
    private static final String SYSTEM_NAME = "Castle Mock";
    private static final String SYSTEM_EMAIL = "castlemock@localhost";
    private static final String README = "README.md";
    private static final int MAX_LINES = 30;
    private static final int RETRY_MINUTES = 5;
    private static final String MANAGED_FILE = "git-managed.txt";
    /** The kinds of objects whose text is kept in a file of its own: the WSDL and schema files, the .proto files */
    private static final java.util.Set<String> ATTACHED = java.util.Set.of("SoapResourceFile", "GrpcProtoFileFile");
    private static final Map<String, String> PROJECT_TYPES = Map.of("rest", "RestProjectFile", "soap", "SoapProjectFile",
            "grpc", "GrpcProjectFile", "mq", "MqProjectFile");

    private final boolean enabled;
    private final String url;
    private final String branch;
    private final CredentialsProvider credentials;
    private final int delay;
    private final Path folder;
    private final Function<String, Map<String, String>> contents;
    private final java.util.function.BiFunction<String, String, String> attachments;
    private final Function<String, String> emails;
    private final ScheduledExecutorService executor;
    private final ConcurrentLinkedQueue<Pending> queue = new ConcurrentLinkedQueue<>();
    private final AtomicBoolean planned = new AtomicBoolean();
    private final Map<String, String> emailOfUser = new ConcurrentHashMap<>();
    private final Map<String, Restorer> restorers = new ConcurrentHashMap<>();
    /** The keys of the projects that are managed in git, as GitTree has them */
    private final Set<String> managed = ConcurrentHashMap.newKeySet();
    private final Map<String, Managed> loads = new ConcurrentHashMap<>();
    private final int poll;
    /** Something changed since the last load: the branch, or an object in Castle Mock (a restore, for example) */
    private final AtomicBoolean reload = new AtomicBoolean(true);

    // Used by the one thread of the executor only
    private Git git;
    private GitTree tree;

    private volatile int objects;
    private volatile int unpushed;
    private volatile String lastCommit;
    private volatile String lastCommitMessage;
    private volatile Long lastCommitAt;
    private volatile Long lastPushAt;
    private volatile String lastError;

    @Autowired
    public MockGit(@Value("${base.file.directory}") final String baseFileDirectory,
                   @Value("${castlemock.git.url:}") final String url,
                   @Value("${castlemock.git.branch:main}") final String branch,
                   @Value("${castlemock.git.username:castlemock}") final String username,
                   @Value("${castlemock.git.token:}") final String token,
                   @Value("${castlemock.git.delay:10}") final int delay,
                   @Value("${castlemock.git.poll:60}") final int poll,
                   final ObjectProvider<MockBackup> mockBackup,
                   final ObjectProvider<ServiceProcessor> serviceProcessor) {
        this(Path.of(baseFileDirectory, "git"), url, branch, username, token, delay, poll,
                type -> mockBackup.getObject().contents(type),
                (type, id) -> mockBackup.getObject().attachment(type, id),
                user -> {
                    final ReadUserByUsernameOutput output = serviceProcessor.getObject()
                            .process(ReadUserByUsernameInput.builder().username(user).build());
                    return output.getUser().flatMap(found -> found.getEmail()).orElse(null);
                });
    }

    MockGit(final Path folder, final String url, final String branch, final String username, final String token,
            final int delay, final int poll, final Function<String, Map<String, String>> contents,
            final java.util.function.BiFunction<String, String, String> attachments,
            final Function<String, String> emails) {
        this.folder = folder;
        this.url = url == null ? "" : url.trim();
        this.enabled = !this.url.isEmpty();
        this.branch = branch == null || branch.isBlank() ? "main" : branch.trim();
        this.credentials = token == null || token.isBlank() ? null
                : new UsernamePasswordCredentialsProvider(username == null || username.isBlank() ? "castlemock" : username.trim(), token.trim());
        this.delay = Math.max(0, delay);
        this.poll = Math.max(5, poll);
        this.contents = contents;
        this.attachments = attachments;
        this.emails = emails;
        if (!enabled) {
            this.executor = null;
            return;
        }
        this.executor = Executors.newSingleThreadScheduledExecutor(runnable -> {
            final Thread thread = new Thread(runnable, "castlemock-git");
            thread.setDaemon(true);
            return thread;
        });
        LOGGER.info("Every project is written to the git repository {}, branch {}", shown(this.url), this.branch);
        readManaged();
    }

    /** The repositories have read their files: the first full write, and the retries from now on */
    @EventListener(ApplicationReadyEvent.class)
    public void started() {
        if (enabled) {
            executor.execute(() -> guarded("The first write to the git repository", this::everything));
            executor.scheduleWithFixedDelay(() -> guarded("The retry of the write to the git repository", this::retry),
                    RETRY_MINUTES, RETRY_MINUTES, TimeUnit.MINUTES);
            executor.scheduleWithFixedDelay(() -> guarded("The read of the git repository", this::poll),
                    poll, poll, TimeUnit.SECONDS);
        }
    }

    @PreDestroy
    public void stop() {
        if (!enabled) {
            return;
        }
        try {
            // What was changed in the last seconds is committed; the push waits for the next start if it has to
            executor.submit(() -> guarded("The last write to the git repository", () -> written(false))).get(20, TimeUnit.SECONDS);
        } catch (Exception exception) {
            LOGGER.warn("The last changes were not written to git before the stop: {}", exception.toString());
        }
        executor.shutdownNow();
    }

    public Status status() {
        final List<Managed> list = managed.stream()
                .map(key -> loads.getOrDefault(key, new Managed(kindOf(key), idOf(key), null, null, null, null, null, null, null)))
                .sorted(Comparator.comparing((Managed one) -> one.name() == null ? one.projectId() : one.name(), String.CASE_INSENSITIVE_ORDER))
                .toList();
        return new Status(enabled, enabled ? shown(url) : null, enabled ? branch : null,
                objects, queue.size(), unpushed, lastCommit, lastCommitMessage, lastCommitAt, lastPushAt, lastError,
                poll, list);
    }

    /** Whether the project is managed in git: it is loaded from the repository and not changed on its page */
    public boolean managed(final String kind, final String projectId) {
        final String type = kind == null ? null : PROJECT_TYPES.get(kind.toLowerCase(java.util.Locale.ROOT));
        return enabled && type != null && projectId != null && managed.contains(GitTree.key(type, projectId));
    }

    /** The folder of a project in the repository, when it is known */
    public String folder(final String kind, final String projectId) {
        final String type = kind == null ? null : PROJECT_TYPES.get(kind.toLowerCase(java.util.Locale.ROOT));
        final Managed one = type == null ? null : loads.get(GitTree.key(type, projectId));
        return one == null ? null : one.folder();
    }

    /**
     * Marks a project as managed in git, or not any more. When it is marked, Castle Mock writes
     * it once more as it has it, and from then on it is loaded from the branch. When the mark is
     * taken away, Castle Mock writes it again after each change, as every other project.
     * Waits until it is done, for at most two minutes.
     *
     * @throws IllegalArgumentException when there is no such project
     */
    public Status manage(final String kind, final String projectId, final boolean on) {
        if (!enabled) {
            throw new IllegalStateException("There is no git repository: it is the setting CASTLEMOCK_GIT_URL");
        }
        final String type = kind == null ? null : PROJECT_TYPES.get(kind.toLowerCase(java.util.Locale.ROOT));
        if (type == null || projectId == null) {
            throw new IllegalArgumentException("The kind of a project is rest, soap, grpc or mq");
        }
        final String key = GitTree.key(type, projectId);
        final Future<?> done = executor.submit(() -> {
            if (on && !contents.apply(type).containsKey(projectId)) {
                throw new IllegalArgumentException("There is no " + kind.toUpperCase(java.util.Locale.ROOT) + " project " + projectId);
            }
            open();
            if (on) {
                // The repository gets the project as Castle Mock has it, and gives it from now on
                managed.remove(key);
                try {
                    integrate();
                } catch (GitAPIException | IOException exception) {
                    lastError = new java.util.Date() + ": " + reason(exception);
                }
                full("Castle Mock wrote every project");
                managed.add(key);
                writeManaged();
                load();
            } else {
                managed.remove(key);
                loads.remove(key);
                writeManaged();
                full("Castle Mock wrote every project");
            }
            guarded("The push to the git repository", () -> push(true));
            return null;
        });
        try {
            done.get(2, TimeUnit.MINUTES);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        } catch (java.util.concurrent.ExecutionException exception) {
            if (exception.getCause() instanceof IllegalArgumentException refused) {
                throw refused;
            }
            throw new IllegalStateException(reason(exception.getCause()), exception.getCause());
        } catch (java.util.concurrent.TimeoutException exception) {
            // It goes on; the status says how far it is
        }
        LOGGER.info("The {} project {} is {}", kind.toUpperCase(java.util.Locale.ROOT), projectId,
                on ? "managed in git from now on" : "not managed in git any more");
        return status();
    }

    /**
     * Writes every project again as Castle Mock has it and pushes. For the page of the
     * administrator; waits until it is done, for at most two minutes.
     */
    public Status writeEverything() {
        if (!enabled) {
            throw new IllegalStateException("There is no git repository: it is the setting CASTLEMOCK_GIT_URL");
        }
        final Future<?> done = executor.submit(() -> guarded("The write to the git repository", this::everything));
        try {
            done.get(2, TimeUnit.MINUTES);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        } catch (Exception exception) {
            // It goes on; the status says how far it is
        }
        return status();
    }

    /** For tests: reads the branch now, as the timer does, and waits for it */
    void pollNow() throws Exception {
        executor.submit(() -> guarded("The read of the git repository", this::poll)).get(1, TimeUnit.MINUTES);
    }

    /** For tests: writes the collected changes now and waits for it */
    void flush() throws Exception {
        executor.submit(() -> guarded("The write of a change to the git repository", () -> written(true))).get(1, TimeUnit.MINUTES);
    }

    // ------------------------------------------------------------------ the repositories

    @Override
    public boolean tracks(final String type) {
        return enabled && GitTree.TYPES.containsKey(type);
    }

    @Override
    public void register(final String type, final Restorer restorer) {
        // For the projects that are managed in git
        restorers.put(type, restorer);
    }

    @Override
    public void loaded(final String type, final Object entity) {
        // The first full write reads every object itself
    }

    @Override
    public void changed(final Change change) {
        if (!tracks(change.type())) {
            return;
        }
        final ChangeContext.Call call = ChangeContext.current();
        final Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        final String user = authentication == null ? SYSTEM_NAME
                : authentication instanceof AnonymousAuthenticationToken || authentication.getName() == null
                ? SYSTEM_NAME + " (mock call)" : authentication.getName();
        if (!user.equals(SYSTEM_NAME + " (mock call)")) {
            // What a mock call counts is not loaded from git
            reload.set(true);
        }
        queue.add(new Pending(change, user, email(user), call == null ? null : call.batch(),
                call == null ? null : call.operation(), call != null && call.restore()));
        if (planned.compareAndSet(false, true)) {
            executor.schedule(() -> guarded("The write of a change to the git repository", () -> written(true)),
                    delay, TimeUnit.SECONDS);
        }
    }

    private String email(final String user) {
        if (user.startsWith(SYSTEM_NAME)) {
            return SYSTEM_EMAIL;
        }
        return emailOfUser.computeIfAbsent(user, name -> {
            String email = null;
            try {
                email = emails.apply(name);
            } catch (RuntimeException exception) {
                // The commit is written without the address of the user
            }
            return email == null || !email.matches("[^\\s<>@]+@[^\\s<>@]+") ? name.replaceAll("[\\s<>@]", "_") + "@castlemock.invalid" : email;
        });
    }

    // ------------------------------------------------------------------ the one thread

    private interface Step {
        void run() throws Exception;
    }

    // Nothing that goes wrong here may end the thread or reach the user who changed a mock
    private void guarded(final String what, final Step step) {
        try {
            step.run();
        } catch (Exception | LinkageError exception) {
            lastError = new java.util.Date() + ": " + reason(exception);
            LOGGER.warn("{} did not succeed and is tried again later: {}", what, reason(exception));
        }
    }

    private void retry() throws Exception {
        if (git == null) {
            everything();
        } else if (!queue.isEmpty()) {
            written(true);
        } else if (unpushed > 0 || lastError != null) {
            push(true);
        }
    }

    /** What was merged into the branch: loaded into the projects that are managed in git */
    private void poll() throws Exception {
        if (managed.isEmpty()) {
            return;
        }
        if (git == null) {
            everything();
            return;
        }
        final boolean changed;
        try {
            changed = integrate();
        } catch (GitAPIException | IOException exception) {
            lastError = new java.util.Date() + ": " + reason(exception);
            return;
        }
        if (changed) {
            full("Castle Mock wrote every project after the branch was changed in the repository");
        }
        if (changed || reload.get()) {
            load();
        }
        if (unpushed > 0) {
            push(true);
        }
    }

    /** Opens the folder, takes what is in the repository, writes every project and pushes */
    private void everything() throws Exception {
        open();
        try {
            integrate();
        } catch (GitAPIException | IOException exception) {
            // Not reachable now: the commits are made here and pushed later
            lastError = new java.util.Date() + ": " + reason(exception);
            LOGGER.warn("The git repository {} could not be read: {}", shown(url), reason(exception));
        }
        queue.clear();
        full("Castle Mock wrote every project");
        load();
        push(true);
    }

    /** The collected changes: one commit per change, or per step of a user that changed several objects */
    private void written(final boolean push) throws Exception {
        planned.set(false);
        if (git == null) {
            everything();
            return;
        }
        final Map<String, List<Pending>> groups = new LinkedHashMap<>();
        int single = 0;
        for (Pending pending = queue.poll(); pending != null; pending = queue.poll()) {
            groups.computeIfAbsent(pending.batch() == null ? "single-" + single++ : pending.batch(), key -> new ArrayList<>()).add(pending);
        }
        boolean again = false;
        for (final List<Pending> group : groups.values()) {
            again |= !commit(group);
        }
        if (again) {
            full("Castle Mock wrote every project");
        }
        if (push && !groups.isEmpty()) {
            push(true);
        }
    }

    // False when an object could not be placed, so that everything is written again
    private boolean commit(final List<Pending> all) throws GitAPIException, IOException {
        // A project that is managed in git is written by the repository, not here
        final List<Pending> group = managed.isEmpty() ? all : all.stream().filter(one -> !inManaged(one.change())).toList();
        if (group.isEmpty()) {
            return true;
        }
        final List<String> lines = new ArrayList<>();
        final List<Pending> writes = new ArrayList<>(group.stream().filter(one -> one.change().after() != null)
                .sorted(Comparator.comparingInt(one -> GitTree.TYPES.get(one.change().type()).depth())).toList());
        boolean complete = true;
        boolean progress = true;
        while (!writes.isEmpty() && progress) {
            progress = false;
            for (final Pending one : new ArrayList<>(writes)) {
                final Change change = one.change();
                final String key = GitTree.key(change.type(), change.id());
                final boolean known = tree.path(key) != null;
                final GitTree.Result result = tree.apply(change.type(), change.id(), change.after());
                if (result == GitTree.Result.NO_PARENT) {
                    continue;
                }
                writes.remove(one);
                progress = true;
                if (result == GitTree.Result.WRITTEN) {
                    lines.add(line(one, known ? "Changed" : "Added", key));
                }
            }
        }
        if (!writes.isEmpty()) {
            complete = false;
        }
        final Set<String> deleted = new HashSet<>();
        for (final Pending one : group.stream().filter(one -> one.change().after() == null)
                .sorted(Comparator.comparingInt(one -> GitTree.TYPES.get(one.change().type()).depth())).toList()) {
            final String key = GitTree.key(one.change().type(), one.change().id());
            final String line = line(one, "Deleted", key);
            if (tree.remove(key) && deleted.add(key)) {
                lines.add(line);
            }
        }
        if (lines.isEmpty()) {
            return complete;
        }
        final Pending first = group.get(0);
        final StringBuilder message = new StringBuilder(lines.get(0));
        if (lines.size() > 1) {
            message.append(" and ").append(lines.size() - 1).append(lines.size() == 2 ? " more object" : " more objects").append("\n");
            lines.stream().limit(MAX_LINES).forEach(line -> message.append("\n").append(line));
            if (lines.size() > MAX_LINES) {
                message.append("\n...");
            }
        }
        commit(first.user(), first.email(), message.toString());
        return complete;
    }

    private boolean inManaged(final Change change) {
        final String key = GitTree.key(change.type(), change.id());
        String project = tree.projectOf(key);
        if (project == null) {
            final State state = change.after() != null ? change.after() : change.before();
            try {
                final String parent = state == null ? null : GitTree.parentKey(change.type(), state.content());
                project = GitTree.TYPES.get(change.type()).parentType() == null ? key : parent == null ? null : tree.projectOf(parent);
            } catch (IllegalArgumentException exception) {
                project = null;
            }
        }
        return project != null && managed.contains(project);
    }

    private String line(final Pending one, final String verb, final String key) {
        final GitTree.Type info = GitTree.TYPES.get(one.change().type());
        final String operation = one.operation() == null ? "" : one.operation();
        final String action = one.restore() ? "Restored" : operation.startsWith("Import") && !"Deleted".equals(verb) ? "Imported" : verb;
        final String path = tree.path(key);
        return action + " the " + info.kind().toUpperCase(java.util.Locale.ROOT) + " " + info.level() + " \""
                + (path == null ? one.change().id() : path) + "\"";
    }

    /** Every object as it is stored now; what is in the folders of the projects and is not an object is deleted */
    private void full(final String message) throws GitAPIException, IOException {
        tree.scan();
        final Set<String> present = new HashSet<>();
        final Stored all = stored();
        for (final String key : tree.keys()) {
            final String project = tree.projectOf(key);
            if (project != null && managed.contains(project)) {
                present.add(key);
            }
        }
        for (final String type : GitTree.TYPES.keySet()) {
            for (final Map.Entry<String, String> stored : all.contents().get(type).entrySet()) {
                final String project = all.projectOf(GitTree.key(type, stored.getKey()));
                if (project != null && managed.contains(project)) {
                    continue;
                }
                final String attachment = ATTACHED.contains(type) ? attachments.apply(type, stored.getKey()) : null;
                try {
                    if (tree.apply(type, stored.getKey(), new State(stored.getValue(), attachment)) != GitTree.Result.NO_PARENT) {
                        present.add(GitTree.key(type, stored.getKey()));
                    }
                } catch (IllegalArgumentException exception) {
                    LOGGER.warn("The object {} {} is not written to git: {}", type, stored.getKey(), exception.getMessage());
                }
            }
        }
        for (final String key : tree.keys()) {
            if (!present.contains(key)) {
                tree.remove(key);
            }
        }
        tree.prune(managed);
        final Path readme = folder.resolve(README);
        if (!Files.exists(readme)) {
            Files.writeString(readme, """
                    # Castle Mock projects

                    This branch is written by Castle Mock: every project is a folder under `rest/`, `soap/`, `grpc/` or `mq/`, \
                    and every change of a project in Castle Mock is a commit here, with the user who made it as the author.

                    The files are a copy. A change made here is not loaded into Castle Mock, and the files of the \
                    projects are written again as Castle Mock has them; except for the projects that an \
                    administrator marked as managed in git: those are loaded from here, and not written by Castle Mock.
                    """, StandardCharsets.UTF_8);
        }
        objects = tree.size();
        commit(SYSTEM_NAME, SYSTEM_EMAIL, message);
    }

    private boolean commit(final String name, final String email, final String message) throws GitAPIException, IOException {
        objects = tree.size();
        git.add().addFilepattern(".").call();
        git.add().addFilepattern(".").setUpdate(true).call();
        if (git.status().call().isClean()) {
            return false;
        }
        final RevCommit commit = git.commit()
                .setAuthor(new PersonIdent(name, email))
                .setCommitter(new PersonIdent(SYSTEM_NAME, SYSTEM_EMAIL))
                .setMessage(message)
                .setSign(Boolean.FALSE)
                .call();
        remember(commit);
        unpushed = ahead();
        return true;
    }

    private void remember(final RevCommit commit) {
        lastCommit = commit.getName().substring(0, 10);
        lastCommitMessage = commit.getShortMessage();
        lastCommitAt = commit.getCommitTime() * 1000L;
    }

    // ------------------------------------------------------------------ the projects managed in git

    /** Every stored object of every type, and the project of each, by the parents they name */
    private record Stored(Map<String, Map<String, String>> contents, Map<String, String> parents) {

        String projectOf(final String key) {
            String current = key;
            for (int depth = 0; current != null && depth < 8; depth++) {
                final String parent = parents.get(current);
                if (parent == null) {
                    return parents.containsKey(current) ? current : null;
                }
                current = parent;
            }
            return null;
        }
    }

    private Stored stored() {
        final Map<String, Map<String, String>> all = new LinkedHashMap<>();
        final Map<String, String> parents = new java.util.HashMap<>();
        for (final String type : GitTree.TYPES.keySet()) {
            final Map<String, String> ofType = contents.apply(type);
            all.put(type, ofType);
            for (final Map.Entry<String, String> one : ofType.entrySet()) {
                String parent;
                try {
                    parent = GitTree.parentKey(type, one.getValue());
                } catch (IllegalArgumentException exception) {
                    parent = null;
                }
                parents.put(GitTree.key(type, one.getKey()), parent);
            }
        }
        return new Stored(all, parents);
    }

    /** Loads every project that is managed in git from the folder, where it differs from what Castle Mock has */
    private void load() {
        if (managed.isEmpty()) {
            return;
        }
        reload.set(false);
        final Stored all = stored();
        for (final String project : List.copyOf(managed)) {
            try {
                load(project, all);
            } catch (RuntimeException exception) {
                refuse(project, reason(exception));
            }
        }
    }

    private void load(final String project, final Stored all) {
        final Map<String, GitTree.Found> found;
        try {
            found = tree.read(project);
        } catch (IllegalArgumentException exception) {
            refuse(project, exception.getMessage());
            return;
        }
        final Map<String, State> current = new LinkedHashMap<>();
        all.contents().forEach((type, ofType) -> ofType.forEach((id, content) -> {
            final String key = GitTree.key(type, id);
            if (project.equals(all.projectOf(key))) {
                current.put(key, new State(content, ATTACHED.contains(type) ? attachments.apply(type, id) : null));
            }
        }));
        final Map<String, State> wanted = new LinkedHashMap<>();
        for (final Map.Entry<String, GitTree.Found> one : found.entrySet()) {
            final GitTree.Found object = one.getValue();
            if (!current.containsKey(one.getKey()) && all.parents().containsKey(one.getKey())) {
                refuse(project, object.path() + ": the id " + object.id() + " is an object of another project. Every object has an id of its own");
                return;
            }
            final Restorer restorer = restorers.get(object.type());
            if (restorer == null) {
                refuse(project, object.path() + ": Castle Mock cannot load this object now");
                return;
            }
            final State state;
            try {
                final State loaded = GitTree.stored(object, current.get(one.getKey()));
                state = new State(restorer.check(loaded), loaded.attachment());
            } catch (RuntimeException exception) {
                final String text = exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage();
                refuse(project, text.startsWith(object.path()) ? text : object.path() + ": " + text);
                return;
            }
            final State before = current.get(one.getKey());
            if (before == null || !GitTree.comparable(object.type(), state).equals(GitTree.comparable(object.type(), before))) {
                wanted.put(one.getKey(), state);
            }
        }
        final List<String> removed = current.keySet().stream().filter(key -> !found.containsKey(key)).toList();
        final String[] commit = lastCommitOf(project);
        if (wanted.isEmpty() && removed.isEmpty()) {
            loaded(project, commit, false);
            return;
        }
        final Comparator<String> byDepth = Comparator.comparingInt(key -> GitTree.TYPES.get(typeOf(key)).depth());
        final List<String> written = wanted.keySet().stream().sorted(byDepth).toList();
        final List<String> deleted = removed.stream().sorted(byDepth.reversed()).toList();
        final org.springframework.security.core.context.SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                "git: " + (commit[1] == null ? SYSTEM_NAME : commit[1]), null, List.of()));
        SecurityContextHolder.setContext(context);
        final boolean started = ChangeContext.begin("LoadFromGit", false);
        try {
            for (final String key : written) {
                restorers.get(typeOf(key)).restore(wanted.get(key));
            }
            for (final String key : deleted) {
                restorers.get(typeOf(key)).delete(idOf(key));
            }
        } catch (RuntimeException exception) {
            // Back to what it was: the project stays as it was
            for (final String key : written.reversed()) {
                try {
                    if (current.containsKey(key)) {
                        restorers.get(typeOf(key)).restore(current.get(key));
                    } else {
                        restorers.get(typeOf(key)).delete(idOf(key));
                    }
                } catch (RuntimeException again) {
                    LOGGER.warn("The object {} could not be brought back after a load from git that did not succeed: {}", key, reason(again));
                }
            }
            for (final String key : deleted.reversed()) {
                try {
                    restorers.get(typeOf(key)).restore(current.get(key));
                } catch (RuntimeException again) {
                    LOGGER.warn("The object {} could not be brought back after a load from git that did not succeed: {}", key, reason(again));
                }
            }
            refuse(project, "The change could not be loaded: " + reason(exception));
            return;
        } finally {
            if (started) {
                ChangeContext.end();
            }
            SecurityContextHolder.clearContext();
        }
        final long added = written.stream().filter(key -> !current.containsKey(key)).count();
        LOGGER.info("The {} project {} was loaded from the git commit {} by {}: {} objects changed, {} added, {} deleted",
                kindOf(project).toUpperCase(java.util.Locale.ROOT), tree.path(project), commit[0], commit[1],
                written.size() - added, added, deleted.size());
        loaded(project, commit, true);
    }

    private void loaded(final String project, final String[] commit, final boolean changed) {
        final Managed before = loads.get(project);
        final boolean same = before != null && before.refused() == null;
        loads.put(project, new Managed(kindOf(project), idOf(project), name(project), tree.folder(project),
                changed || !same ? commit[0] : before.loadedCommit(),
                changed || !same ? Long.valueOf(System.currentTimeMillis()) : before.loadedAt(), null, null, null));
    }

    private void refuse(final String project, final String reason) {
        final String[] commit = lastCommitOf(project);
        final Managed before = loads.get(project);
        final boolean again = before != null && reason.equals(before.refused()) && java.util.Objects.equals(commit[0], before.refusedCommit());
        if (!again) {
            LOGGER.warn("The change of the git repository for the {} project {} (commit {}) is not loaded, the project stays as it was: {}",
                    kindOf(project).toUpperCase(java.util.Locale.ROOT), name(project), commit[0], reason);
        }
        loads.put(project, new Managed(kindOf(project), idOf(project), name(project), tree == null ? null : tree.folder(project),
                before == null ? null : before.loadedCommit(), before == null ? null : before.loadedAt(), reason, commit[0],
                again ? before.refusedAt() : Long.valueOf(System.currentTimeMillis())));
    }

    private String name(final String project) {
        final String path = tree == null ? null : tree.path(project);
        if (path != null) {
            return path;
        }
        final Managed before = loads.get(project);
        return before == null ? null : before.name();
    }

    /** The last commit that changed the folder of the project: its short id and its author */
    private String[] lastCommitOf(final String project) {
        final String folder = tree == null ? null : tree.folder(project);
        if (git == null || folder == null) {
            return new String[]{null, null};
        }
        try {
            for (final RevCommit commit : git.log().addPath(folder).setMaxCount(1).call()) {
                return new String[]{commit.getName().substring(0, 10), commit.getAuthorIdent().getName()};
            }
        } catch (GitAPIException | RuntimeException exception) {
            // Without the commit
        }
        return new String[]{null, null};
    }

    private static String typeOf(final String key) {
        return key.substring(0, key.indexOf(':'));
    }

    private static String idOf(final String key) {
        return key.substring(key.indexOf(':') + 1);
    }

    private static String kindOf(final String key) {
        return GitTree.TYPES.get(typeOf(key)).kind();
    }

    private void readManaged() {
        final Path file = folder.resolveSibling(MANAGED_FILE);
        if (!Files.isRegularFile(file)) {
            return;
        }
        try {
            for (final String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                final String[] parts = line.trim().split("/", 2);
                if (parts.length == 2 && PROJECT_TYPES.containsKey(parts[0]) && !parts[1].isBlank()) {
                    managed.add(GitTree.key(PROJECT_TYPES.get(parts[0]), parts[1].trim()));
                }
            }
        } catch (IOException exception) {
            LOGGER.warn("The projects that are managed in git could not be read from {}: {}", file, exception.toString());
        }
        if (!managed.isEmpty()) {
            LOGGER.info("{} projects are managed in git", managed.size());
        }
    }

    private void writeManaged() throws IOException {
        final Path file = folder.resolveSibling(MANAGED_FILE);
        final Path temporary = folder.resolveSibling(MANAGED_FILE + ".tmp");
        final StringBuilder text = new StringBuilder("# The projects that are managed in git: kind/id. Changed on the page Projects in git\n");
        managed.stream().sorted().forEach(key -> text.append(kindOf(key)).append('/').append(idOf(key)).append('\n'));
        Files.writeString(temporary, text, StandardCharsets.UTF_8);
        Files.move(temporary, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
    }

    // ------------------------------------------------------------------ git

    private void open() throws GitAPIException, IOException {
        if (git != null) {
            return;
        }
        Files.createDirectories(folder);
        if (Files.isDirectory(folder.resolve(".git"))) {
            Git existing = null;
            try {
                existing = Git.open(folder.toFile());
                final StoredConfig config = existing.getRepository().getConfig();
                if (!url.equals(config.getString("remote", "origin", "url")) || !branch.equals(config.getString("castlemock", null, "branch"))) {
                    LOGGER.info("The git repository or the branch of the settings changed: the folder {} is made again", folder);
                    existing.close();
                    existing = null;
                    clear();
                }
            } catch (IOException exception) {
                LOGGER.warn("The folder {} is not a usable git folder and is made again: {}", folder, exception.toString());
                existing = null;
                clear();
            }
            git = existing;
        }
        if (git == null) {
            clear();
            git = Git.init().setDirectory(folder.toFile()).setInitialBranch(branch).call();
            final StoredConfig config = git.getRepository().getConfig();
            config.setString("remote", "origin", "url", url);
            config.setString("remote", "origin", "fetch", "+refs/heads/" + branch + ":refs/remotes/origin/" + branch);
            config.setString("castlemock", null, "branch", branch);
            config.setBoolean("commit", null, "gpgsign", false);
            config.setBoolean("core", null, "autocrlf", false);
            config.save();
        }
        tree = new GitTree(folder);
        tree.scan();
        final ObjectId head = git.getRepository().resolve(Constants.HEAD);
        if (head != null) {
            try (RevWalk walk = new RevWalk(git.getRepository())) {
                remember(walk.parseCommit(head));
            }
        }
        unpushed = ahead();
    }

    // Everything in the folder, also the folder .git
    private void clear() throws IOException {
        if (!Files.isDirectory(folder)) {
            return;
        }
        final List<Path> all;
        try (Stream<Path> walk = Files.walk(folder)) {
            all = walk.sorted(Comparator.reverseOrder()).filter(path -> !path.equals(folder)).toList();
        }
        for (final Path path : all) {
            path.toFile().setWritable(true);
            Files.deleteIfExists(path);
        }
    }

    /**
     * Takes what the branch of the repository has. The commits made here and not pushed yet are
     * put on top of it; when that is not possible they are left out, and the full write that
     * follows brings the files to what Castle Mock has.
     */
    private boolean integrate() throws GitAPIException, IOException {
        final Repository repository = git.getRepository();
        final Collection<Ref> heads = Git.lsRemoteRepository().setRemote(url).setHeads(true).setCredentialsProvider(credentials).call();
        if (heads.stream().noneMatch(ref -> ref.getName().equals("refs/heads/" + branch))) {
            return false;
        }
        git.fetch().setRemote("origin").setCredentialsProvider(credentials).call();
        final ObjectId remote = repository.resolve("refs/remotes/origin/" + branch);
        final ObjectId local = repository.resolve("refs/heads/" + branch);
        if (remote == null || remote.equals(local)) {
            return false;
        }
        if (local == null) {
            final RefUpdate update = repository.updateRef("refs/heads/" + branch);
            update.setNewObjectId(remote);
            update.forceUpdate();
            git.reset().setMode(ResetCommand.ResetType.HARD).call();
        } else {
            try (RevWalk walk = new RevWalk(repository)) {
                if (walk.isMergedInto(walk.parseCommit(remote), walk.parseCommit(local))) {
                    return false;
                }
            }
            // The folder has to be as the last commit for a rebase
            git.reset().setMode(ResetCommand.ResetType.HARD).call();
            git.clean().setCleanDirectories(true).setForce(true).call();
            boolean rebased = false;
            try {
                final RebaseResult result = git.rebase().setUpstream("refs/remotes/origin/" + branch).call();
                rebased = result.getStatus().isSuccessful();
            } catch (GitAPIException | RuntimeException exception) {
                LOGGER.warn("The commits that were not pushed could not be put on the branch of the repository: {}", reason(exception));
            }
            if (!rebased) {
                try {
                    git.rebase().setOperation(RebaseCommand.Operation.ABORT).call();
                } catch (GitAPIException | RuntimeException exception) {
                    // There was no rebase to stop
                }
                git.reset().setMode(ResetCommand.ResetType.HARD).setRef("refs/remotes/origin/" + branch).call();
                LOGGER.warn("The branch {} of the git repository was changed by somebody else: the commits that were not pushed are left out and every project is written again", branch);
            }
        }
        tree.scan();
        unpushed = ahead();
        return true;
    }

    private void push(final boolean first) throws GitAPIException, IOException {
        final Repository repository = git.getRepository();
        if (repository.resolve("refs/heads/" + branch) == null) {
            return;
        }
        final Iterable<PushResult> results = git.push().setRemote("origin")
                .setRefSpecs(new RefSpec("refs/heads/" + branch + ":refs/heads/" + branch))
                .setCredentialsProvider(credentials).call();
        String refused = null;
        boolean behind = false;
        for (final PushResult result : results) {
            for (final RemoteRefUpdate update : result.getRemoteUpdates()) {
                switch (update.getStatus()) {
                    case OK, UP_TO_DATE -> { }
                    case REJECTED_NONFASTFORWARD, REJECTED_REMOTE_CHANGED -> behind = true;
                    default -> refused = update.getStatus() + (update.getMessage() == null ? "" : " " + update.getMessage());
                }
            }
        }
        if (behind && first) {
            integrate();
            full("Castle Mock wrote every project after the branch was changed in the repository");
            load();
            push(false);
            return;
        }
        if (behind || refused != null) {
            throw new IOException("The repository refused the push: " + (refused == null ? "the branch was changed by somebody else" : refused));
        }
        lastPushAt = System.currentTimeMillis();
        lastError = null;
        unpushed = ahead();
    }

    /** The commits here that the repository does not have yet */
    private int ahead() {
        try {
            final Repository repository = git.getRepository();
            final ObjectId local = repository.resolve("refs/heads/" + branch);
            if (local == null) {
                return 0;
            }
            final ObjectId remote = repository.resolve("refs/remotes/origin/" + branch);
            try (RevWalk walk = new RevWalk(repository)) {
                walk.markStart(walk.parseCommit(local));
                if (remote != null) {
                    walk.markUninteresting(walk.parseCommit(remote));
                }
                int count = 0;
                for (final RevCommit ignored : walk) {
                    if (++count >= 10_000) {
                        break;
                    }
                }
                return count;
            }
        } catch (IOException | RuntimeException exception) {
            return unpushed;
        }
    }

    /** The address without a user and a password, for the log and the page */
    static String shown(final String address) {
        return GitTree.withoutUser(address).replace("***@", "");
    }

    private String reason(final Throwable exception) {
        Throwable cause = exception;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        final String own = exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage();
        final String deepest = cause == exception || cause.getMessage() == null ? "" : " (" + cause.getMessage() + ")";
        final String text = shown(own + deepest).replace(url, shown(url));
        return text.length() > 400 ? text.substring(0, 400) : text;
    }
}
