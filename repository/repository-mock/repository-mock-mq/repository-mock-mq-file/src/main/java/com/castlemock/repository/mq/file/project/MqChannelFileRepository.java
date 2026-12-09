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


package com.castlemock.repository.mq.file.project;

import com.castlemock.model.mock.mq.domain.MqChannel;
import com.castlemock.repository.Profiles;
import com.castlemock.repository.core.file.FileRepository;
import com.castlemock.repository.mq.file.project.converter.MqChannelConverter;
import com.castlemock.repository.mq.file.project.converter.MqChannelFileConverter;
import com.castlemock.repository.mq.file.project.model.MqChannelFile;
import com.castlemock.repository.mq.project.MqChannelRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@Profile(Profiles.FILE)
public class MqChannelFileRepository extends FileRepository<MqChannelFile, MqChannel, String> implements MqChannelRepository {

    @Value(value = "${mq.channel.file.directory}")
    private String fileDirectory;
    @Value(value = "${mq.channel.file.extension}")
    private String fileExtension;


    public MqChannelFileRepository() {
        super(MqChannelFileConverter::toMqChannel, MqChannelConverter::toMqChannelFile);
    }

    /**
     * The method returns the directory for the specific file repository. The directory will be used to indicate
     * where files should be saved and loaded from. The channel is abstract and every subclass is responsible for
     * overriding the channel and provided the directory for their corresponding file type.
     *
     * @return The file directory where the files for the specific file repository could be saved and loaded from.
     */
    @Override
    protected String getFileDirectory() {
        return fileDirectory;
    }

    /**
     * The method returns the postfix for the file that the file repository is responsible for managing.
     * The channel is abstract and every subclass is responsible for overriding the channel and provided the postfix
     * for their corresponding file type.
     *
     * @return The file extension for the file type that the repository is responsible for managing .
     */
    @Override
    protected String getFileExtension() {
        return fileExtension;
    }

    /**
     * The method is responsible for controller that the type that is about the be saved to the file system is valid.
     * The method should check if the type contains all the necessary values and that the values are valid. This method
     * will always be called before a type is about to be saved. The main reason for why this is vital and done before
     * saving is to make sure that the type can be correctly saved to the file system, but also loaded from the
     * file system upon application startup. The method will throw an exception in case of the type not being acceptable.
     *
     * @param type The instance of the type that will be checked and controlled before it is allowed to be saved on
     *             the file system.
     * @see #save
     */
    @Override
    protected void checkType(final MqChannelFile type) {

    }

    /**
     * The post initialize channel can be used to run functionality for a specific service. The channel is called when
     * the channel {@link #initialize} has finished successful. The channel does not contain any functionality and the
     * whole idea is the it should be overridden by subclasses, but only if certain functionality is required to
     * run after the {@link #initialize} channel has completed.
     * @see #initialize
     */
    @Override
    public void postInitiate(){

    }

    @Override
    public void deleteWithProjectId(final String projectId) {
        this.collection.values()
                .stream()
                .filter(channel -> channel.getProjectId().equals(projectId))
                .map(MqChannelFile::getId)
                .toList()
                .forEach(this::delete);
    }


    @Override
    public List<MqChannel> findWithProjectId(final String projectId) {
        return this.collection.values()
                .stream()
                .filter(channel -> channel.getProjectId().equals(projectId))
                .map(MqChannelFileConverter::toMqChannel)
                .toList();
    }

    /**
     * The method provides the functionality to find a message queue channel with a specific name
     * @param mqChannelName The name of the channel that should be retrieved
     * @return A message queue channel that matches the search criteria. If no channel matches the provided
     * name then null will be returned.
     */
    @Override
    public Optional<MqChannel> findWithName(final String mqProjectId,
                                               final String mqChannelName){
        return this.collection.values()
                .stream()
                .filter(channel -> channel.getProjectId().equals(mqProjectId))
                .filter(channel -> channel.getName().equals(mqChannelName))
                .findFirst()
                .map(MqChannelFileConverter::toMqChannel);
    }

    /**
     * Retrieve the id of the project
     * for the {@link MqChannel} with the provided id.
     *
     * @param channelId The id of the {@link MqChannel}.
     * @return The id of the project.
     * @since 1.20
     */
    @Override
    public String getProjectId(String channelId) {
        final MqChannelFile channelFile = this.collection.get(channelId);

        if(channelFile == null){
            throw new IllegalArgumentException("Unable to find a channel with the following id: " + channelId);
        }
        return channelFile.getProjectId();
    }


}


