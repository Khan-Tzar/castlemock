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
import com.castlemock.model.core.service.project.ProjectServiceFacade;
import com.castlemock.model.core.user.Role;
import com.castlemock.model.core.user.User;
import com.castlemock.model.core.user.UserTestBuilder;
import com.castlemock.service.core.user.input.ReadAllUsersInput;
import com.castlemock.service.core.user.input.ReadUserByUsernameInput;
import com.castlemock.service.core.user.output.ReadAllUsersOutput;
import com.castlemock.service.core.user.output.ReadUserByUsernameOutput;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ProjectAccessTest {

    private ServiceProcessor serviceProcessor;
    private ProjectServiceFacade projectServiceFacade;
    private ProjectAccess projectAccess;

    @BeforeEach
    void setup() {
        serviceProcessor = mock(ServiceProcessor.class);
        projectServiceFacade = mock(ProjectServiceFacade.class);
        projectAccess = new ProjectAccess(serviceProcessor, projectServiceFacade);
        final List<User> users = List.of(user("pia", "Payments", Role.MODIFIER), user("lena", "Loans", Role.MODIFIER));
        when(serviceProcessor.process(any(ReadAllUsersInput.class)))
                .thenReturn(ReadAllUsersOutput.builder().users(users).build());
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("A project without an owner is changed by every modifier, and its owner is set by an administrator")
    void testNoOwner() {
        projects(project("p1", null, false));
        login("lena", "Loans", Role.MODIFIER);

        assertDoesNotThrow(() -> projectAccess.requireChange("rest", "p1"));
        final ProjectAccess.Access access = projectAccess.access("rest", "p1").orElseThrow();
        assertTrue(access.canChange());
        assertFalse(access.canSetOwner());
        assertNull(access.message());
        assertThrows(ProjectAccess.Refused.class, () -> projectAccess.requireOwnerChange("rest", "p1", "Loans", null));
        // The fields were not given, or say what is there already: not a change of the owner
        assertDoesNotThrow(() -> projectAccess.requireOwnerChange("rest", "p1", null, null));
        assertDoesNotThrow(() -> projectAccess.requireOwnerChange("rest", "p1", "", false));

        login("admin", null, Role.ADMIN);
        assertDoesNotThrow(() -> projectAccess.requireOwnerChange("rest", "p1", "Loans", true));
    }

    @Test
    @DisplayName("An owner without the edit setting takes no right away")
    void testOwnerWithoutEditSetting() {
        projects(project("p1", "Payments", false));
        login("lena", "Loans", Role.MODIFIER);

        assertDoesNotThrow(() -> projectAccess.requireChange("rest", "p1"));
        assertTrue(projectAccess.access("rest", "p1").orElseThrow().canChange());
        assertThrows(ProjectAccess.Refused.class, () -> projectAccess.requireOwnerChange("rest", "p1", null, true));
        assertThrows(ProjectAccess.Refused.class, () -> projectAccess.requireOwnerChange("rest", "p1", "Loans", null));
    }

    @Test
    @DisplayName("With the edit setting on only the owner team and the administrators change the project")
    void testOwnerOnly() {
        projects(project("p1", "Payments", true));

        login("lena", "Loans", Role.MODIFIER);
        final ProjectAccess.Refused refused = assertThrows(ProjectAccess.Refused.class,
                () -> projectAccess.requireChange("rest", "p1"));
        assertEquals("Payments", refused.getOwnerTeam());
        assertTrue(refused.getMessage().contains("\"Payments\""));
        assertTrue(refused.getMessage().contains("pia"));
        assertFalse(projectAccess.access("rest", "p1").orElseThrow().canChange());

        login("nora", null, Role.MODIFIER);
        assertThrows(ProjectAccess.Refused.class, () -> projectAccess.requireChange("rest", "p1"));

        // The team is compared without regard to upper and lower case
        login("pia", "payments ", Role.MODIFIER);
        assertDoesNotThrow(() -> projectAccess.requireChange("rest", "p1"));
        assertTrue(projectAccess.access("rest", "p1").orElseThrow().canSetOwner());

        login("admin", null, Role.ADMIN);
        assertDoesNotThrow(() -> projectAccess.requireChange("rest", "p1"));

        // Another kind of project with the same id, and a project that is not there, are not this project
        login("lena", "Loans", Role.MODIFIER);
        assertDoesNotThrow(() -> projectAccess.requireChange("soap", "p1"));
        assertDoesNotThrow(() -> projectAccess.requireChange("rest", "p2"));
    }

    @Test
    @DisplayName("The owner team gives the project away only with the edit setting off")
    void testGiveAway() {
        projects(project("p1", "Payments", true));
        login("pia", "Payments", Role.MODIFIER);

        assertThrows(ProjectAccess.Refused.class, () -> projectAccess.requireOwnerChange("rest", "p1", "Loans", null));
        assertThrows(ProjectAccess.Refused.class, () -> projectAccess.requireOwnerChange("rest", "p1", "Loans", true));
        assertDoesNotThrow(() -> projectAccess.requireOwnerChange("rest", "p1", "Loans", false));
        assertDoesNotThrow(() -> projectAccess.requireOwnerChange("rest", "p1", "", null));
        assertDoesNotThrow(() -> projectAccess.requireOwnerChange("rest", "p1", null, false));
    }

    @Test
    @DisplayName("A new project gets the team of the user, the given team, or none for an empty text")
    void testOwnerOfNew() {
        login("pia", "Payments", Role.MODIFIER);
        assertEquals("Payments", projectAccess.ownerOfNew(null));
        assertEquals("Loans", projectAccess.ownerOfNew(" Loans "));
        assertNull(projectAccess.ownerOfNew(""));

        login("nora", null, Role.MODIFIER);
        assertNull(projectAccess.ownerOfNew(null));
    }

    @Test
    @DisplayName("The teams are those of the users and of the projects")
    void testTeams() {
        projects(project("p1", "Cards", false), project("p2", "payments", false));
        login("lena", "Loans", Role.MODIFIER);

        final ProjectAccess.Teams teams = projectAccess.teams();
        assertEquals(List.of("Cards", "Loans", "Payments"), teams.teams());
        assertEquals("Loans", teams.myTeam());
    }

    @Test
    @DisplayName("A project managed in git is not changed on its pages, also not by an administrator; the others stay as they are")
    void testManagedInGit() {
        projects(project("p1", "Payments", true), project("p2", null, false));
        final com.castlemock.web.core.git.MockGit mockGit = mock(com.castlemock.web.core.git.MockGit.class);
        when(mockGit.managed("rest", "p1")).thenReturn(true);
        when(mockGit.folder("rest", "p1")).thenReturn("rest/Project p1");
        when(mockGit.status()).thenReturn(new com.castlemock.web.core.git.MockGit.Status(true, "https://git.example.com/mocks.git",
                "main", 0, 0, 0, null, null, null, null, null, 60, List.of()));
        projectAccess.setMockGit(mockGit);

        login("admin", null, Role.ADMIN);
        final ProjectAccess.Refused refused = assertThrows(ProjectAccess.Refused.class,
                () -> projectAccess.requireNotManaged("rest", "p1"));
        assertEquals("PROJECT_IN_GIT", refused.getCode());
        assertEquals("The project \"Project p1\" is managed in git: it is changed in the repository https://git.example.com/mocks.git, "
                + "branch main, folder rest/Project p1, and loaded from there. It is not changed on this page.", refused.getMessage());
        final ProjectAccess.Access access = projectAccess.access("rest", "p1").orElseThrow();
        assertTrue(access.managedInGit());
        assertFalse(access.canChange());
        assertFalse(access.canSetOwner());
        assertEquals("rest/Project p1", access.gitFolder());
        assertEquals(refused.getMessage(), access.message());
        assertDoesNotThrow(() -> projectAccess.requireNotManaged("rest", "p2"));
        assertTrue(projectAccess.access("rest", "p2").orElseThrow().canChange());
        assertFalse(projectAccess.access("rest", "p2").orElseThrow().managedInGit());

        // The owner rule is asked on its own, as before: a fault is set by the owner team only
        login("lena", "Loans", Role.MODIFIER);
        assertThrows(ProjectAccess.Refused.class, () -> projectAccess.requireChange("rest", "p1"));
        login("pia", "Payments", Role.MODIFIER);
        assertDoesNotThrow(() -> projectAccess.requireChange("rest", "p1"));
    }

    private void login(final String username, final String team, final Role role) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(username, "x",
                List.of(new SimpleGrantedAuthority(role.name()))));
        when(serviceProcessor.process(any(ReadUserByUsernameInput.class)))
                .thenReturn(ReadUserByUsernameOutput.builder().user(user(username, team, role)).build());
    }

    private void projects(final OverviewProject... projects) {
        when(projectServiceFacade.findAll()).thenReturn(List.of(projects));
    }

    private static User user(final String username, final String team, final Role role) {
        return UserTestBuilder.builder()
                .username(username)
                .fullName(null)
                .team(team)
                .role(role)
                .build();
    }

    private static OverviewProject project(final String id, final String ownerTeam, final boolean ownerOnly) {
        return OverviewProject.builder()
                .id(id)
                .name("Project " + id)
                .type("rest")
                .created(new Date())
                .updated(new Date())
                .ownerTeam(ownerTeam)
                .ownerOnly(ownerOnly)
                .build();
    }

}
