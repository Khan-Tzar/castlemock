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

package com.castlemock.service.mock.grpc.project.converter;

import com.castlemock.model.core.http.HttpMethod;
import com.castlemock.model.mock.grpc.domain.GrpcMethod;
import com.castlemock.model.mock.grpc.domain.GrpcMethodIdentifier;
import com.castlemock.model.mock.grpc.domain.GrpcMethodStatus;
import com.castlemock.model.mock.grpc.domain.GrpcProtoService;
import com.castlemock.model.mock.grpc.domain.GrpcProtoFileType;
import com.castlemock.model.mock.grpc.domain.GrpcResponseStrategy;
import com.castlemock.model.mock.grpc.domain.GrpcVersion;
import com.castlemock.service.core.manager.FileManager;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;

import java.io.File;
import java.net.URISyntaxException;
import java.net.URL;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class GrpcProtoServiceConverterTest {

    @InjectMocks
    private GrpcProtoServiceConverter grpcProtoServiceConverter;

    @Mock
    private FileManager fileManager;

    @BeforeEach
    public void initiateTest() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    public void testGetGrpcProtoServicesFiles() {
        try {
            final List<File> files = this.loadFile("ServiceExample1.wsdl");
            final Set<GrpcProtoServiceConverterResult> results = grpcProtoServiceConverter.getGrpcProtoServices(files, UUID.randomUUID().toString(), true);

            Assertions.assertEquals(1, results.size());

            GrpcProtoServiceConverterResult result = results.stream().filter(tmpResult -> tmpResult
                    .getName().equals("ServiceExample1.wsdl"))
                    .findFirst()
                    .orElse(null);

            Assertions.assertNotNull(result);
            Assertions.assertEquals(GrpcProtoFileType.WSDL, result.getResourceType());
            final Set<GrpcProtoService> grpcProtoServices = result.getProtoServices();

            final GrpcProtoService grpcProtoService = grpcProtoServices.stream().findFirst().orElse(null);

            Assertions.assertNotNull(grpcProtoService);
            this.verify(grpcProtoService, "ServiceExample1", GrpcVersion.GRPC11);
        } catch (Exception e) {
            Assertions.fail(e.getMessage());
        }
    }

    @Test
    public void testGetGrpcProtoServicesLink() {
        try {
            final String wsdlLocation = "http://castlemock.com/ServiceExample1.wsdl";
            final List<File> files = this.loadFile("ServiceExample1.wsdl");

            Mockito.when(fileManager.uploadFiles(wsdlLocation)).thenReturn(files);

            final Set<GrpcProtoServiceConverterResult> results = grpcProtoServiceConverter.getGrpcProtoServices(wsdlLocation, UUID.randomUUID().toString(), true, false);

            Assertions.assertEquals(1, results.size());

            GrpcProtoServiceConverterResult result = results.stream().filter(tmpResult -> tmpResult
                    .getName().equals("ServiceExample1.wsdl"))
                    .findFirst()
                    .orElse(null);

            Assertions.assertNotNull(result);
            Assertions.assertEquals(GrpcProtoFileType.WSDL, result.getResourceType());
            final Set<GrpcProtoService> grpcProtoServices = result.getProtoServices();

            final GrpcProtoService grpcProtoService = grpcProtoServices.stream().findFirst().orElse(null);
            Assertions.assertNotNull(grpcProtoService);
            this.verify(grpcProtoService, "ServiceExample1", GrpcVersion.GRPC11);

            Mockito.verify(this.fileManager, Mockito.times(1)).uploadFiles(wsdlLocation);

        } catch (Exception e) {
            Assertions.fail(e.getMessage());
        }
    }

    @Test
    public void testGetGrpcProtoServicesLinkImportExternal() {
        try {
            final String wsdlLocation = "http://castlemock.com/ServiceExample1.wsdl";
            final String externalWsdlLocation2 = "http://castlemock.com/ServiceExample2.wsdl";
            final String externalWsdlLocation3 = "http://castlemock.com/ServiceExample3.wsdl";

            final List<File> files = this.loadFile("ServiceExample1.wsdl");
            final List<File> externalFiles2 = this.loadFile("ServiceExample2.wsdl");
            final List<File> externalFiles3 = this.loadFile("ServiceExample3.wsdl");

            Mockito.when(fileManager.uploadFiles(Mockito.eq(wsdlLocation))).thenReturn(files);
            Mockito.when(fileManager.uploadFiles(Mockito.eq(externalWsdlLocation2))).thenReturn(externalFiles2);
            Mockito.when(fileManager.uploadFiles(Mockito.eq(externalWsdlLocation3))).thenReturn(externalFiles3);

            // External files

            final Set<GrpcProtoServiceConverterResult> results = grpcProtoServiceConverter.getGrpcProtoServices(wsdlLocation, UUID.randomUUID().toString(), true, true);

            Assertions.assertEquals(3, results.size());

            GrpcProtoServiceConverterResult result1 = results.stream()
                    .filter(result -> result.getName().equals("ServiceExample1.wsdl"))
                    .findFirst()
                    .orElse(null);

            GrpcProtoServiceConverterResult result2 = results.stream()
                    .filter(result -> result.getName().equals("ServiceExample2.wsdl"))
                    .findFirst()
                    .orElse(null);

            GrpcProtoServiceConverterResult result3 = results.stream()
                    .filter(result -> result.getName().equals("ServiceExample3.wsdl"))
                    .findFirst()
                    .orElse(null);

            Assertions.assertNotNull(result1);
            Assertions.assertNotNull(result2);
            Assertions.assertNotNull(result3);
            Assertions.assertEquals(GrpcProtoFileType.WSDL, result1.getResourceType());
            Assertions.assertEquals(GrpcProtoFileType.WSDL_IMPORT, result2.getResourceType());
            Assertions.assertEquals(GrpcProtoFileType.WSDL_IMPORT, result3.getResourceType());

            final GrpcProtoService serviceExample1 = result1
                    .getProtoServices()
                    .stream()
                    .findFirst()
                    .orElse(null);

            final GrpcProtoService serviceExample2 = result2
                    .getProtoServices()
                    .stream()
                    .findFirst()
                    .orElse(null);

            final GrpcProtoService serviceExample3 = result3
                    .getProtoServices()
                    .stream()
                    .findFirst()
                    .orElse(null);

            Assertions.assertNotNull(serviceExample1);
            Assertions.assertNotNull(serviceExample2);
            Assertions.assertNotNull(serviceExample3);

            this.verify(serviceExample1, "ServiceExample1" ,GrpcVersion.GRPC11);
            this.verify(serviceExample2, "ServiceExample2", GrpcVersion.GRPC11);
            this.verify(serviceExample3, "ServiceExample3", GrpcVersion.GRPC11);

            Mockito.verify(this.fileManager, Mockito.times(1)).uploadFiles(wsdlLocation);
            Mockito.verify(this.fileManager, Mockito.times(1)).uploadFiles(externalWsdlLocation2);
            Mockito.verify(this.fileManager, Mockito.times(1)).uploadFiles(externalWsdlLocation3);

        } catch (Exception e) {
            Assertions.fail(e.getMessage());
        }
    }

    @Test
    public void testGetGrpcProtoServicesMultipleInputParts() {
        try {
            final List<File> files = this.loadFile("ServiceExample4.wsdl");
            final Set<GrpcProtoServiceConverterResult> results = grpcProtoServiceConverter.getGrpcProtoServices(files, UUID.randomUUID().toString(), true);

            Assertions.assertEquals(1, results.size());

            GrpcProtoServiceConverterResult result = results.stream().filter(tmpResult -> tmpResult
                    .getName().equals("ServiceExample4.wsdl"))
                    .findFirst()
                    .orElse(null);

            Assertions.assertNotNull(result);
            Assertions.assertEquals(GrpcProtoFileType.WSDL, result.getResourceType());
            final Set<GrpcProtoService> grpcProtoServices = result.getProtoServices();

            final GrpcProtoService grpcProtoService = grpcProtoServices.stream().findFirst().orElse(null);
            this.verify(grpcProtoService, "ServiceExample4", GrpcVersion.GRPC11);
        } catch (Exception e) {
            Assertions.fail(e.getMessage());
        }
    }

    @Test
    public void testGetGrpcProtoServicesWithoutBodyParts() {
        try {
            final List<File> files = this.loadFile("ServiceExample5.wsdl");
            final Set<GrpcProtoServiceConverterResult> results = grpcProtoServiceConverter.getGrpcProtoServices(files, UUID.randomUUID().toString(), true);

            Assertions.assertEquals(1, results.size());

            GrpcProtoServiceConverterResult result = results.stream().filter(tmpResult -> tmpResult
                    .getName().equals("ServiceExample5.wsdl"))
                    .findFirst()
                    .orElse(null);

            Assertions.assertNotNull(result);
            Assertions.assertEquals(GrpcProtoFileType.WSDL, result.getResourceType());
            final Set<GrpcProtoService> grpcProtoServices = result.getProtoServices();

            final GrpcProtoService grpcProtoService = grpcProtoServices.stream().findFirst().orElse(null);
            this.verify(grpcProtoService, "ServiceExample5", GrpcVersion.GRPC11);
        } catch (Exception e) {
            Assertions.fail(e.getMessage());
        }
    }

    @Test
    public void testGetGrpcProtoServicesGrpc12() {
        try {
            final List<File> files = this.loadFile("ServiceExampleGrpc12.wsdl");
            final Set<GrpcProtoServiceConverterResult> results = grpcProtoServiceConverter.getGrpcProtoServices(files, UUID.randomUUID().toString(), true);

            Assertions.assertEquals(1, results.size());

            GrpcProtoServiceConverterResult result = results.stream().filter(tmpResult -> tmpResult
                    .getName().equals("ServiceExampleGrpc12.wsdl"))
                    .findFirst()
                    .orElse(null);
            Assertions.assertNotNull(result);
            Assertions.assertEquals(GrpcProtoFileType.WSDL, result.getResourceType());
            final Set<GrpcProtoService> grpcProtoServices = result.getProtoServices();

            final GrpcProtoService grpcProtoService = grpcProtoServices.stream().findFirst().orElse(null);
            this.verify(grpcProtoService, "ServiceExampleGrpc12", GrpcVersion.GRPC12);
        } catch (Exception e) {
            Assertions.fail(e.getMessage());
        }
    }

    @Test
    public void testGetGrpcProtoServices() {
        try {
            final List<File> files = this.loadFile("wsdl.wsdl");
            final Set<GrpcProtoServiceConverterResult> results = grpcProtoServiceConverter.getGrpcProtoServices(files, UUID.randomUUID().toString(), true);

            Assertions.assertEquals(1, results.size());

            GrpcProtoServiceConverterResult result = results.stream().filter(tmpResult -> tmpResult
                    .getName().equals("wsdl.wsdl"))
                    .findFirst()
                    .orElse(null);

            Assertions.assertNotNull(result);
            Assertions.assertEquals(GrpcProtoFileType.WSDL, result.getResourceType());
            final Set<GrpcProtoService> grpcProtoServices = result.getProtoServices();

            final GrpcProtoService grpcProtoService = grpcProtoServices.stream().findFirst().orElse(null);
            //this.verify(grpcProtoService, "ServiceExampleGrpc12", GrpcVersion.GRPC12);
        } catch (Exception e) {
            Assertions.fail(e.getMessage());
        }
    }

    @Test
    public void testGetMethodIdentifier() throws URISyntaxException {
        final List<File> files = this.loadFile("ServiceExample7.wsdl");
        final Set<GrpcProtoServiceConverterResult> results = grpcProtoServiceConverter.getGrpcProtoServices(files, UUID.randomUUID().toString(), true);

        Assertions.assertEquals(1, results.size());

        GrpcProtoServiceConverterResult result = results.stream().filter(tmpResult -> tmpResult
                .getName().equals("ServiceExample7.wsdl"))
                .findFirst()
                .orElse(null);

        Assertions.assertNotNull(result);
        Assertions.assertEquals(GrpcProtoFileType.WSDL, result.getResourceType());
        final Set<GrpcProtoService> grpcProtoServices = result.getProtoServices();
        final GrpcProtoService grpcProtoService = grpcProtoServices.stream().findFirst().orElse(null);

        Assertions.assertNotNull(grpcProtoService);
        Assertions.assertEquals("ServiceExample7.Endpoint", grpcProtoService.getName());
        Assertions.assertEquals("ServiceExample7.Endpoint", grpcProtoService.getUri());
        Assertions.assertEquals(1, grpcProtoService.getMethods().size());

        GrpcMethod grpcMethod = grpcProtoService.getMethods().getFirst();

        Assertions.assertEquals("ServiceExample7", grpcMethod.getName());
        Assertions.assertEquals(GrpcResponseStrategy.RANDOM, grpcMethod.getResponseStrategy());
        Assertions.assertEquals(GrpcMethodStatus.MOCKED, grpcMethod.getStatus());
        Assertions.assertEquals(GrpcVersion.GRPC11, grpcMethod.getGrpcVersion());
        Assertions.assertEquals(HttpMethod.POST, grpcMethod.getHttpMethod());

        GrpcMethodIdentifier methodIdentifier = grpcMethod.getMethodIdentifier();

        Assertions.assertNotNull(methodIdentifier);
        Assertions.assertEquals("Request", methodIdentifier.getName());
        Assertions.assertNull(methodIdentifier.getNamespace().orElse(null));
    }
    
    private void verify(final GrpcProtoService grpcProtoService,
                        final String name,
                        final GrpcVersion grpcVersion){
        Assertions.assertNotNull(grpcProtoService);
        Assertions.assertEquals(name + ".Endpoint", grpcProtoService.getName());
        Assertions.assertEquals(name + ".Endpoint", grpcProtoService.getUri());
        Assertions.assertEquals(1, grpcProtoService.getMethods().size());

        GrpcMethod grpcMethod = grpcProtoService.getMethods().getFirst();

        Assertions.assertEquals(name, grpcMethod.getName());
        Assertions.assertEquals(GrpcResponseStrategy.RANDOM, grpcMethod.getResponseStrategy());
        Assertions.assertEquals(GrpcMethodStatus.MOCKED, grpcMethod.getStatus());
        Assertions.assertEquals(grpcVersion, grpcMethod.getGrpcVersion());
        Assertions.assertEquals(HttpMethod.POST, grpcMethod.getHttpMethod());

        GrpcMethodIdentifier methodIdentifier = grpcMethod.getMethodIdentifier();

        Assertions.assertNotNull(methodIdentifier);
        Assertions.assertEquals("Request", methodIdentifier.getName());
        Assertions.assertEquals("http://Services/ServiceExample/ServiceExample/1/Schema",
                methodIdentifier.getNamespace().orElse(null));
    }

    private List<File> loadFile(final String location) throws URISyntaxException {
        final URL resourceUrl = GrpcProtoServiceConverterTest.class.getResource(location);
        final File file;
        if (resourceUrl != null) {
            file = new File(resourceUrl.toURI());
            return List.of(file);
        }
        return Collections.emptyList();
    }


}
