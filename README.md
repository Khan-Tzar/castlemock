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
- [Login with LDAP or Active Directory](#login-with-ldap-or-active-directory)
- [Documentation](#documentation)
- [License](#license)

## About

**Castle Mock** can create mocked services based on WSDL, WADL, Swagger and RAML definition files. The web-services defined within the files will be mocked automatically by **Castle Mock**. Once the mocks for the web-services are created, they can be configured to mock the service or forward the request to the original endpoint. The response from the forwarded requests can be recorded automatically and used to create new mocked responses.

**Castle Mock** is completely free and open source (Apache License). It is built with Java and the application itself is deployed to an Apache Tomcat server.

## What to Use Castle Mock for and When to Use It

Use **Castle Mock** to mock out RESTful APIs and SOAP web services for testing purposes for when either performing system or integration tests. It is recommended to only use **Castle Mock** on an internal network and never be used publically. **Castle Mock** is **NOT** developed or meant for anything else other than for testing purposes.

## Installation

The container image is published on the GitHub Container Registry:

    docker run -d --name castlemock -p 8080:8080 -v castlemock-data:/root/.castlemock ghcr.io/khan-tzar/castlemock:1.70

The volume keeps the projects, users and settings when the container is replaced. The war file can also be built from source (`mvn clean install`, Java 21) and deployed to Apache Tomcat 11.

Upon successful installation and deployment, **Castle Mock** can be accessed from the web browser:

    http://localhost:8080/castlemock
    
This will prompt you the login screen. When logging for the first time use the following credentials: 

    Username: admin 
    Password: admin 

It is recommended that the administrator profile gets updated with a more secure password. This is accomplish by going to the user page and choosing to update the profile.

Upon successful login, you will be able to create both SOAP and REST projects. SOAP and REST resources can either be created manually or created by importing resource descriptions, such as WSDL and WADL. All created resources can be mocked multiple times. Each resource can also be configured to have different response strategies, such as random and sequence

## Login with LDAP or Active Directory

By default the users are local: they are created in **Castle Mock** and log in with a local password. The login can be handed over to an LDAP server or Active Directory. It is switched on by setting `CASTLEMOCK_LDAP_URL`; without it nothing changes.

| Environment variable | Meaning | Default |
|---|---|---|
| `CASTLEMOCK_LDAP_URL` | Address of the server, for example `ldaps://ldap.example.com:636`. Switches the LDAP login on. | not set |
| `CASTLEMOCK_LDAP_BASE` | Base DN that all searches start from, for example `dc=example,dc=com` | empty |
| `CASTLEMOCK_LDAP_BIND_DN` | Account used to search for users and groups. Without it the searches are anonymous. | not set |
| `CASTLEMOCK_LDAP_BIND_PASSWORD` | Password of that account | not set |
| `CASTLEMOCK_LDAP_USER_BASE` | Where to search for users, relative to the base DN | empty |
| `CASTLEMOCK_LDAP_USER_FILTER` | How to find a user, `{0}` is the username | `(uid={0})` |
| `CASTLEMOCK_LDAP_GROUP_BASE` | Where to search for groups, relative to the base DN | empty |
| `CASTLEMOCK_LDAP_GROUP_FILTER` | How to find the groups of a user, `{0}` is the DN of the user, `{1}` the username | `(member={0})` |
| `CASTLEMOCK_LDAP_ROLE_ADMIN` | Names (`cn`) of the groups that give the role ADMIN, separated by commas | empty |
| `CASTLEMOCK_LDAP_ROLE_MODIFIER` | Groups that give the role MODIFIER | empty |
| `CASTLEMOCK_LDAP_ROLE_READER` | Groups that give the role READER | empty |
| `CASTLEMOCK_LDAP_LOCAL_USERS` | Local users that can still log in with their local password | `admin` |

How it works:

- The user is searched with the bind account and then bound with the name and password from the login page. The password is never stored.
- The groups of the user decide the role; the highest one wins. A user who is in none of the configured groups cannot log in.
- On the first login a local user is created for the LDAP user. Its role, name and e-mail are brought in line with LDAP on every login. Changing them in the user page of **Castle Mock** lasts until the next login. Locking the user there does keep the user out.
- While LDAP is on, only the users in `CASTLEMOCK_LDAP_LOCAL_USERS` can log in with a local password. They are the way in when the LDAP server cannot be reached, so give them strong passwords. All other local users must log in through LDAP.
- A session stays valid for up to seven days after the login. A user who is removed from LDAP or from the groups is refused at the next login; to end a running session at once, lock or delete the user in the user page.

Example for docker compose with Active Directory:

    services:
      castlemock:
        image: ghcr.io/khan-tzar/castlemock:latest
        ports:
          - "8080:8080"
        volumes:
          - castlemock-data:/root/.castlemock
        environment:
          CASTLEMOCK_LDAP_URL: ldaps://dc1.example.com:636
          CASTLEMOCK_LDAP_BASE: dc=example,dc=com
          CASTLEMOCK_LDAP_BIND_DN: cn=castlemock,ou=service,dc=example,dc=com
          CASTLEMOCK_LDAP_BIND_PASSWORD: change-me
          CASTLEMOCK_LDAP_USER_FILTER: (sAMAccountName={0})
          CASTLEMOCK_LDAP_GROUP_FILTER: (member={0})
          CASTLEMOCK_LDAP_ROLE_ADMIN: castlemock-admins
          CASTLEMOCK_LDAP_ROLE_MODIFIER: castlemock-editors
          CASTLEMOCK_LDAP_ROLE_READER: castlemock-readers
    volumes:
      castlemock-data:

For nested groups in Active Directory use `(member:1.2.840.113556.1.4.1941:={0})` as the group filter. With `ldaps://` the certificate of the server must be trusted by the Java runtime of the container.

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
