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

import com.castlemock.model.mock.mq.domain.MqMockResponse;
import com.castlemock.model.mock.mq.domain.MqChannel;
import com.castlemock.repository.Profiles;
import com.castlemock.repository.core.file.FileRepository;
import com.castlemock.repository.mq.file.project.converter.MqMockResponseConverter;
import com.castlemock.repository.mq.file.project.converter.MqMockResponseFileConverter;
import com.castlemock.repository.mq.file.project.model.MqMockResponseFile;
import com.castlemock.repository.mq.project.MqMockResponseRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
@Profile(Profiles.FILE)
public class MqMockResponseFileRepository extends FileRepository<MqMockResponseFile, MqMockResponse, String> implements MqMockResponseRepository {

    @Value(value = "${mq.response.file.directory}")
    private String fileDirectory;
    @Value(value = "${mq.response.file.extension}")
    private String fileExtension;

    public MqMockResponseFileRepository() {
        super(MqMockResponseFileConverter::toMqMockResponse, MqMockResponseConverter::toMqMockResponseFile);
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
    protected void checkType(final MqMockResponseFile type) {

    }


    /**
     * The post initialize channel can be used to run functionality for a specific service. The channel is called when
     * the channel {@link #initialize} has finished successful.
     *
     * The method is responsible to validate the imported types and make certain that all the collections are
     * initialized.
     * @see #initialize
     * @since 1.4
     */
    @Override
    protected void postInitiate() {
    }

    @Override
    public void deleteWithChannelId(final String channelId) {
        this.collection.values()
                .stream()
                .filter(mockResponse -> mockResponse.getChannelId().equals(channelId))
                .map(MqMockResponseFile::getId)
                .toList()
                .forEach(this::delete);
    }

    @Override
    public List<MqMockResponse> findWithChannelId(final String channelId) {
        return this.collection.values()
                .stream()
                .filter(mockResponse -> mockResponse.getChannelId().equals(channelId))
                .map(MqMockResponseFileConverter::toMqMockResponse)
                .toList();
    }

    /**
     * Retrieve the {@link MqChannel} id
     * for the {@link MqMockResponse} with the provided id.
     *
     * @param mockResponseId The id of the {@link MqMockResponse}.
     * @return The id of the channel.
     * @since 1.20
     */
    @Override
    public String getChannelId(final String mockResponseId) {
        final MqMockResponseFile mockResponse = this.collection.get(mockResponseId);

        if(mockResponse == null){
            throw new IllegalArgumentException("Unable to find a mock response with the following id: " + mockResponseId);
        }
        return mockResponse.getChannelId();
    }

}
