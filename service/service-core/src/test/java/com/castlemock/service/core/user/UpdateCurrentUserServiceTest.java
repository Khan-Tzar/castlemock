/*
 * Copyright 2015 Karl Dahlgren
 *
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

package com.castlemock.service.core.user;

import com.castlemock.model.core.ServiceResult;
import com.castlemock.model.core.ServiceTask;
import com.castlemock.model.core.user.Role;
import com.castlemock.model.core.user.Status;
import com.castlemock.model.core.user.User;
import com.castlemock.model.core.user.UserTestBuilder;
import com.castlemock.repository.token.SessionTokenRepository;
import com.castlemock.repository.user.UserRepository;
import com.castlemock.service.core.user.input.UpdateCurrentUserInput;
import com.castlemock.service.core.user.output.UpdateCurrentUserOutput;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * @author Karl Dahlgren
 * @since 1.0
 */
public class UpdateCurrentUserServiceTest {

    @Mock
    private UserRepository repository;

    @Mock
    private SessionTokenRepository sessionTokenRepository;

    @InjectMocks
    private UpdateCurrentUserService service;

    private static final PasswordEncoder PASSWORD_ENCODER = new BCryptPasswordEncoder();

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    public void testProcess(){
        final List<User> users = new ArrayList<>();
        final User user = UserTestBuilder.builder()
                .id("123")
                .username("Username")
                .password("Password")
                .status(Status.ACTIVE)
                .role(Role.ADMIN)
                .email("email@email.com")
                .build();
        users.add(user);

        final User updatedUser = UserTestBuilder.builder()
                .id("123")
                .username("UpdatedUsername")
                .password("UpdatedPassword")
                .status(Status.ACTIVE)
                .role(Role.ADMIN)
                .email("email@email.com")
                .build();

        Mockito.when(repository.findOne(Mockito.anyString())).thenReturn(Optional.of(user));
        Mockito.when(repository.findAll()).thenReturn(users);
        Mockito.when(repository.save(Mockito.any(User.class))).thenReturn(updatedUser);
        final UpdateCurrentUserInput input = UpdateCurrentUserInput.builder()
                .fullName(updatedUser.getFullName()
                        .orElse(null))
                .password(updatedUser.getPassword())
                .email(updatedUser.getEmail()
                        .orElse(null))
                .username(updatedUser.getUsername())
                .build();
        final ServiceTask<UpdateCurrentUserInput> serviceTask = ServiceTask.of(input, "Username");
        final ServiceResult<UpdateCurrentUserOutput> serviceResult = service.process(serviceTask);
        final UpdateCurrentUserOutput output = serviceResult.getOutput();

        final String encodedPassword = PASSWORD_ENCODER.encode(user.getPassword());
        final User returnedUser = output.getUpdatedUser()
                .orElse(null);
        Assertions.assertNotNull(returnedUser);
        Assertions.assertEquals(updatedUser.getId(), returnedUser.getId());
        Assertions.assertEquals(updatedUser.getPassword(), returnedUser.getPassword());
        Assertions.assertNotEquals(encodedPassword, returnedUser.getPassword());
        Assertions.assertEquals(updatedUser.getEmail(), returnedUser.getEmail());
        Assertions.assertEquals(updatedUser.getRole(), returnedUser.getRole());
        Assertions.assertEquals(updatedUser.getStatus(), returnedUser.getStatus());
        Assertions.assertEquals(updatedUser.getUsername(), returnedUser.getUsername());
        Mockito.verify(repository, Mockito.times(1)).save(Mockito.any(User.class));
    }

    @Test
    public void testProcessWithoutPasswordKeepsThePassword(){
        final User user = UserTestBuilder.builder()
                .id("123")
                .username("Username")
                .password(PASSWORD_ENCODER.encode("Password"))
                .status(Status.ACTIVE)
                .role(Role.ADMIN)
                .build();
        Mockito.when(repository.findOne(Mockito.anyString())).thenReturn(Optional.of(user));
        Mockito.when(repository.findAll()).thenReturn(List.of(user));
        Mockito.when(repository.save(Mockito.any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        final UpdateCurrentUserInput input = UpdateCurrentUserInput.builder()
                .username("Username")
                .fullName("New name")
                .email("new@email.com")
                .build();
        service.process(ServiceTask.of(input, "Username"));

        final ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        Mockito.verify(repository, Mockito.times(1)).save(saved.capture());
        Assertions.assertEquals(user.getPassword(), saved.getValue().getPassword());
        Assertions.assertEquals("New name", saved.getValue().getFullName().orElse(null));
    }


    /** The password that the installation gave is replaced by an own one (CASTLEMOCK-0067) */
    @Test
    public void testANewPasswordTakesTheMarkAway(){
        final User user = UserTestBuilder.builder()
                .id("123")
                .username("admin")
                .password(PASSWORD_ENCODER.encode("admin"))
                .status(Status.ACTIVE)
                .role(Role.ADMIN)
                .build()
                .toBuilder()
                .passwordChangeRequired(true)
                .build();
        Mockito.when(repository.findOne(Mockito.anyString())).thenReturn(Optional.of(user));
        Mockito.when(repository.findAll()).thenReturn(List.of(user));
        Mockito.when(repository.save(Mockito.any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // The present password is not a new one
        final UpdateCurrentUserInput same = UpdateCurrentUserInput.builder().username("admin").password("admin").build();
        final IllegalArgumentException refused = Assertions.assertThrows(IllegalArgumentException.class,
                () -> service.process(ServiceTask.of(same, "admin")));
        Assertions.assertEquals(AbstractUserService.SAME_PASSWORD_MESSAGE, refused.getMessage());
        Mockito.verify(repository, Mockito.never()).save(Mockito.any(User.class));

        // A change of the name alone leaves the mark
        service.process(ServiceTask.of(UpdateCurrentUserInput.builder().username("admin").fullName("The admin").build(), "admin"));
        final ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        Mockito.verify(repository, Mockito.times(1)).save(saved.capture());
        Assertions.assertTrue(saved.getValue().isPasswordChangeRequired());

        service.process(ServiceTask.of(UpdateCurrentUserInput.builder().username("admin").password("a new password").build(), "admin"));
        Mockito.verify(repository, Mockito.times(2)).save(saved.capture());
        Assertions.assertFalse(saved.getValue().isPasswordChangeRequired());
        Assertions.assertTrue(PASSWORD_ENCODER.matches("a new password", saved.getValue().getPassword()));
    }
}
