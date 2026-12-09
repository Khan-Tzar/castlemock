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

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

class ProtoArchiveTest {

    static final String TYPES = """
            syntax = "proto3";
            package common;
            message Money { string currency = 1; int64 units = 2; }
            """;

    static final String ORDER = """
            syntax = "proto3";
            package shop.v1;
            import "common/types.proto";
            service Orders {
              rpc Get (GetOrderRequest) returns (Order);
              rpc Watch (GetOrderRequest) returns (stream Order);
              rpc Send (stream Order) returns (GetOrderRequest);
            }
            message GetOrderRequest { string order_id = 1; }
            message Order { string order_id = 1; common.Money total = 2; string note = 3; }
            """;

    private static ProtoArchive.Upload upload(final String name, final String text) {
        return new ProtoArchive.Upload(name, text.getBytes(StandardCharsets.UTF_8));
    }

    private static byte[] zip(final Map<String, String> files) throws IOException {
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
    void aFileThatCameWithoutItsFolderIsPutWhereTheImportExpectsIt() {
        final Map<String, String> files = ProtoArchive.read(List.of(upload("order.proto", ORDER), upload("types.proto", TYPES)));
        Assertions.assertEquals(Set.of("order.proto", "common/types.proto"), files.keySet());
        Assertions.assertTrue(GrpcDefinition.of(files.entrySet().stream()
                .map(file -> new GrpcDefinition.Source(file.getKey(), file.getValue())).toList()).usable());
    }

    @Test
    void theFoldersOfAZipAreKeptAndAFolderAroundAllFilesIsTakenAway() throws IOException {
        final Map<String, String> kept = ProtoArchive.read(List.of(new ProtoArchive.Upload("protos.zip",
                zip(Map.of("order.proto", ORDER, "common/types.proto", TYPES, "README.md", "not a proto file")))));
        Assertions.assertEquals(Set.of("order.proto", "common/types.proto"), kept.keySet());

        final Map<String, String> below = ProtoArchive.read(List.of(new ProtoArchive.Upload("protos.zip",
                zip(Map.of("api-main/proto/order.proto", ORDER, "api-main/proto/common/types.proto", TYPES)))));
        Assertions.assertEquals(Set.of("order.proto", "common/types.proto"), below.keySet());
    }

    @Test
    void aFileWithAByteOrderMarkIsRead() {
        final Map<String, String> files = ProtoArchive.read(List.of(upload("types.proto", "\uFEFF" + TYPES)));
        Assertions.assertTrue(files.get("types.proto").startsWith("syntax"));
    }

    @Test
    void whatIsNotTakenSaysWhy() {
        Assertions.assertTrue(Assertions.assertThrows(ProtoArchive.Refused.class,
                () -> ProtoArchive.read(List.of(upload("order.wsdl", "<definitions/>")))).getMessage().contains("order.wsdl"));
        Assertions.assertThrows(ProtoArchive.Refused.class, () -> ProtoArchive.read(List.of()));
        Assertions.assertThrows(ProtoArchive.Refused.class,
                () -> ProtoArchive.read(List.of(upload("a.proto", TYPES), upload("a.proto", TYPES))));
        Assertions.assertThrows(ProtoArchive.Refused.class,
                () -> ProtoArchive.read(List.of(new ProtoArchive.Upload("big.proto", new byte[ProtoArchive.MAX_FILE_BYTES + 1]))));
        Assertions.assertThrows(ProtoArchive.Refused.class,
                () -> ProtoArchive.read(List.of(new ProtoArchive.Upload("empty.zip", zip(Map.of("README.md", "nothing"))))));
    }

    @Test
    void whenItIsNotClearWhichFileAnImportMeansNothingIsMoved() {
        final Map<String, String> files = ProtoArchive.read(List.of(new ProtoArchive.Upload("protos.zip", bytes(
                Map.of("order.proto", ORDER, "a/types.proto", TYPES, "b/types.proto", TYPES.replace("common", "other"))))));
        Assertions.assertEquals(Set.of("order.proto", "a/types.proto", "b/types.proto"), files.keySet());
    }

    private static byte[] bytes(final Map<String, String> files) {
        try {
            return zip(files);
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
