<p align="center"><img src="https://raw.githubusercontent.com/Khan-Tzar/castlemock/master/web/web-frontend/src/images/logo.png"></div></p>

<h1 align="center"> Castle Mock: <br/>Mock RESTful APIs and SOAP web services</h1>

> [!NOTE]
> This repository is an independent continuation of Castle Mock. The [original project](https://github.com/castlemock/castlemock) was archived by its authors in July 2025 and its images on Docker Hub are no longer available.
> Development and container images continue here; see [DEPRECATION](DEPRECATION.md) for the background. This continuation is not affiliated with the original authors.

<p align="center">
    <a href="LICENSE"><img src="https://img.shields.io/badge/license-Apache%202-blue.svg"></a>
    <img src="https://img.shields.io/badge/status-maintained-brightgreen">
    <a href="https://github.com/Khan-Tzar/castlemock/pkgs/container/castlemock"><img src="https://img.shields.io/badge/image-ghcr.io-blue"></a>
</p>

**Castle Mock** is a web application that provides the functionality to mock out RESTful APIs and SOAP web services. This functionality allows client-side developers to completely mimic a server side behaviour and shape the responses themselves.

Table Of Content
----

- [About](#about)
- [What to Use Castle Mock for and When to Use It](#what-to-use-castle-mock-for-and-when-to-use-it)
- [Installation](#installation)
- [Documentation](#documentation)
- [License](#license)

## About

**Castle Mock** can create mocked services based on WSDL, WADL, Swagger and RAML definition files. The web-services defined within the files will be mocked automatically by **Castle Mock**. Once the mocks for the web-services are created, they can be configured to mock the service or forward the request to the original endpoint. The response from the forwarded requests can be recorded automatically and used to create new mocked responses.

**Castle Mock** is completely free and open source (Apache License). It is built with Java and the application itself is deployed to an Apache Tomcat server.

## What to Use Castle Mock for and When to Use It

Use **Castle Mock** to mock out RESTful APIs and SOAP web services for testing purposes for when either performing system or integration tests. It is recommended to only use **Castle Mock** on an internal network and never be used publically. **Castle Mock** is **NOT** developed or meant for anything else other than for testing purposes.

## Installation

The container image is published on the GitHub Container Registry:

    docker run -d --name castlemock -p 8080:8080 -v castlemock-data:/root/.castlemock ghcr.io/khan-tzar/castlemock:1.68

The volume keeps the projects, users and settings when the container is replaced. The war file can also be built from source (`mvn clean install`, Java 21) and deployed to Apache Tomcat 11.

Upon successful installation and deployment, **Castle Mock** can be accessed from the web browser:

    http://localhost:8080/castlemock
    
This will prompt you the login screen. When logging for the first time use the following credentials: 

    Username: admin 
    Password: admin 

It is recommended that the administrator profile gets updated with a more secure password. This is accomplish by going to the user page and choosing to update the profile.

Upon successful login, you will be able to create both SOAP and REST projects. SOAP and REST resources can either be created manually or created by importing resource descriptions, such as WSDL and WADL. All created resources can be mocked multiple times. Each resource can also be configured to have different response strategies, such as random and sequence

## Documentation

Documentation can be found in the [wiki of the original project](https://github.com/castlemock/castlemock/wiki).

## License

**Castle Mock** is **licensed** under the **[Apache License](LICENSE)**. The terms of the license are as follows:

    Apache License

    Copyright 2015 Karl Dahlgren and a number of other contributors.

    Licensed under the Apache License, Version 2.0 (the "License");
    you may not use this file except in compliance with the License.
    You may obtain a copy of the License at

       http://www.apache.org/licenses/LICENSE-2.0

    Unless required by applicable law or agreed to in writing, software
    distributed under the License is distributed on an "AS IS" BASIS,
    WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
    See the License for the specific language governing permissions and
    limitations under the License.
