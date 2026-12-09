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

package com.castlemock.web.mock.grpc.definition;

import com.castlemock.service.mock.grpc.proto.ProtoSchema;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * The .proto files of an upload: single files, or a zip archive that keeps their folders.
 * <p>
 * An import names a file by its path, and a browser sends a file without its folder. So a
 * file that an import asks for under another path than it came with is put where the
 * import expects it, as long as it is clear which file is meant.
 *
 * @since 2.1
 */
public final class ProtoArchive {

    /** The reason an upload is not taken, written for the person who made it */
    public static final class Refused extends RuntimeException {

        private static final long serialVersionUID = 1L;

        public Refused(final String message) {
            super(message);
        }
    }

    /** A file of the upload, as it came */
    public record Upload(String name, byte[] content) {
    }

    static final int MAX_FILES = 500;
    static final int MAX_FILE_BYTES = 2 * 1024 * 1024;
    private static final String SUFFIX = ".proto";
    private static final String BUILT_IN = "google/protobuf/";
    private static final Pattern IMPORT = Pattern.compile("(?m)^\\s*import\\s+(?:public\\s+|weak\\s+)?\"([^\"]+)\"\\s*;");

    private ProtoArchive() {
    }

    /**
     * @return The text of every .proto file by its path
     * @throws Refused When there is no .proto file, or there are too many or too large ones
     */
    public static Map<String, String> read(final List<Upload> uploads) {
        final Map<String, String> files = new TreeMap<>();
        for (Upload upload : uploads) {
            if (isZip(upload.content())) {
                unzip(upload.content(), files);
            } else {
                final String name = upload.name() == null ? "" : upload.name().replace('\\', '/');
                add(files, name.substring(name.lastIndexOf('/') + 1), upload.content());
            }
        }
        if (files.isEmpty()) {
            throw new Refused("The upload has no .proto file");
        }
        return arranged(files);
    }

    static boolean isZip(final byte[] content) {
        return content != null && content.length > 3 && content[0] == 'P' && content[1] == 'K'
                && content[2] == 3 && content[3] == 4;
    }

    private static void unzip(final byte[] content, final Map<String, String> files) {
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(content))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                final String name = entry.getName().replace('\\', '/');
                if (entry.isDirectory() || !name.endsWith(SUFFIX) || name.contains("__MACOSX/")) {
                    continue;
                }
                final byte[] bytes = zip.readNBytes(MAX_FILE_BYTES + 1);
                add(files, name, bytes);
            }
        } catch (IOException exception) {
            throw new Refused("The zip archive cannot be read: " + exception.getMessage());
        }
    }

    private static void add(final Map<String, String> files, final String name, final byte[] content) {
        if (!name.endsWith(SUFFIX)) {
            throw new Refused("The file \"" + name + "\" is not a .proto file. Upload .proto files, or a zip archive of them");
        }
        if (content.length > MAX_FILE_BYTES) {
            throw new Refused("The file \"" + name + "\" is larger than " + (MAX_FILE_BYTES / 1024 / 1024) + " MB");
        }
        final String path;
        try {
            path = ProtoSchema.path(name);
        } catch (RuntimeException exception) {
            throw new Refused(exception.getMessage());
        }
        if (files.containsKey(path)) {
            throw new Refused("The upload has the file \"" + path + "\" twice");
        }
        if (files.size() >= MAX_FILES) {
            throw new Refused("The upload has more than " + MAX_FILES + " .proto files");
        }
        files.put(path, text(content));
    }

    private static String text(final byte[] content) {
        final String text = new String(content, StandardCharsets.UTF_8);
        return text.startsWith("\uFEFF") ? text.substring(1) : text;
    }

    /**
     * Puts the files where the imports expect them: a folder that all of them are in and no
     * import names is taken away, and a file that came without its folder is moved to the
     * path that an import gives it, when only one file has that name.
     */
    static Map<String, String> arranged(final Map<String, String> files) {
        Map<String, String> current = new TreeMap<>(files);
        for (int round = 0; round < MAX_FILES; round++) {
            final Optional<String> missing = missing(current);
            if (missing.isEmpty()) {
                return current;
            }
            final String wanted = missing.get();
            // 1. The files are below a folder that the imports do not name
            final List<String> below = current.keySet().stream().filter(path -> path.endsWith("/" + wanted)).toList();
            if (below.size() == 1) {
                final String prefix = below.get(0).substring(0, below.get(0).length() - wanted.length());
                final Map<String, String> moved = new TreeMap<>();
                boolean clash = false;
                for (Map.Entry<String, String> file : current.entrySet()) {
                    final String path = file.getKey().startsWith(prefix) ? file.getKey().substring(prefix.length()) : file.getKey();
                    clash = clash || moved.put(path, file.getValue()) != null;
                }
                if (!clash) {
                    current = moved;
                    continue;
                }
            }
            // 2. The file came without its folder
            final String base = wanted.substring(wanted.lastIndexOf('/') + 1);
            final List<String> named = current.keySet().stream()
                    .filter(path -> path.equals(base) || path.endsWith("/" + base)).toList();
            if (named.size() == 1) {
                current.put(wanted, current.remove(named.get(0)));
                continue;
            }
            // Not clear which file is meant: the reading of the files says what is missing
            return current;
        }
        return current;
    }

    private static Optional<String> missing(final Map<String, String> files) {
        final List<String> missing = new ArrayList<>();
        for (String text : files.values()) {
            final Matcher matcher = IMPORT.matcher(text);
            while (matcher.find()) {
                final String path = matcher.group(1);
                if (!path.startsWith(BUILT_IN) && !files.containsKey(path)) {
                    missing.add(path);
                }
            }
        }
        return missing.stream().sorted().findFirst();
    }
}
