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

import java.util.List;
import java.util.Map;

class GrpcDefinitionTest {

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

    static GrpcDefinition definition() {
        return GrpcDefinition.of(List.of(new GrpcDefinition.Source("order.proto", ORDER),
                new GrpcDefinition.Source("common/types.proto", TYPES)));
    }

    @Test
    void filesThatAreReadCanBeUsed() {
        final GrpcDefinition definition = definition();
        Assertions.assertTrue(definition.usable());
        Assertions.assertNull(definition.reason());
        Assertions.assertEquals(List.of("common/types.proto", "order.proto"), definition.files());
        Assertions.assertTrue(definition.schema().isPresent());
    }

    @Test
    void filesThatCannotBeReadSayWhy() {
        final GrpcDefinition none = GrpcDefinition.of(List.of());
        Assertions.assertFalse(none.usable());
        Assertions.assertTrue(none.reason().contains("no .proto file"));

        final GrpcDefinition broken = GrpcDefinition.of(List.of(new GrpcDefinition.Source("order.proto", ORDER)));
        Assertions.assertFalse(broken.usable());
        Assertions.assertTrue(broken.reason().contains("common/types.proto"), broken.reason());
        Assertions.assertTrue(broken.schema().isEmpty());
        // Nothing to check against: nothing is reported
        Assertions.assertEquals(List.of(), broken.response("shop.v1.Orders/Get", "{\"nothing\":1}"));
    }

    @Test
    void theBodyOfAMockResponseIsCheckedAgainstTheTypeOfTheAnswer() {
        final GrpcDefinition definition = definition();
        Assertions.assertEquals(List.of(), definition.response("shop.v1.Orders/Get", "{\"orderId\":\"1\",\"total\":{\"currency\":\"EUR\"}}"));
        Assertions.assertEquals(List.of(), definition.response("shop.v1.Orders/Get", ""));
        final List<String> problems = definition.response("shop.v1.Orders/Get", "{\"nothing\":1}");
        Assertions.assertEquals(1, problems.size());
        Assertions.assertTrue(problems.get(0).contains("nothing"), problems.get(0));
    }

    @Test
    void aListIsOneMessagePerElementForAMethodThatAnswersWithAStream() {
        final GrpcDefinition definition = definition();
        Assertions.assertEquals(3, GrpcBodies.messages(definition.schema().get(), "shop.v1.Orders/Watch",
                "[{\"orderId\":\"1\"},{\"orderId\":\"2\"},{}]").size());
        Assertions.assertEquals(0, GrpcBodies.messages(definition.schema().get(), "shop.v1.Orders/Watch", "[]").size());
        // One answer is a stream of one message
        Assertions.assertEquals(1, GrpcBodies.messages(definition.schema().get(), "shop.v1.Orders/Watch", "{\"orderId\":\"1\"}").size());
        final List<String> problems = definition.response("shop.v1.Orders/Watch", "[{\"orderId\":\"1\"},{\"nothing\":2}]");
        Assertions.assertTrue(problems.get(0).startsWith("Answer 2 of the list"), problems.get(0));
        // A list is not an answer of a method with one answer
        Assertions.assertFalse(definition.response("shop.v1.Orders/Get", "[{\"orderId\":\"1\"}]").isEmpty());
    }

    @Test
    void whatChangedInAMethodIsSaid() {
        final Map<String, GrpcDefinitionDifference.Described> before = GrpcDefinitionDifference.methods(List.of(
                new GrpcDefinition.Source("order.proto", ORDER), new GrpcDefinition.Source("common/types.proto", TYPES)));
        final Map<String, GrpcDefinitionDifference.Described> after = GrpcDefinitionDifference.methods(List.of(
                new GrpcDefinition.Source("order.proto", ORDER
                        .replace("rpc Get (GetOrderRequest) returns (Order);", "rpc Get (GetOrderRequest) returns (stream common.Money);")
                        .replace("rpc Send (stream Order) returns (GetOrderRequest);", "rpc Find (Order) returns (Order);")),
                new GrpcDefinition.Source("common/types.proto", TYPES)));
        Assertions.assertEquals("shop.v1.Orders/Get", GrpcDefinitionDifference.key("shop.v1.Orders", "Get"));
        Assertions.assertTrue(before.containsKey("shop.v1.Orders/Send"));
        Assertions.assertFalse(after.containsKey("shop.v1.Orders/Send"));
        Assertions.assertTrue(after.containsKey("shop.v1.Orders/Find"));
        Assertions.assertEquals(List.of(), GrpcDefinitionDifference.changes(before.get("shop.v1.Orders/Watch"), after.get("shop.v1.Orders/Watch")));
        final List<String> changes = GrpcDefinitionDifference.changes(before.get("shop.v1.Orders/Get"), after.get("shop.v1.Orders/Get"));
        Assertions.assertEquals(List.of("The answer was shop.v1.Order and is common.Money", "The answer is now a stream"), changes);
    }
}
