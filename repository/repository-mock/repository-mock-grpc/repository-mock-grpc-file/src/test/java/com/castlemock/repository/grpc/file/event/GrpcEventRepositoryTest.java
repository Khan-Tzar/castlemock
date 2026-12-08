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

package com.castlemock.repository.grpc.file.event;

import com.castlemock.model.mock.grpc.domain.GrpcEvent;
import com.castlemock.model.mock.grpc.domain.GrpcEventTestBuilder;
import com.castlemock.repository.core.file.FileRepositorySupport;
import com.castlemock.repository.grpc.file.event.model.GrpcEventFile;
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
public class GrpcEventRepositoryTest {

    @Mock
    private FileRepositorySupport fileRepositorySupport;
    @InjectMocks
    private GrpcEventFileRepository repository;
    private static final String DIRECTORY = "/directory";
    private static final String EXTENSION = ".extension";

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
        ReflectionTestUtils.setField(repository, "grpcEventFileDirectory", DIRECTORY);
        ReflectionTestUtils.setField(repository, "grpcEventFileExtension", EXTENSION);
    }

    @Test
    public void testInitialize(){
        List<GrpcEvent> grpcEvents = new ArrayList<>();
        GrpcEvent grpcEvent = GrpcEventTestBuilder.builder().build();
        grpcEvents.add(grpcEvent);
        Mockito.when(fileRepositorySupport.load(GrpcEvent.class, DIRECTORY, EXTENSION)).thenReturn(grpcEvents);
        repository.initialize();
        Mockito.verify(fileRepositorySupport, Mockito.times(1)).load(GrpcEventFile.class, DIRECTORY, EXTENSION);
    }

    @Test
    public void testFindOne(){
        final GrpcEvent grpcEvent = save();
        final GrpcEvent returnedGrpcEvent = repository.findOne(grpcEvent.getId()).orElse(null);
        Assertions.assertNotNull(returnedGrpcEvent);
        Assertions.assertEquals(returnedGrpcEvent.getProjectId(), grpcEvent.getProjectId());
        Assertions.assertEquals(returnedGrpcEvent.getId(), grpcEvent.getId());
        Assertions.assertEquals(returnedGrpcEvent.getResourceName(), grpcEvent.getResourceName());
        Assertions.assertEquals(returnedGrpcEvent.getMethodId(), grpcEvent.getMethodId());
        Assertions.assertEquals(returnedGrpcEvent.getProtoServiceId(), grpcEvent.getProtoServiceId());
        Assertions.assertEquals(returnedGrpcEvent.getResourceName(), grpcEvent.getResourceName());
    }

    @Test
    public void testFindAll(){
        final GrpcEvent grpcEvent = save();
        final List<GrpcEvent> grpcEvents = repository.findAll();
        Assertions.assertEquals(grpcEvents.size(), 1);
        Assertions.assertEquals(grpcEvents.getFirst().getProjectId(), grpcEvent.getProjectId());
        Assertions.assertEquals(grpcEvents.getFirst().getId(), grpcEvent.getId());
        Assertions.assertEquals(grpcEvents.getFirst().getResourceName(), grpcEvent.getResourceName());
        Assertions.assertEquals(grpcEvents.getFirst().getMethodId(), grpcEvent.getMethodId());
        Assertions.assertEquals(grpcEvents.getFirst().getProtoServiceId(), grpcEvent.getProtoServiceId());
        Assertions.assertEquals(grpcEvents.getFirst().getResourceName(), grpcEvent.getResourceName());
        
    }

    @Test
    public void testSave(){
        save();
        Mockito.verify(fileRepositorySupport, Mockito.times(1)).save(Mockito.any(GrpcEventFile.class), Mockito.anyString());
    }

    @Test
    public void testDelete(){
        final GrpcEvent grpcEvent = save();
        repository.delete(grpcEvent.getId());
        Mockito.verify(fileRepositorySupport, Mockito.times(1)).delete(DIRECTORY + File.separator + grpcEvent.getId() + EXTENSION);
    }

    @Test
    public void testCount(){
        final GrpcEvent grpcEvent = save();
        final Integer count = repository.count();
        Assertions.assertEquals(Integer.valueOf(1), count);
    }

    private GrpcEvent save(){
        final GrpcEvent grpcEvent = GrpcEventTestBuilder.builder().build();
        repository.save(grpcEvent);
        return grpcEvent;
    }

}
