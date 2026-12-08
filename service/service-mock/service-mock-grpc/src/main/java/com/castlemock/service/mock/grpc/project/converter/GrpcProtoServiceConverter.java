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

import com.castlemock.model.mock.grpc.domain.GrpcProtoService;
import com.castlemock.model.mock.grpc.domain.GrpcProtoFileType;
import com.castlemock.service.core.manager.FileManager;
import com.castlemock.service.core.utility.DocumentUtility;
import com.castlemock.service.core.utility.UrlUtility;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class GrpcProtoServiceConverter {

    private static final String WSDL_NAMESPACE = "http://schemas.xmlgrpc.org/wsdl/";
    private static final String IMPORT_NAMESPACE = "import";
    private static final String LOCATION_NAMESPACE = "location";
    private static final Logger LOGGER = LoggerFactory.getLogger(GrpcProtoServiceConverter.class);

    @Autowired
    private FileManager fileManager;

    public Set<GrpcProtoServiceConverterResult> getGrpcProtoServices(final List<File> files,
                                                     final String projectId,
                                       final boolean generateResponse){
        final Map<String, WSDLDocument> documents = this.getDocuments(files, GrpcProtoFileType.WSDL);
        return getResults(mainAndImported(documents), projectId, generateResponse);
    }

    public Set<GrpcProtoServiceConverterResult> getGrpcProtoServices(final String location,
                                                     final String projectId,
                                                     final boolean generateResponse,
                                                     final boolean loadExternal){
        try {
            final List<File> files = this.fileManager.uploadFiles(location);
            final Map<String, WSDLDocument> documents = this.getDocuments(files, GrpcProtoFileType.WSDL);
            final Map<String, WSDLDocument> allDocuments = new HashMap<>(documents);

            if(loadExternal){
                documents.values()
                        .forEach(document -> loadExternal(location, document, allDocuments));
            }

            return getResults(allDocuments, projectId, generateResponse);
        } catch (Exception e){
            throw new RuntimeException(e.getMessage(), e);
        }
    }

    /**
     * Several WSDL files that were uploaded together: the ones with a service are the WSDL of the
     * project, the others are files that it imports. When no file has a service, all stay as they are.
     */
    private static Map<String, WSDLDocument> mainAndImported(final Map<String, WSDLDocument> documents){
        if(documents.size() < 2){
            return documents;
        }
        final Map<String, WSDLDocument> sorted = new HashMap<>();
        boolean main = false;
        for(Map.Entry<String, WSDLDocument> entry : documents.entrySet()){
            final boolean service = !DocumentUtility.getElements(entry.getValue().getDocument(), WSDL_NAMESPACE, "service").isEmpty();
            main = main || service;
            sorted.put(entry.getKey(), service ? entry.getValue() : WSDLDocument.builder()
                    .document(entry.getValue().getDocument())
                    .definition(GrpcProtoFileType.WSDL_IMPORT)
                    .build());
        }
        return main ? sorted : documents;
    }

    private Set<GrpcProtoServiceConverterResult> getResults(final Map<String, WSDLDocument> documents,
                                                    final String projectId,
                                                    final boolean generateResponse){
        try {
            return documents.entrySet().stream()
                    .map(documentEntry -> {
                        final String name = documentEntry.getKey();
                        final WSDLDocument wsdlDocument = documentEntry.getValue();
                        final Document document = wsdlDocument.getDocument();
                        final Set<GrpcProtoService> protoServices = DocumentConverter.toGrpcParts(document, projectId, generateResponse);

                        final String content = DocumentUtility.toString(document);
                        return GrpcProtoServiceConverterResult.builder()
                                .name(name)
                                .protoServices(protoServices)
                                .definition(content)
                                .resourceType(wsdlDocument.getResourceType())
                                .build();
                    })
                    .collect(Collectors.toSet());
        }catch (Exception exception) {
            LOGGER.error("Unable to parse WSDL: " + exception.getMessage(), exception);
            throw exception;
        }
    }

    private Map<String, WSDLDocument> getDocuments(final List<File> files,
                                                   final GrpcProtoFileType resourceType){
        try {
            final DocumentBuilderFactory documentBuilderFactory = DocumentBuilderFactory.newInstance();
            documentBuilderFactory.setValidating(false);
            documentBuilderFactory.setNamespaceAware(true);

            final Map<String, WSDLDocument> documents = new HashMap<>();
            final DocumentBuilder documentBuilder = documentBuilderFactory.newDocumentBuilder();

            for(File file : files){
                final Document document = documentBuilder.parse(file);
                document.getDocumentElement().normalize();
                documents.put(file.getName(), WSDLDocument.builder()
                        .document(document)
                        .definition(resourceType)
                        .build());
            }

            return documents;
        }catch (Exception e){
            throw new RuntimeException(e.getMessage(), e);
        }
    }

    private void loadExternal(final String url,
                              final WSDLDocument wsdlDocument,
                              final Map<String, WSDLDocument> documents){
        try {
            final Set<String> externalPaths = this.getImports(url, wsdlDocument);
            for(String externalPath : externalPaths){
                final List<File> files = fileManager.uploadFiles(externalPath);
                final Map<String, WSDLDocument> externalDocuments =
                        this.getDocuments(files, GrpcProtoFileType.WSDL_IMPORT);
                documents.putAll(externalDocuments);

                for(WSDLDocument externalWsdlDocument : externalDocuments.values()){
                    loadExternal(externalPath, externalWsdlDocument, documents);
                }
            }
        } catch (Exception e){
            throw new RuntimeException(e.getMessage(), e);
        }
    }

    private Set<String> getImports(final String url,
                                     final WSDLDocument wsdlDocument){
        final Document document = wsdlDocument.getDocument();
        final List<Element> importElements = DocumentUtility.getElements(document, WSDL_NAMESPACE, IMPORT_NAMESPACE);

        return importElements.stream()
                .map(importElement -> DocumentUtility.getAttribute(importElement, LOCATION_NAMESPACE))
                .flatMap(Optional::stream)
                .map(location -> UrlUtility.getPath(url, location))
                .flatMap(Optional::stream)
                .collect(Collectors.toSet());
    }

}
