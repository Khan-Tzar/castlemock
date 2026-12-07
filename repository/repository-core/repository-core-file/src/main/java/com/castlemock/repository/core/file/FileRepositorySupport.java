/*
 * Copyright 2016 Karl Dahlgren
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

package com.castlemock.repository.core.file;

import com.castlemock.repository.core.file.http.model.HttpHeaderFile;
import com.castlemock.repository.core.file.http.model.HttpParameterFile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import javax.xml.bind.JAXBContext;
import javax.xml.bind.JAXBException;
import javax.xml.bind.Marshaller;
import javax.xml.bind.Unmarshaller;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collection;
import java.util.Collections;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static java.util.stream.Collectors.toList;

/**
 * @author Karl Dahlgren
 * @since 1.4
 */
@Component
public class FileRepositorySupport {

    private static final Logger LOGGER = LoggerFactory.getLogger(FileRepositorySupport.class);
    private static final String TEMPORARY_POSTFIX = ".tmp";

    public String load(String directory, String filename){
        final Path path = FileSystems.getDefault().getPath(directory);
        this.createDirectory(path);

        final File file = new File(directory, filename);
        try {
            final byte[] raw = Files.readAllBytes(file.toPath());
            return new String(raw);
        } catch (IOException e) {
            LOGGER.error("Unable to find the following file: " + filename, e);
            throw new IllegalStateException("Unable to find the following file: " + filename, e);
        }
    }

    /**
     * The content of a file as it is on the disk, or null when there is no such file.
     */
    public String read(final String filename){
        final File file = new File(filename);
        if(!file.isFile()){
            return null;
        }
        try {
            return Files.readString(file.toPath(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Unable to read the following file: " + filename, e);
        }
    }

    /**
     * Reads an object from the content of its file.
     */
    @SuppressWarnings("unchecked")
    public <T> T parse(final Class<T> entityClass, final String content){
        try {
            final JAXBContext jaxbContext = JAXBContext.newInstance(entityClass, HttpHeaderFile.class, HttpParameterFile.class);
            return (T) jaxbContext.createUnmarshaller().unmarshal(new java.io.StringReader(content));
        } catch (JAXBException e) {
            throw new IllegalStateException("Unable to parse the stored state of " + entityClass.getSimpleName() + ": " + rootMessage(e), e);
        }
    }

    /**
     * Reads an object from a file that a person wrote: a value that does not fit its field
     * (a word where a number belongs, an unknown choice) is refused instead of left out.
     */
    @SuppressWarnings("unchecked")
    public <T> T parseStrict(final Class<T> entityClass, final String content){
        try {
            final JAXBContext jaxbContext = JAXBContext.newInstance(entityClass, HttpHeaderFile.class, HttpParameterFile.class);
            final Unmarshaller unmarshaller = jaxbContext.createUnmarshaller();
            unmarshaller.setEventHandler(event -> event.getSeverity() == javax.xml.bind.ValidationEvent.WARNING);
            return (T) unmarshaller.unmarshal(new java.io.StringReader(content));
        } catch (JAXBException e) {
            throw new IllegalArgumentException(rootMessage(e), e);
        }
    }

    /**
     * The content of the file that {@link #save(Object, String)} writes for an object.
     */
    public <T> String write(final T type){
        try {
            final Marshaller marshaller = JAXBContext.newInstance(type.getClass()).createMarshaller();
            marshaller.setProperty(Marshaller.JAXB_FORMATTED_OUTPUT, true);
            final java.io.StringWriter writer = new java.io.StringWriter();
            marshaller.marshal(type, writer);
            return writer.toString();
        } catch (JAXBException e) {
            throw new IllegalArgumentException(rootMessage(e), e);
        }
    }

    public void save(final String directory, final String filename, final String data){
        final Path path = FileSystems.getDefault().getPath(directory);
        this.createDirectory(path);

        final File file = new File(directory, filename);
        final File temporary = temporaryFile(file);
        try {
            try (final BufferedWriter writer = new BufferedWriter(new FileWriter(temporary, StandardCharsets.UTF_8))) {
                writer.write(data);
            }
            replace(temporary, file);
        } catch (Exception e) {
            deleteQuietly(temporary);
            LOGGER.error("Unable to save the following file: " + filename, e);
            throw new IllegalStateException("Unable to save the following file: " + filename, e);
        }
    }

    public <T> Collection<T> load(final Class<T> entityClass, final String directory, final String postfix){
        final Path path = FileSystems.getDefault().getPath(directory);
        this.createDirectory(path);

        LOGGER.debug("Start loading files for the following type: " + entityClass.getSimpleName());
        return Optional.of(new File(directory))
                .map(File::listFiles)
                .map(Stream::of)
                .map(files -> files
                        .filter(File::isFile)
                        .filter(file -> !isLeftover(file, postfix))
                        .filter(file -> file.getName().endsWith(postfix))
                        .map(file -> load(file, entityClass))
                        .flatMap(Optional::stream)
                        .collect(toList()))
                .orElseGet(Collections::emptyList);
    }

    @SuppressWarnings("unchecked")
    private <T> Optional<T> load(final File file, final Class<T> entityClass){
        try(final InputStream inputStream= new FileInputStream(file)) {
            try(final Reader reader = new InputStreamReader(inputStream, StandardCharsets.UTF_8)){
                final JAXBContext jaxbContext = JAXBContext.newInstance(entityClass, HttpHeaderFile.class, HttpParameterFile.class);
                final Unmarshaller jaxbUnmarshaller = jaxbContext.createUnmarshaller();
                LOGGER.debug("\tLoaded " + file.getName());
                return Optional.ofNullable((T) jaxbUnmarshaller.unmarshal(reader));
            }
        } catch (JAXBException | IOException e) {
            // The file is skipped and the start goes on, so one line is enough. The stack trace
            // says nothing more than the message of the parser
            LOGGER.warn("Unable to parse the following file, it is skipped: {} ({}). "
                    + "It is not complete or not valid, repair it or delete it", file.getAbsolutePath(), rootMessage(e));
            LOGGER.debug("The file " + file.getAbsolutePath() + " could not be parsed", e);
        }
        return Optional.empty();
    }

    /**
     * A file that was being written when the application was stopped. It never got its real
     * name, so nothing is lost when it is removed.
     */
    private boolean isLeftover(final File file, final String postfix){
        final String name = file.getName();
        if(!name.endsWith(TEMPORARY_POSTFIX) || !name.contains(postfix + ".")){
            return false;
        }
        LOGGER.warn("Removing the following file, it was left half written by an earlier stop: " + file.getAbsolutePath());
        deleteQuietly(file);
        return true;
    }

    private static String rootMessage(final Throwable throwable){
        String message = throwable.toString();
        // A cause that points back to itself would never end
        Throwable cause = throwable.getCause();
        for(int depth = 0; cause != null && depth < 10; depth++){
            if(cause.getMessage() != null){
                message = cause.getMessage();
            }
            cause = cause.getCause() == cause ? null : cause.getCause();
        }
        return message.replaceAll("\\s+", " ").trim();
    }

    /**
     * The file is written under another name and gets its own name when it is complete, so a
     * stop in the middle of the writing cannot leave half a file under the real name.
     */
    private static File temporaryFile(final File file){
        return new File(file.getParentFile(), file.getName() + "." + UUID.randomUUID() + TEMPORARY_POSTFIX);
    }

    private static void replace(final File temporary, final File file) throws IOException {
        try {
            Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void deleteQuietly(final File file){
        try {
            Files.deleteIfExists(file.toPath());
        } catch (IOException e) {
            LOGGER.warn("Unable to delete the following file: " + file + " (" + e.getMessage() + ")");
        }
    }

    public <T> void save(T type, String filename){
        final File file = new File(filename);
        final File temporary = temporaryFile(file);
        try {
            final JAXBContext context = JAXBContext.newInstance(type.getClass());
            final Marshaller marshaller = context.createMarshaller();
            marshaller.setProperty(Marshaller.JAXB_FORMATTED_OUTPUT, true);
            try (final Writer writer = new FileWriter(temporary, StandardCharsets.UTF_8)) {
                marshaller.marshal(type, writer);
            }
            replace(temporary, file);
        } catch (JAXBException e) {
            deleteQuietly(temporary);
            LOGGER.error("Unable to parse file: " + filename, e);
            throw new IllegalStateException("Unable to parse the following file: " + filename, e);
        } catch (IOException e) {
            deleteQuietly(temporary);
            LOGGER.error("Unable to write file: " + filename, e);
            throw new IllegalStateException("Unable to write the following file: " + filename, e);
        }
    }

    public void delete(String filename){
        delete(new File(filename));
    }

    public void delete(String directory, String filename){
        delete(new File(directory, filename));
    }

    /**
     * Deletes the file. A file that is already gone is not an error: the outcome the caller
     * asked for is reached, and failing here would leave the entity in the repository with
     * no way to remove it.
     * @throws IllegalStateException if the file exists and cannot be deleted
     */
    private void delete(final File file){
        try {
            if(!Files.deleteIfExists(file.toPath())){
                LOGGER.warn("The following file was already deleted: " + file);
            }
        } catch (IOException e) {
            LOGGER.error("Unable to delete the following file: " + file, e);
            throw new IllegalStateException("Unable to delete the following file: " + file, e);
        }
    }

    private void createDirectory(Path path){
        if(!Files.exists(path)){
            try {
                LOGGER.debug("Creating the following directory: " + path);
                Files.createDirectories(path);
            } catch (IOException e) {
                LOGGER.error("Unable to create the following directory: " + path, e);
                throw new IllegalStateException("Unable to create the following folder: " + path);
            }
        }
        if(!Files.isDirectory(path)){
            throw new IllegalStateException("The provided path is not a directory: " + path);
        }
    }

}
