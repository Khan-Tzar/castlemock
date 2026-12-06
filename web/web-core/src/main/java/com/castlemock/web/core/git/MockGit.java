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
public final class MockGit implements RepositoryChangeListener {

    public record Status(boolean enabled, String url, String branch, int objects, int pending, int unpushed,
                         String lastCommit, String lastCommitMessage, Long lastCommitAt, Long lastPushAt, String lastError) {
    }

    private record Pending(Change change, String user, String email, String batch, String operation, boolean restore) {
    }

    private static final Logger LOGGER = LoggerFactory.getLogger(MockGit.class);
    private static final String SYSTEM_NAME = "Castle Mock";
    private static final String SYSTEM_EMAIL = "castlemock@localhost";
    private static final String README = "README.md";
    private static final int MAX_LINES = 30;
    private static final int RETRY_MINUTES = 5;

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
                   final ObjectProvider<MockBackup> mockBackup,
                   final ObjectProvider<ServiceProcessor> serviceProcessor) {
        this(Path.of(baseFileDirectory, "git"), url, branch, username, token, delay,
                type -> mockBackup.getObject().contents(type),
                (type, id) -> mockBackup.getObject().attachment(type, id),
                user -> {
                    final ReadUserByUsernameOutput output = serviceProcessor.getObject()
                            .process(ReadUserByUsernameInput.builder().username(user).build());
                    return output.getUser().flatMap(found -> found.getEmail()).orElse(null);
                });
    }

    MockGit(final Path folder, final String url, final String branch, final String username, final String token,
            final int delay, final Function<String, Map<String, String>> contents,
            final java.util.function.BiFunction<String, String, String> attachments,
            final Function<String, String> emails) {
        this.folder = folder;
        this.url = url == null ? "" : url.trim();
        this.enabled = !this.url.isEmpty();
        this.branch = branch == null || branch.isBlank() ? "main" : branch.trim();
        this.credentials = token == null || token.isBlank() ? null
                : new UsernamePasswordCredentialsProvider(username == null || username.isBlank() ? "castlemock" : username.trim(), token.trim());
        this.delay = Math.max(0, delay);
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
    }

    /** The repositories have read their files: the first full write, and the retries from now on */
    @EventListener(ApplicationReadyEvent.class)
    public void started() {
        if (enabled) {
            executor.execute(() -> guarded("The first write to the git repository", this::everything));
            executor.scheduleWithFixedDelay(() -> guarded("The retry of the write to the git repository", this::retry),
                    RETRY_MINUTES, RETRY_MINUTES, TimeUnit.MINUTES);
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
        return new Status(enabled, enabled ? shown(url) : null, enabled ? branch : null,
                objects, queue.size(), unpushed, lastCommit, lastCommitMessage, lastCommitAt, lastPushAt, lastError);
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
        // Nothing is read from git into Castle Mock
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
    private boolean commit(final List<Pending> group) throws GitAPIException, IOException {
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
        for (final String type : GitTree.TYPES.keySet()) {
            for (final Map.Entry<String, String> stored : contents.apply(type).entrySet()) {
                final String attachment = "SoapResourceFile".equals(type) ? attachments.apply(type, stored.getKey()) : null;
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
        tree.prune();
        final Path readme = folder.resolve(README);
        if (!Files.exists(readme)) {
            Files.writeString(readme, """
                    # Castle Mock projects

                    This branch is written by Castle Mock: every project is a folder under `rest/` or `soap/`, \
                    and every change of a project in Castle Mock is a commit here, with the user who made it as the author.

                    The files are a copy. A change made here is not loaded into Castle Mock, and the files of the \
                    projects are written again as Castle Mock has them.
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
    private void integrate() throws GitAPIException, IOException {
        final Repository repository = git.getRepository();
        final Collection<Ref> heads = Git.lsRemoteRepository().setRemote(url).setHeads(true).setCredentialsProvider(credentials).call();
        if (heads.stream().noneMatch(ref -> ref.getName().equals("refs/heads/" + branch))) {
            return;
        }
        git.fetch().setRemote("origin").setCredentialsProvider(credentials).call();
        final ObjectId remote = repository.resolve("refs/remotes/origin/" + branch);
        final ObjectId local = repository.resolve("refs/heads/" + branch);
        if (remote == null || remote.equals(local)) {
            return;
        }
        if (local == null) {
            final RefUpdate update = repository.updateRef("refs/heads/" + branch);
            update.setNewObjectId(remote);
            update.forceUpdate();
            git.reset().setMode(ResetCommand.ResetType.HARD).call();
        } else {
            try (RevWalk walk = new RevWalk(repository)) {
                if (walk.isMergedInto(walk.parseCommit(remote), walk.parseCommit(local))) {
                    return;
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
