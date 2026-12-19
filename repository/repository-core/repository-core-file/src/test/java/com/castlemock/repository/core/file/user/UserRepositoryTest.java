/*
 * Copyright 2018 Karl Dahlgren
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

package com.castlemock.repository.core.file.user;


import com.castlemock.model.core.user.User;
import com.castlemock.model.core.user.UserTestBuilder;
import com.castlemock.repository.core.file.FileRepositorySupport;
import com.castlemock.repository.core.file.user.model.UserFile;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * @author Karl Dahlgren
 * @since 1.4
 */
public class UserRepositoryTest {

    @Mock
    private FileRepositorySupport fileRepositorySupport;
    @InjectMocks
    private UserFileRepository repository;

    private static final String DIRECTORY = "/directory";
    private static final String EXTENSION = ".extension";

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
        ReflectionTestUtils.setField(repository, "userFileDirectory", DIRECTORY);
        ReflectionTestUtils.setField(repository, "userFileExtension", EXTENSION);
    }

    @Test
    public void testInitialize(){
        List<User> users = new ArrayList<>();
        User user = UserTestBuilder.builder().build();
        users.add(user);
        Mockito.when(fileRepositorySupport.load(User.class, DIRECTORY, EXTENSION)).thenReturn(users);
        repository.initialize();
        Mockito.verify(fileRepositorySupport, Mockito.times(1)).load(UserFile.class, DIRECTORY, EXTENSION);
    }

    @Test
    public void testFindOne(){
        final User user = save();
        final User returnedUser = repository.findOne(user.getId())
                        .orElse(null);
        Assertions.assertNotNull(returnedUser);
        Assertions.assertEquals(user.getId(), returnedUser.getId());
        Assertions.assertEquals(user.getEmail(), returnedUser.getEmail());
        Assertions.assertEquals(user.getPassword(), returnedUser.getPassword());
        Assertions.assertEquals(user.getRole(), returnedUser.getRole());
        Assertions.assertEquals(user.getStatus(), returnedUser.getStatus());
        Assertions.assertEquals(user.getUsername(), returnedUser.getUsername());
    }

    @Test
    public void testFindAll(){
        final User user = save();
        final List<User> users = repository.findAll();
        Assertions.assertEquals(users.size(), 1);
        Assertions.assertEquals(users.getFirst(), user);
    }

    @Test
    public void testSave(){
        save();
        Mockito.verify(fileRepositorySupport, Mockito.times(1)).save(Mockito.any(UserFile.class), Mockito.anyString());
    }

    @Test
    public void testDelete(){
        final User user = save();
        repository.delete(user.getId());
        Mockito.verify(fileRepositorySupport, Mockito.times(1)).delete(DIRECTORY + File.separator + user.getId() + EXTENSION);
    }

    @Test
    public void testCount(){
        save();
        final Integer count = repository.count();
        Assertions.assertEquals(Integer.valueOf(1), count);
    }

    private User save(){
        final User user = UserTestBuilder.builder().build();
        repository.save(user);
        return user;
    }

    /** A new installation: admin/admin, and the first login has to choose a password (CASTLEMOCK-0067) */
    @Test
    public void testTheFirstAdministratorHasToChangeThePassword(){
        repository.initialize();
        final List<User> users = repository.findAll();
        Assertions.assertEquals(1, users.size());
        Assertions.assertEquals("admin", users.getFirst().getUsername());
        Assertions.assertTrue(users.getFirst().isPasswordChangeRequired());
        Assertions.assertTrue(new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder()
                .matches("admin", users.getFirst().getPassword()));
        // The mark is in the file of the user, so it is still there after a restart
        final org.mockito.ArgumentCaptor<UserFile> saved = org.mockito.ArgumentCaptor.forClass(UserFile.class);
        Mockito.verify(fileRepositorySupport).save(saved.capture(), Mockito.anyString());
        Assertions.assertTrue(saved.getValue().isPasswordChangeRequired());
    }

    /** CASTLEMOCK_ADMIN_PASSWORD gives the first administrator a password of the installation's own */
    @Test
    public void testTheFirstAdministratorWithAGivenPassword(){
        ReflectionTestUtils.setField(repository, "firstAdminPassword", "set by the installation");
        repository.initialize();
        final User user = repository.findAll().getFirst();
        Assertions.assertFalse(user.isPasswordChangeRequired());
        Assertions.assertTrue(new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder()
                .matches("set by the installation", user.getPassword()));
    }

    /** An empty variable is no password */
    @Test
    public void testAnEmptyGivenPasswordIsNone(){
        ReflectionTestUtils.setField(repository, "firstAdminPassword", "  ");
        repository.initialize();
        Assertions.assertTrue(repository.findAll().getFirst().isPasswordChangeRequired());
    }

    /** An installation that has users already is left as it is */
    @Test
    public void testExistingUsersAreNotMarked(){
        final UserFile existing = com.castlemock.repository.core.file.user.converter.UserConverter.toUserFile(
                UserTestBuilder.builder().build());
        Mockito.when(fileRepositorySupport.load(UserFile.class, DIRECTORY, EXTENSION)).thenReturn(List.of(existing));
        repository.initialize();
        Assertions.assertEquals(1, repository.findAll().size());
        Assertions.assertFalse(repository.findAll().getFirst().isPasswordChangeRequired());
        Mockito.verify(fileRepositorySupport, Mockito.never()).save(Mockito.any(UserFile.class), Mockito.anyString());
    }

}
