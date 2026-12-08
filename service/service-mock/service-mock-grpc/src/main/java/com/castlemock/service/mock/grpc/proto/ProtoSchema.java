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

package com.castlemock.service.mock.grpc.proto;

import com.google.protobuf.DescriptorProtos;
import com.google.protobuf.Descriptors;
import com.google.protobuf.DynamicMessage;
import com.google.protobuf.InvalidProtocolBufferException;
import com.google.protobuf.util.JsonFormat;
import com.squareup.wire.schema.Location;
import com.squareup.wire.schema.ProtoFile;
import com.squareup.wire.schema.Schema;
import com.squareup.wire.schema.SchemaLoader;
import com.squareup.wire.schema.internal.SchemaEncoder;
import okio.BufferedSink;
import okio.Okio;
import okio.Path;
import okio.fakefilesystem.FakeFileSystem;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * The .proto files of a gRPC project, read at run time: the services and methods they
 * declare, and the conversion between a protobuf message and its JSON text.
 * <p>
 * The files are read as protoc reads them from one folder: a file is known by its path,
 * and an import names the path of another file. The types that come with protobuf
 * (google/protobuf/...) need no file.
 *
 * @since 2.1
 */
public final class ProtoSchema {

    private static final String ROOT = "/proto";

    /**
     * A method of a service, as the .proto file declares it.
     */
    public record Method(String service, String name, String inputType, String outputType,
                         boolean clientStreaming, boolean serverStreaming) {

        /** The name a client calls it by: package.Service/Method */
        public String fullName() {
            return service + "/" + name;
        }
    }

    private final Map<String, Descriptors.MethodDescriptor> methods;
    private final JsonFormat.Parser parser;
    private final JsonFormat.Printer printer;

    private ProtoSchema(final Map<String, Descriptors.MethodDescriptor> methods,
                        final JsonFormat.TypeRegistry registry) {
        this.methods = methods;
        this.parser = JsonFormat.parser().usingTypeRegistry(registry);
        this.printer = JsonFormat.printer().usingTypeRegistry(registry);
    }

    /**
     * Reads the files.
     *
     * @param files The text of every file, by its path (for example "shop/v1/order.proto")
     * @throws ProtoException When a path is not allowed, or a file cannot be read: a syntax
     *                        error, an import that is not among the files, an unknown type
     */
    public static ProtoSchema read(final Map<String, String> files) {
        if (files == null || files.isEmpty()) {
            throw new ProtoException("No .proto file was given");
        }
        final Map<String, String> checked = new TreeMap<>();
        files.forEach((path, text) -> checked.put(path(path), text == null ? "" : text));
        try {
            final FakeFileSystem fileSystem = new FakeFileSystem();
            for (Map.Entry<String, String> file : checked.entrySet()) {
                final Path path = Path.get(ROOT + "/" + file.getKey());
                final Path folder = path.parent();
                if (folder != null) {
                    fileSystem.createDirectories(folder);
                }
                try (BufferedSink sink = Okio.buffer(fileSystem.sink(path))) {
                    sink.writeUtf8(file.getValue());
                }
            }
            final SchemaLoader loader = new SchemaLoader(fileSystem);
            loader.initRoots(List.of(Location.get(ROOT)), List.of(Location.get(ROOT)));
            final Schema schema = loader.loadSchema();
            final SchemaEncoder encoder = new SchemaEncoder(schema);
            final Map<String, Descriptors.FileDescriptor> built = new HashMap<>();
            for (String path : checked.keySet()) {
                build(path, schema, encoder, built);
            }
            final Map<String, Descriptors.MethodDescriptor> methods = new LinkedHashMap<>();
            final JsonFormat.TypeRegistry.Builder registry = JsonFormat.TypeRegistry.newBuilder();
            for (Descriptors.FileDescriptor file : built.values()) {
                registry.add(file.getMessageTypes());
            }
            for (String path : checked.keySet()) {
                for (Descriptors.ServiceDescriptor service : built.get(path).getServices()) {
                    for (Descriptors.MethodDescriptor method : service.getMethods()) {
                        methods.put(service.getFullName() + "/" + method.getName(), method);
                    }
                }
            }
            return new ProtoSchema(methods, registry.build());
        } catch (ProtoException exception) {
            throw exception;
        } catch (IOException | RuntimeException | Descriptors.DescriptorValidationException exception) {
            throw new ProtoException("The .proto files cannot be read: " + reason(exception), exception);
        }
    }

    private static Descriptors.FileDescriptor build(final String path, final Schema schema, final SchemaEncoder encoder,
                                                    final Map<String, Descriptors.FileDescriptor> built)
            throws InvalidProtocolBufferException, Descriptors.DescriptorValidationException {
        final Descriptors.FileDescriptor done = built.get(path);
        if (done != null) {
            return done;
        }
        final ProtoFile file = schema.protoFile(path);
        if (file == null) {
            throw new ProtoException("The file " + path + " is imported, and it is not among the files");
        }
        final DescriptorProtos.FileDescriptorProto proto =
                DescriptorProtos.FileDescriptorProto.parseFrom(encoder.encode(file).toByteArray());
        final List<Descriptors.FileDescriptor> dependencies = new ArrayList<>();
        for (String dependency : proto.getDependencyList()) {
            dependencies.add(build(dependency, schema, encoder, built));
        }
        final Descriptors.FileDescriptor descriptor = Descriptors.FileDescriptor.buildFrom(proto,
                dependencies.toArray(new Descriptors.FileDescriptor[0]));
        built.put(path, descriptor);
        return descriptor;
    }

    /**
     * The path of a file as it is kept: with forward slashes, relative, inside the folder.
     */
    public static String path(final String name) {
        final String path = name == null ? "" : name.trim().replace('\\', '/').replaceAll("^(\\./)+", "");
        if (path.isEmpty() || path.startsWith("/") || path.contains(":")
                || List.of(path.split("/")).contains("..") || path.contains("//")) {
            throw new ProtoException("The file name \"" + name + "\" is not allowed: "
                    + "a .proto file is named by its path inside the folder, for example shop/v1/order.proto");
        }
        if (!path.endsWith(".proto")) {
            throw new ProtoException("The file \"" + name + "\" is not a .proto file");
        }
        return path;
    }

    private static String reason(final Throwable exception) {
        final String message = exception.getMessage();
        return message == null || message.isBlank() ? exception.getClass().getSimpleName()
                : message.replace(ROOT + "/", "").strip();
    }

    /** The methods of all services, in the order of the files and of their declaration. */
    public List<Method> getMethods() {
        final List<Method> result = new ArrayList<>();
        methods.forEach((name, method) -> result.add(new Method(method.getService().getFullName(), method.getName(),
                method.getInputType().getFullName(), method.getOutputType().getFullName(),
                method.isClientStreaming(), method.isServerStreaming())));
        return result;
    }

    /**
     * @param fullName package.Service/Method
     */
    public Optional<Method> getMethod(final String fullName) {
        return getMethods().stream()
                .filter(method -> method.fullName().equals(fullName))
                .findFirst();
    }

    /**
     * The request of a method, as it came from the client, as JSON.
     */
    public String requestToJson(final String fullName, final byte[] message) {
        return toJson(descriptor(fullName).getInputType(), message);
    }

    /**
     * The answer of a method, as a real server sent it, as JSON.
     */
    public String responseToJson(final String fullName, final byte[] message) {
        return toJson(descriptor(fullName).getOutputType(), message);
    }

    /**
     * The answer of a method, written as JSON, as the message that is sent to the client.
     *
     * @throws ProtoException When the text is not JSON, or does not fit the type of the answer
     */
    public byte[] responseToMessage(final String fullName, final String json) {
        return toMessage(descriptor(fullName).getOutputType(), json);
    }

    /**
     * The request of a method, written as JSON, as the message that is sent to a server.
     */
    public byte[] requestToMessage(final String fullName, final String json) {
        return toMessage(descriptor(fullName).getInputType(), json);
    }

    /**
     * An answer of a method with every field of its own in it, each with the value it has
     * when it is not set: a text to start a mock response from.
     */
    public String emptyResponse(final String fullName) {
        final Descriptors.Descriptor type = descriptor(fullName).getOutputType();
        try {
            return printer.alwaysPrintFieldsWithNoPresence().print(DynamicMessage.getDefaultInstance(type));
        } catch (InvalidProtocolBufferException exception) {
            throw new ProtoException("No example of " + type.getFullName() + " can be written: "
                    + reason(exception), exception);
        }
    }

    private Descriptors.MethodDescriptor descriptor(final String fullName) {
        final Descriptors.MethodDescriptor method = methods.get(fullName);
        if (method == null) {
            throw new ProtoException("The .proto files have no method " + fullName);
        }
        return method;
    }

    private String toJson(final Descriptors.Descriptor type, final byte[] message) {
        try {
            return printer.print(DynamicMessage.parseFrom(type, message == null ? new byte[0] : message));
        } catch (InvalidProtocolBufferException exception) {
            throw new ProtoException("The message is not a " + type.getFullName() + ": " + reason(exception), exception);
        }
    }

    private byte[] toMessage(final Descriptors.Descriptor type, final String json) {
        final DynamicMessage.Builder builder = DynamicMessage.newBuilder(type);
        try {
            parser.merge(json == null || json.isBlank() ? "{}" : json, builder);
        } catch (InvalidProtocolBufferException exception) {
            throw new ProtoException("The text is not a " + type.getFullName() + " in JSON: "
                    + reason(exception), exception);
        }
        return builder.build().toByteArray();
    }
}
