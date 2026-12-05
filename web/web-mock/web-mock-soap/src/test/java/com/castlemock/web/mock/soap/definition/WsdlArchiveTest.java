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

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class WsdlArchiveTest {

    private static byte[] zip(final Map<String, String> files) throws Exception {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            for (Map.Entry<String, String> file : files.entrySet()) {
                zip.putNextEntry(new ZipEntry(file.getKey()));
                zip.write(file.getValue().getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        }
        return bytes.toByteArray();
    }

    @Test
    public void wsdlAndSchemaFilesAreReadFromAnyFolder() throws Exception {
        final Map<String, String> files = new LinkedHashMap<>();
        files.put("service/order.wsdl", "<wsdl/>");
        files.put("service/xsd/types.XSD", "﻿<types/>");
        files.put("service\\shared\\ids.xsd", "<ids/>");
        files.put("README.txt", "not used");
        files.put("__MACOSX/service/._order.wsdl", "junk");
        files.put("service/.hidden.xsd", "junk");
        final byte[] content = zip(files);
        Assertions.assertTrue(WsdlArchive.isZip(content));

        final WsdlArchive archive = WsdlArchive.read(content);
        Assertions.assertEquals(List.of("service/order.wsdl"), List.copyOf(archive.wsdls().keySet()));
        Assertions.assertEquals(List.of("service/xsd/types.XSD", "service/shared/ids.xsd"), List.copyOf(archive.schemas().keySet()));
        // The byte order mark is not part of the file
        Assertions.assertEquals("<types/>", archive.schemas().get("service/xsd/types.XSD"));
    }

    @Test
    public void aPathNeverLeavesTheArchive() throws Exception {
        final WsdlArchive archive = WsdlArchive.read(zip(Map.of("../../etc/a.wsdl", "<wsdl/>", "/abs/./b.xsd", "<b/>")));
        Assertions.assertEquals(List.of("etc/a.wsdl"), List.copyOf(archive.wsdls().keySet()));
        Assertions.assertEquals(List.of("abs/b.xsd"), List.copyOf(archive.schemas().keySet()));
    }

    @Test
    public void anArchiveWithoutWsdlOrThatCannotBeReadIsRefusedWithTheReason() throws Exception {
        Assertions.assertEquals("The archive has no .wsdl file.", Assertions.assertThrows(WsdlArchive.Refused.class,
                () -> WsdlArchive.read(zip(Map.of("types.xsd", "<types/>")))).getMessage());
        Assertions.assertThrows(WsdlArchive.Refused.class, () -> WsdlArchive.read(new byte[]{'P', 'K', 3, 4, 0, 0}));
        Assertions.assertFalse(WsdlArchive.isZip("<wsdl:definitions/>".getBytes(StandardCharsets.UTF_8)));
        Assertions.assertFalse(WsdlArchive.isZip(new byte[0]));
    }

    @Test
    public void tooManyFilesAreRefused() throws Exception {
        final Map<String, String> files = new LinkedHashMap<>();
        for (int index = 0; index <= WsdlArchive.MAX_FILES; index++) {
            files.put("f" + index + ".xsd", "<a/>");
        }
        Assertions.assertTrue(Assertions.assertThrows(WsdlArchive.Refused.class, () -> WsdlArchive.read(zip(files)))
                .getMessage().contains("more than " + WsdlArchive.MAX_FILES));
    }

}
