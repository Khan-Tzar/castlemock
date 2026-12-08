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

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

class ProtoSchemaTest {

    private static final String TYPES = """
            syntax = "proto3";
            package common;
            message Money { string currency = 1; int64 units = 2; }
            enum State { STATE_UNKNOWN = 0; OPEN = 1; BLOCKED = 2; }
            """;

    private static final String ORDER = """
            syntax = "proto3";
            package shop.v1;
            import "common/types.proto";
            import "google/protobuf/timestamp.proto";
            service Orders {
              rpc Get (GetOrderRequest) returns (Order);
              rpc Watch (GetOrderRequest) returns (stream Order);
              rpc Send (stream Order) returns (GetOrderRequest);
            }
            message GetOrderRequest { string order_id = 1; repeated string tags = 2; }
            message Order {
              string order_id = 1; common.Money total = 2; common.State state = 3;
              google.protobuf.Timestamp created = 4; map<string, string> labels = 5;
              oneof extra { string note = 6; int32 code = 7; }
              message Line { string sku = 1; int32 qty = 2; }
              repeated Line lines = 8;
            }
            """;

    private static ProtoSchema schema() {
        return ProtoSchema.read(Map.of("order.proto", ORDER, "common/types.proto", TYPES));
    }

    @Test
    void theMethodsOfTheServicesAreRead() {
        final List<ProtoSchema.Method> methods = schema().getMethods();
        Assertions.assertEquals(List.of("shop.v1.Orders/Get", "shop.v1.Orders/Watch", "shop.v1.Orders/Send"),
                methods.stream().map(ProtoSchema.Method::fullName).toList());
        final ProtoSchema.Method get = methods.get(0);
        Assertions.assertEquals("shop.v1.GetOrderRequest", get.inputType());
        Assertions.assertEquals("shop.v1.Order", get.outputType());
        Assertions.assertFalse(get.serverStreaming());
        Assertions.assertTrue(methods.get(1).serverStreaming());
        Assertions.assertTrue(methods.get(2).clientStreaming());
        Assertions.assertTrue(schema().getMethod("shop.v1.Orders/Nope").isEmpty());
    }

    @Test
    void anAnswerInJsonBecomesAMessageAndBack() {
        final ProtoSchema schema = schema();
        final String json = "{\"orderId\":\"A-7\",\"total\":{\"currency\":\"EUR\",\"units\":\"42\"},\"state\":\"BLOCKED\","
                + "\"created\":\"2026-12-08T10:00:00Z\",\"labels\":{\"a\":\"b\"},\"note\":\"здравей\","
                + "\"lines\":[{\"sku\":\"x\",\"qty\":2}]}";
        final byte[] message = schema.responseToMessage("shop.v1.Orders/Get", json);
        final String back = schema.responseToJson("shop.v1.Orders/Get", message).replaceAll("\\s", "");
        Assertions.assertEquals(json, back);
        // the names of the .proto file are taken as well
        Assertions.assertArrayEquals(schema.responseToMessage("shop.v1.Orders/Get", "{\"orderId\":\"1\"}"),
                schema.responseToMessage("shop.v1.Orders/Get", "{\"order_id\":\"1\"}"));
    }

    @Test
    void aRequestIsShownAsJson() {
        final ProtoSchema schema = schema();
        final byte[] request = schema.requestToMessage("shop.v1.Orders/Get", "{\"orderId\":\"A\",\"tags\":[\"x\",\"y\"]}");
        Assertions.assertEquals("{\"orderId\":\"A\",\"tags\":[\"x\",\"y\"]}",
                schema.requestToJson("shop.v1.Orders/Get", request).replaceAll("\\s", ""));
        Assertions.assertEquals("{}", schema.requestToJson("shop.v1.Orders/Get", new byte[0]).replaceAll("\\s", ""));
    }

    @Test
    void aTextThatDoesNotFitTheTypeIsRefusedWithAReason() {
        final ProtoSchema schema = schema();
        final ProtoException unknown = Assertions.assertThrows(ProtoException.class,
                () -> schema.responseToMessage("shop.v1.Orders/Get", "{\"nothing\":1}"));
        Assertions.assertTrue(unknown.getMessage().contains("shop.v1.Order"), unknown.getMessage());
        Assertions.assertTrue(unknown.getMessage().contains("nothing"), unknown.getMessage());
        Assertions.assertThrows(ProtoException.class, () -> schema.responseToMessage("shop.v1.Orders/Get", "<x/>"));
        Assertions.assertThrows(ProtoException.class, () -> schema.responseToMessage("shop.v1.Orders/Nope", "{}"));
    }

    @Test
    void anEmptyAnswerNamesTheFields() {
        final String empty = schema().emptyResponse("shop.v1.Orders/Get");
        Assertions.assertTrue(empty.contains("\"orderId\": \"\""), empty);
        Assertions.assertTrue(empty.contains("\"state\": \"STATE_UNKNOWN\""), empty);
        Assertions.assertTrue(empty.contains("\"lines\": []"), empty);
    }

    @Test
    void filesThatCannotBeReadAreRefusedWithAReason() {
        final ProtoException missing = Assertions.assertThrows(ProtoException.class,
                () -> ProtoSchema.read(Map.of("order.proto", ORDER)));
        Assertions.assertTrue(missing.getMessage().contains("common/types.proto"), missing.getMessage());
        Assertions.assertFalse(missing.getMessage().contains("/proto/"), missing.getMessage());
        Assertions.assertThrows(ProtoException.class, () -> ProtoSchema.read(Map.of("a.proto", "this is not proto")));
        Assertions.assertThrows(ProtoException.class, () -> ProtoSchema.read(Map.of()));
    }

    @Test
    void aFileIsNamedByItsPathInsideTheFolder() {
        Assertions.assertEquals("shop/v1/order.proto", ProtoSchema.path(" .\\shop\\v1\\order.proto "));
        for (String bad : List.of("", "/etc/order.proto", "../order.proto", "a/../../b.proto", "C:/a.proto", "a//b.proto", "order.txt")) {
            Assertions.assertThrows(ProtoException.class, () -> ProtoSchema.path(bad), bad);
        }
    }
}
