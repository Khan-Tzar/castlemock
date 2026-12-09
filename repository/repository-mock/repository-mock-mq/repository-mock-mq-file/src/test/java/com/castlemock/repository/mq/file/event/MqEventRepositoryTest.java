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

package com.castlemock.repository.mq.file.event;

import com.castlemock.model.mock.mq.domain.MqEvent;
import com.castlemock.model.mock.mq.domain.MqEventTestBuilder;
import com.castlemock.repository.core.file.FileRepositorySupport;
import com.castlemock.repository.mq.file.event.model.MqEventFile;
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
public class MqEventRepositoryTest {

    @Mock
    private FileRepositorySupport fileRepositorySupport;
    @InjectMocks
    private MqEventFileRepository repository;
    private static final String DIRECTORY = "/directory";
    private static final String EXTENSION = ".extension";

    @BeforeEach
    public void setup() {
        MockitoAnnotations.openMocks(this);
        ReflectionTestUtils.setField(repository, "mqEventFileDirectory", DIRECTORY);
        ReflectionTestUtils.setField(repository, "mqEventFileExtension", EXTENSION);
    }

    @Test
    public void testInitialize(){
        List<MqEvent> mqEvents = new ArrayList<>();
        MqEvent mqEvent = MqEventTestBuilder.builder().build();
        mqEvents.add(mqEvent);
        Mockito.when(fileRepositorySupport.load(MqEvent.class, DIRECTORY, EXTENSION)).thenReturn(mqEvents);
        repository.initialize();
        Mockito.verify(fileRepositorySupport, Mockito.times(1)).load(MqEventFile.class, DIRECTORY, EXTENSION);
    }

    @Test
    public void testFindOne(){
        final MqEvent mqEvent = save();
        final MqEvent returnedMqEvent = repository.findOne(mqEvent.getId()).orElse(null);
        Assertions.assertNotNull(returnedMqEvent);
        Assertions.assertEquals(returnedMqEvent.getProjectId(), mqEvent.getProjectId());
        Assertions.assertEquals(returnedMqEvent.getId(), mqEvent.getId());
        Assertions.assertEquals(returnedMqEvent.getResourceName(), mqEvent.getResourceName());
        Assertions.assertEquals(returnedMqEvent.getChannelId(), mqEvent.getChannelId());
        Assertions.assertEquals(returnedMqEvent.getProjectId(), mqEvent.getProjectId());
        Assertions.assertEquals(returnedMqEvent.getResourceName(), mqEvent.getResourceName());
    }

    @Test
    public void testFindAll(){
        final MqEvent mqEvent = save();
        final List<MqEvent> mqEvents = repository.findAll();
        Assertions.assertEquals(mqEvents.size(), 1);
        Assertions.assertEquals(mqEvents.getFirst().getProjectId(), mqEvent.getProjectId());
        Assertions.assertEquals(mqEvents.getFirst().getId(), mqEvent.getId());
        Assertions.assertEquals(mqEvents.getFirst().getResourceName(), mqEvent.getResourceName());
        Assertions.assertEquals(mqEvents.getFirst().getChannelId(), mqEvent.getChannelId());
        Assertions.assertEquals(mqEvents.getFirst().getProjectId(), mqEvent.getProjectId());
        Assertions.assertEquals(mqEvents.getFirst().getResourceName(), mqEvent.getResourceName());
        
    }

    @Test
    public void testSave(){
        save();
        Mockito.verify(fileRepositorySupport, Mockito.times(1)).save(Mockito.any(MqEventFile.class), Mockito.anyString());
    }

    @Test
    public void testDelete(){
        final MqEvent mqEvent = save();
        repository.delete(mqEvent.getId());
        Mockito.verify(fileRepositorySupport, Mockito.times(1)).delete(DIRECTORY + File.separator + mqEvent.getId() + EXTENSION);
    }

    @Test
    public void testCount(){
        final MqEvent mqEvent = save();
        final Integer count = repository.count();
        Assertions.assertEquals(Integer.valueOf(1), count);
    }

    private MqEvent save(){
        final MqEvent mqEvent = MqEventTestBuilder.builder().build();
        repository.save(mqEvent);
        return mqEvent;
    }

}
