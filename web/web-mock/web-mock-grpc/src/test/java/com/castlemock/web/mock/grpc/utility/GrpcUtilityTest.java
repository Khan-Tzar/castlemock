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

package com.castlemock.web.mock.grpc.utility;

import com.castlemock.model.mock.grpc.domain.GrpcMethodIdentifier;
import com.castlemock.service.mock.grpc.utility.GrpcUtility;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

/**
 * @author Karl Dahlgren
 * @since 1.35
 */
public class GrpcUtilityTest {

    @Test
    public void testExtractGrpcRequestName(){
        final String requestBody =
                """
                        <?xml version="1.0"?>
                        <grpc:Envelope
                        xmlns:grpc="http://www.w3.org/2003/05/grpc-envelope/"
                        grpc:encodingStyle="http://www.w3.org/2003/05/grpc-encoding">
                        <grpc:Body>
                          <m:GetPrice xmlns:m="http://www.w3schools.com/prices">
                            <m:Item>Apples</m:Item>
                          </m:GetPrice>
                        </grpc:Body>
                        </grpc:Envelope>\s""";

        final GrpcMethodIdentifier methodIdentifier = GrpcUtility.extractGrpcRequestName(requestBody);
        Assertions.assertEquals("GetPrice", methodIdentifier.getName());
        Assertions.assertEquals("http://www.w3schools.com/prices", methodIdentifier.getNamespace().orElse(null));
    }

    @Test
    public void testExtractGrpcRequestNameWithoutNamespaces(){
        final String requestBody =
                """
                        <?xml version="1.0"?>
                        <grpc:Envelope
                        xmlns:grpc="http://www.w3.org/2003/05/grpc-envelope/">
                        <grpc:Body>
                          <GetPrice xmlns="http://www.w3schools.com/prices">
                            <Item>Apples</Item>
                          </GetPrice>
                        </grpc:Body>
                        </grpc:Envelope>\s""";

        final GrpcMethodIdentifier methodIdentifier = GrpcUtility.extractGrpcRequestName(requestBody);
        Assertions.assertEquals("GetPrice", methodIdentifier.getName());
        Assertions.assertEquals("http://www.w3schools.com/prices", methodIdentifier.getNamespace().orElse(null));
    }

    @Test
    public void testExtractGrpcRequestNameWithHref(){
        final String requestBody =
                """
                        <grpcenv:Envelope xmlns:grpcenv="http://schemas.xmlgrpc.org/grpc/envelope/">
                        \t<grpc:Body grpc:encodingStyle="http://schemas.xmlgrpc.org/grpc/encoding/" xmlns:grpc="http://schemas.xmlgrpc.org/grpc/envelope/" xmlns:grpcenc="http://schemas.xmlgrpc.org/grpc/encoding/" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance">
                        \t\t<ns3:GetPrice xmlns:ns3="http://www.w3schools.com/prices">
                        \t\t\t<in href="#id1"/>
                        \t\t</ns3:GetPrice>
                        \t\t<ns3:GetPriceIn id="id1" xmlns:ns3="http://www.w3schools.com/prices" xsi:type="ns3:GetPriceIn">
                        \t\t</ns3:GetPriceIn>
                        \t</grpc:Body>
                        </grpcenv:Envelope>""";

        final GrpcMethodIdentifier methodIdentifier = GrpcUtility.extractGrpcRequestName(requestBody);
        Assertions.assertEquals("GetPrice", methodIdentifier.getName());
        Assertions.assertEquals("http://www.w3schools.com/prices", methodIdentifier.getNamespace().orElse(null));
    }

    @Test
    public void testExtractGrpcRequestNameNamespacesInElement(){
        final String requestBody =
                """
                        <?xml version="1.0"?>
                        <grpc:Envelope
                        xmlns:grpc="http://www.w3.org/2003/05/grpc-envelope/">
                        <grpc:Body>
                          <GetPrice>
                            <Item>Apples</Item>
                          </GetPrice>
                        </grpc:Body>
                        </grpc:Envelope>\s""";

        final GrpcMethodIdentifier methodIdentifier = GrpcUtility.extractGrpcRequestName(requestBody);
        Assertions.assertEquals("GetPrice", methodIdentifier.getName());
        Assertions.assertNull(methodIdentifier.getNamespace().orElse(null));
    }

    @Test
    public void testExtractGrpcSameNamespaceAndName(){
        final String requestBody =
                """
                        <?xml version="1.0"?>
                        <grpc:Envelope
                        xmlns:grpc="http://www.w3.org/2003/05/grpc-envelope/"
                        grpc:encodingStyle="http://www.w3.org/2003/05/grpc-encoding">
                        <grpc:Body>
                          <GetPrice xmlns:GetPrice="http://www.w3schools.com/prices">
                            <m:Item>Apples</m:Item>
                          </GetPrice>
                        </grpc:Body>
                        </grpc:Envelope>\s""";

        final GrpcMethodIdentifier methodIdentifier = GrpcUtility.extractGrpcRequestName(requestBody);
        Assertions.assertEquals("GetPrice", methodIdentifier.getName());
        Assertions.assertNull(methodIdentifier.getNamespace().orElse(null));
    }

    @Test
    public void testExtractGrpcRequestNameWithoutBodyNamespace(){
        final String requestBody =
                """
                        <?xml version="1.0"?>
                        <grpc:Envelope
                        xmlns:grpc="http://www.w3.org/2003/05/grpc-envelope/">
                        <Body>
                          <GetPrice>
                            <Item>Apples</Item>
                          </GetPrice>
                        </Body>
                        </grpc:Envelope>\s""";

        final GrpcMethodIdentifier methodIdentifier = GrpcUtility.extractGrpcRequestName(requestBody);
        Assertions.assertEquals("GetPrice", methodIdentifier.getName());
        Assertions.assertNull(methodIdentifier.getNamespace().orElse(null));
    }

    @Test
    public void testExtractGrpcRequestNameWithBodyNamespace(){
        final String requestBody =
                """
                        <?xml version="1.0"?>
                        <grpcenv:Envelope
                        xmlns:grpcenv="http://schemas.xmlgrpc.org/grpc/envelope/">
                        <grpc:Body xmlns:grpc="http://schemas.xmlgrpc.org/grpc/envelope/">
                          <GetPrice>
                            <Item>Apples</Item>
                          </GetPrice>
                        </grpc:Body>
                        </grpcenv:Envelope>\s""";

        final GrpcMethodIdentifier methodIdentifier = GrpcUtility.extractGrpcRequestName(requestBody);
        Assertions.assertEquals("GetPrice", methodIdentifier.getName());
        Assertions.assertNull(methodIdentifier.getNamespace().orElse(null));
    }

    @Test
    public void testExtractGrpcRequestNameWithoutGrpcNamespaces(){
        final String requestBody =
                """
                        <?xml version="1.0"?>
                        <Envelope>
                        <Body>
                          <GetPrice>
                            <Item>Apples</Item>
                          </GetPrice>
                        </Body>
                        </Envelope>\s""";

        final GrpcMethodIdentifier methodIdentifier = GrpcUtility.extractGrpcRequestName(requestBody);
        Assertions.assertEquals("GetPrice", methodIdentifier.getName());
        Assertions.assertNull(methodIdentifier.getNamespace().orElse(null));
    }

    @Test
    public void testExtractGrpcRequestNameInvalidRequestBody(){
        Assertions.assertThrows(IllegalStateException.class, () -> GrpcUtility.extractGrpcRequestName(""));
    }

}
