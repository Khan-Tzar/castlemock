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


package com.castlemock.web.mock.soap.definition;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * A WSDL that is uploaded together with the files it needs, as one zip archive: the WSDL files
 * (.wsdl) and the schema files (.xsd), in any folders. Other files in the archive are ignored.
 *
 * @since 1.86
 */
public final class WsdlArchive {

    /** An archive that cannot be used, with the reason for the user */
    public static final class Refused extends RuntimeException {
        private static final long serialVersionUID = 1L;

        public Refused(final String message) {
            super(message);
        }
    }

    static final int MAX_FILES = 300;
    static final long MAX_BYTES = 30L * 1024 * 1024;

    private final Map<String, byte[]> wsdls = new LinkedHashMap<>();
    private final Map<String, String> schemas = new LinkedHashMap<>();

    private WsdlArchive() {
    }

    /** True for the first bytes of a zip archive */
    public static boolean isZip(final byte[] content) {
        return content != null && content.length > 3 && content[0] == 'P' && content[1] == 'K'
                && content[2] == 3 && content[3] == 4;
    }

    /**
     * @throws Refused When the archive cannot be read, is too large or has no WSDL
     */
    public static WsdlArchive read(final byte[] content) {
        final WsdlArchive archive = new WsdlArchive();
        long total = 0;
        int files = 0;
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(content), StandardCharsets.UTF_8)) {
            for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                if (entry.isDirectory()) {
                    continue;
                }
                if (++files > MAX_FILES) {
                    throw new Refused("The archive has more than " + MAX_FILES + " files.");
                }
                // The size is counted while reading: the size that the archive states is not trusted
                final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                final byte[] buffer = new byte[8192];
                for (int read = zip.read(buffer); read >= 0; read = zip.read(buffer)) {
                    total += read;
                    if (total > MAX_BYTES) {
                        throw new Refused("The files of the archive are larger than " + MAX_BYTES / 1024 / 1024 + " MB together.");
                    }
                    bytes.write(buffer, 0, read);
                }
                final String name = name(entry.getName());
                final String lower = name.toLowerCase(Locale.ROOT);
                if (name.isEmpty() || lower.startsWith("__macosx/") || lower.substring(lower.lastIndexOf('/') + 1).startsWith(".")) {
                    continue;
                }
                if (lower.endsWith(".wsdl")) {
                    archive.wsdls.put(name, bytes.toByteArray());
                } else if (lower.endsWith(".xsd")) {
                    archive.schemas.put(name, text(bytes.toByteArray()));
                }
            }
        } catch (IOException exception) {
            throw new Refused("The archive cannot be read: " + exception.getMessage());
        }
        if (archive.wsdls.isEmpty()) {
            throw new Refused("The archive has no .wsdl file.");
        }
        return archive;
    }

    /** The WSDL files: the path inside the archive and the content */
    public Map<String, byte[]> wsdls() {
        return wsdls;
    }

    /** The schema files: the path inside the archive and the content */
    public Map<String, String> schemas() {
        return schemas;
    }

    /** The path as a name of a resource: forward slashes, and nothing that climbs out of the archive */
    private static String name(final String entryName) {
        final StringBuilder name = new StringBuilder();
        for (String part : entryName.replace('\\', '/').split("/")) {
            if (part.isEmpty() || ".".equals(part) || "..".equals(part)) {
                continue;
            }
            if (name.length() > 0) {
                name.append('/');
            }
            name.append(part.replaceAll("[\\p{Cntrl}]", "_"));
        }
        return name.toString();
    }

    /** The text of an XML file in its own encoding (UTF-8 unless a byte order mark says UTF-16) */
    private static String text(final byte[] bytes) {
        if (bytes.length >= 2 && ((bytes[0] == (byte) 0xFE && bytes[1] == (byte) 0xFF) || (bytes[0] == (byte) 0xFF && bytes[1] == (byte) 0xFE))) {
            return new String(bytes, StandardCharsets.UTF_16);
        }
        if (bytes.length >= 3 && bytes[0] == (byte) 0xEF && bytes[1] == (byte) 0xBB && bytes[2] == (byte) 0xBF) {
            return new String(bytes, 3, bytes.length - 3, StandardCharsets.UTF_8);
        }
        return new String(bytes, StandardCharsets.UTF_8);
    }

}
