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



package com.castlemock.web.core.access;

import com.castlemock.model.core.ServiceProcessor;
import com.castlemock.model.core.project.OverviewProject;
import com.castlemock.model.core.project.Project;
import com.castlemock.model.core.service.project.ProjectServiceFacade;
import com.castlemock.model.core.user.Role;
import com.castlemock.model.core.user.Status;
import com.castlemock.model.core.user.User;
import com.castlemock.service.core.user.input.ReadAllUsersInput;
import com.castlemock.service.core.user.input.ReadUserByUsernameInput;
import com.castlemock.service.core.user.output.ReadAllUsersOutput;
import com.castlemock.service.core.user.output.ReadUserByUsernameOutput;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Who changes a project. A project has an optional owner team, and the owner team can decide
 * that only it changes the project. A project without an owner, and a project whose owner did
 * not decide so, is changed by every user with the role MODIFIER or ADMIN, as it always was.
 * An administrator changes every project.
 */
@Component
public final class ProjectAccess {

    /** At most this many names of the owner team are given to a user who has to ask it. */
    private static final int MEMBERS = 8;

    private final ServiceProcessor serviceProcessor;
    private final ProjectServiceFacade projectServiceFacade;

    /**
     * The current user as far as the projects care.
     */
    public record Me(String username, String team, boolean admin, boolean modifier) {
    }

    /**
     * What the current user may do with one project, and whom to ask when it is not enough.
     */
    public record Access(String kind, String projectId, String projectName, String ownerTeam, boolean ownerOnly,
                         boolean canChange, boolean canSetOwner, String myTeam, List<String> members, String message) {
    }

    /**
     * The teams that an owner is chosen from.
     */
    public record Teams(List<String> teams, String myTeam) {
    }

    /**
     * The user may not do this with the project. Answered 403 with the message and the owner team.
     */
    public static final class Refused extends RuntimeException {

        private static final long serialVersionUID = 1L;

        private final String ownerTeam;

        public Refused(final String message, final String ownerTeam) {
            super(message);
            this.ownerTeam = ownerTeam;
        }

        public String getOwnerTeam() {
            return ownerTeam;
        }
    }

    public ProjectAccess(final ServiceProcessor serviceProcessor, final ProjectServiceFacade projectServiceFacade) {
        this.serviceProcessor = Objects.requireNonNull(serviceProcessor, "serviceProcessor");
        this.projectServiceFacade = Objects.requireNonNull(projectServiceFacade, "projectServiceFacade");
    }

    public static boolean sameTeam(final String first, final String second) {
        final String one = Project.cleanTeam(first);
        final String other = Project.cleanTeam(second);
        return one != null && other != null
                && one.toLowerCase(Locale.ROOT).equals(other.toLowerCase(Locale.ROOT));
    }

    /**
     * The current user, or empty when nobody is logged in.
     */
    public Optional<Me> me() {
        final Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return Optional.empty();
        }
        final Set<String> authorities = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());
        final ReadUserByUsernameOutput output = serviceProcessor.process(ReadUserByUsernameInput.builder()
                .username(authentication.getName())
                .build());
        final String team = output == null ? null : output.getUser()
                .flatMap(User::getTeam)
                .map(Project::cleanTeam)
                .orElse(null);
        final boolean admin = authorities.contains(Role.ADMIN.name());
        return Optional.of(new Me(authentication.getName(), team, admin,
                admin || authorities.contains(Role.MODIFIER.name())));
    }

    public Optional<OverviewProject> project(final String kind, final String projectId) {
        if (kind == null || projectId == null) {
            return Optional.empty();
        }
        return projectServiceFacade.findAll().stream()
                .filter(project -> kind.equalsIgnoreCase(project.getType()) && projectId.equals(project.getId()))
                .findFirst();
    }

    /**
     * What the current user may do with the project. Empty when the project is not there.
     */
    public Optional<Access> access(final String kind, final String projectId) {
        final Me me = me().orElse(new Me("", null, false, false));
        return project(kind, projectId).map(project -> access(project, me));
    }

    private Access access(final OverviewProject project, final Me me) {
        final String owner = project.getOwnerTeam().orElse(null);
        final boolean mine = sameTeam(owner, me.team());
        final boolean canChange = me.admin() || (me.modifier() && (!project.isOwnerOnly() || mine));
        final boolean canSetOwner = me.admin() || (me.modifier() && mine);
        final List<String> members = owner == null ? List.of() : members(owner);
        String message = null;
        if (!canChange && me.modifier()) {
            message = "The project \"" + project.getName() + "\" is changed only by its owner team \"" + owner
                    + "\". Ask the team to make the change, or to switch \"Only the owner team changes this project\" off"
                    + (members.isEmpty() ? "." : ": " + String.join(", ", members) + ".");
        }
        return new Access(project.getType(), project.getId(), project.getName(), owner, project.isOwnerOnly(),
                canChange, canSetOwner, me.team(), members, message);
    }

    /**
     * Refuses when the owner team decided that only it changes the project and the current user
     * is not in it. Nothing is refused for a project that is not there, or when nobody is logged in:
     * the usual answers say that.
     */
    public void requireChange(final String kind, final String projectId) {
        final Optional<Me> me = me();
        if (me.isEmpty() || me.get().admin() || !me.get().modifier()) {
            return;
        }
        project(kind, projectId)
                .filter(Project::isOwnerOnly)
                .map(project -> access(project, me.get()))
                .filter(access -> !access.canChange())
                .ifPresent(access -> {
                    throw new Refused(access.message(), access.ownerTeam());
                });
    }

    /**
     * The owner of a project that the current user creates: the given team, and the team of the
     * user when none was given. An empty text creates the project without an owner.
     */
    public String ownerOfNew(final String requested) {
        if (requested != null) {
            return Project.cleanTeam(requested);
        }
        return me().map(Me::team).orElse(null);
    }

    /**
     * Refuses a change of the owner or of the edit setting that the current user may not make.
     * A value that was not given, or that is the same as now, is not a change.
     */
    public void requireOwnerChange(final String kind, final String projectId, final String ownerTeam, final Boolean ownerOnly) {
        final Optional<Me> me = me();
        final Optional<OverviewProject> found = project(kind, projectId);
        if (me.isEmpty() || found.isEmpty()) {
            return;
        }
        final OverviewProject project = found.get();
        final String current = project.getOwnerTeam().orElse(null);
        final String wanted = ownerTeam == null ? current : Project.cleanTeam(ownerTeam);
        final boolean wantedOnly = wanted != null && (ownerOnly == null ? project.isOwnerOnly() : ownerOnly);
        final boolean ownerChanges = !Objects.equals(current, wanted);
        final boolean onlyChanges = wantedOnly != project.isOwnerOnly();
        if ((!ownerChanges && !onlyChanges) || me.get().admin()) {
            return;
        }
        if (!sameTeam(current, me.get().team())) {
            throw new Refused(current == null
                    ? "The project \"" + project.getName() + "\" has no owner team. An administrator sets the owner of a project that has none."
                    : "The owner and the edit setting of the project \"" + project.getName()
                    + "\" are changed by its owner team \"" + current + "\" or by an administrator.", current);
        }
        if (wantedOnly && !sameTeam(wanted, me.get().team())) {
            throw new Refused("\"Only the owner team changes this project\" is switched on by the owner team itself. "
                    + "Give the project to the team \"" + wanted + "\" with it switched off.", current);
        }
    }

    /**
     * The teams of the users, sorted, and the team of the current user.
     */
    public Teams teams() {
        final Set<String> teams = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        users().stream()
                .map(user -> user.getTeam().map(Project::cleanTeam).orElse(null))
                .filter(Objects::nonNull)
                .forEach(teams::add);
        projectServiceFacade.findAll().stream()
                .map(project -> project.getOwnerTeam().orElse(null))
                .filter(Objects::nonNull)
                .forEach(teams::add);
        return new Teams(List.copyOf(teams), me().map(Me::team).orElse(null));
    }

    private List<String> members(final String team) {
        return users().stream()
                .filter(user -> user.getStatus() == Status.ACTIVE)
                .filter(user -> user.getRole() == Role.MODIFIER || user.getRole() == Role.ADMIN)
                .filter(user -> sameTeam(team, user.getTeam().orElse(null)))
                .map(user -> user.getFullName().filter(name -> !name.isBlank()).orElse(user.getUsername()))
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .limit(MEMBERS)
                .collect(Collectors.toList());
    }

    private List<User> users() {
        final ReadAllUsersOutput output = serviceProcessor.process(new ReadAllUsersInput());
        return output == null || output.getUsers() == null ? List.of() : output.getUsers();
    }

}
