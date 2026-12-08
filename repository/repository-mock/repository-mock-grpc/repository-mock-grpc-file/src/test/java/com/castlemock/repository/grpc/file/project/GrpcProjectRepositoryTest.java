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

package com.castlemock.repository.grpc.file.project;


import com.castlemock.model.mock.grpc.domain.GrpcProject;
import com.castlemock.model.mock.grpc.domain.GrpcProjectTestBuilder;
import com.castlemock.repository.core.file.FileRepositorySupport;
import com.castlemock.repository.grpc.file.project.model.GrpcProjectFile;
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
public class GrpcProjectRepositoryTest {

    @Mock
    private FileRepositorySupport fileRepositorySupport;
    @InjectMocks
    private GrpcProjectFileRepository repository;
    private static final String DIRECTORY = "/directory";
    private static final String EXTENSION = ".extension";

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
        ReflectionTestUtils.setField(repository, "grpcProjectFileDirectory", DIRECTORY);
        ReflectionTestUtils.setField(repository, "grpcProjectFileExtension", EXTENSION);
    }

    @Test
    public void testInitialize(){
        final List<GrpcProject> grpcProjects = new ArrayList<>();
        final GrpcProject grpcProject = GrpcProjectTestBuilder.builder().build();
        grpcProjects.add(grpcProject);
        Mockito.when(fileRepositorySupport.load(GrpcProject.class, DIRECTORY, EXTENSION)).thenReturn(grpcProjects);
        repository.initialize();
        Mockito.verify(fileRepositorySupport, Mockito.times(1)).load(GrpcProjectFile.class, DIRECTORY, EXTENSION);
    }

    @Test
    public void testFindOne(){
        final GrpcProject grpcProject = save();
        final GrpcProject returnedGrpcEvent = repository.findOne(grpcProject.getId()).orElse(null);
        Assertions.assertNotNull(returnedGrpcEvent);
        Assertions.assertEquals(returnedGrpcEvent.getId(), grpcProject.getId());
        Assertions.assertEquals(returnedGrpcEvent.getName(), grpcProject.getName());
        Assertions.assertEquals(returnedGrpcEvent.getDescription(), grpcProject.getDescription());
    }

    @Test
    public void testFindAll(){
        final GrpcProject grpcProject = save();
        final List<GrpcProject> grpcProjects = repository.findAll();
        Assertions.assertEquals(grpcProjects.size(), 1);
        Assertions.assertEquals(grpcProjects.getFirst().getId(), grpcProject.getId());
        Assertions.assertEquals(grpcProjects.getFirst().getName(), grpcProject.getName());
        Assertions.assertEquals(grpcProjects.getFirst().getDescription(), grpcProject.getDescription());
    }

    @Test
    public void testSave(){
        save();
        Mockito.verify(fileRepositorySupport, Mockito.times(1)).save(Mockito.any(GrpcProjectFile.class), Mockito.anyString());
    }

    @Test
    public void testDelete(){
        final GrpcProject grpcProject = save();
        repository.delete(grpcProject.getId());
        Mockito.verify(fileRepositorySupport, Mockito.times(1)).delete(DIRECTORY + File.separator + grpcProject.getId() + EXTENSION);
    }

    @Test
    public void testCount(){
        save();
        final Integer count = repository.count();
        Assertions.assertEquals(Integer.valueOf(1), count);
    }

    private GrpcProject save(){
        final GrpcProject grpcProject = GrpcProjectTestBuilder.builder().build();
        repository.save(grpcProject);
        return grpcProject;
    }

}
