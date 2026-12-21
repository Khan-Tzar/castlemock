# Changelog

Changes in this continuation of Castle Mock. Versions up to 1.68 are releases of the
[original project](https://github.com/castlemock/castlemock/releases).

## 2.9

### Added
- The warnings in the log about calls to SOAP and REST mocks name the client: the address the call came from and, behind a proxy, the `X-Forwarded-For` value it sent (written as it came, without line breaks, at most 200 characters). This covers a request that is not SOAP, a GET on a SOAP mock, a missing response, a template that fails and a failed call. A failed SOAP call was logged only at DEBUG before; it now gives one warning line.
- The container image writes an access log: one line per request, to the mocks and to the application, with the time, the address of the client, the `X-Forwarded-For` value, the method, the path without the query (it can carry keys), the status, the bytes and the time taken in ms. One file per day in `/usr/local/tomcat/logs`; files older than `CASTLEMOCK_ACCESS_LOG_DAYS` days (14 by default) are deleted. See the README, section "Log".

### Fixed
- A call to a SOAP mock without a `Content-Type` header ended in a NullPointerException and an error 500. It is now read as SOAP 1.1, the default for any other content type, and an *Echo* operation answers it with `text/xml`.

## 2.8

### Security
- In the container image Castle Mock ran as root. It now runs as the user `castlemock` (uid 10001): the container starts as root only to hand the data folder `/root/.castlemock` over to this user, once, and gives root up before Tomcat starts. The volume, its path and the `docker run` command stay as they are, and an update needs no step by hand. A folder of the host that is mounted as the data folder gets the owner 10001 on the host; other mounted files (the key for gRPC with TLS) have to be readable for the uid 10001. When the folder cannot be handed over, Castle Mock starts as root as before and the log says so; `CASTLEMOCK_RUN_AS_ROOT=true` asks for root on purpose, and a container started with `--user` is left alone. Going back to an older image works. See the README, section "The user of the container".

## 2.7

### Added
- The gRPC mocks can be served with TLS. `CASTLEMOCK_GRPC_TLS_CERTIFICATE` and `CASTLEMOCK_GRPC_TLS_KEY` name two PEM files, the certificate with its chain and its private key (PKCS#8, no password); with both set the gRPC port takes only TLS calls. Without them it is plain text, as before. When only one is set or a file cannot be read, the gRPC mocks stay off and the log says why. The pages and `GET /api/rest/grpc/server` say whether the port is TLS, and the ready `grpcurl` command leaves `-plaintext` out then.

### Security
- With the LDAP login, the groups of a user were read only at the first login, so a user taken out of the group of the administrators stayed ADMIN. The groups are now read at every login and give the role each time. A user that is in no group that gives a role any more gets the default role, or is refused when none is set; the stored role is lowered then, so a login that is still open loses it too. A role set by hand stays only as long as no group gives the user a role. The last administrator keeps the role. Without any group in `CASTLEMOCK_LDAP_ROLE_*` nothing changes: the roles are managed by hand. **After the update**: a user that already lost its group before the update keeps the role until an administrator lowers it, because the earlier versions did not store where a role came from. Look through the administrators on the page *Users* once.
- A login and a token of the REST API stayed valid for 7 days. They now stay valid for 12 hours, and `CASTLEMOCK_LOGIN_HOURS` sets another time (1 to 720). A script that keeps a token for days has to log in again when it gets 401, or the setting is raised. A role or a status changed by an administrator already counted at the next request of the user, also in an open login; a test now holds that.
- netty 4.1.142 (it was 4.1.131, through the Artemis client), lz4-java 1.11.4 and snappy-java 1.1.10.12 (through the Kafka client), because of known vulnerabilities in the earlier releases, one of them critical (CVE-2026-75595 in netty-handler). They were found by the new scan of the image.
- Every build of the container image is scanned with Trivy, for the packages of the base image and the libraries inside the war file. The findings that are HIGH or CRITICAL are in the summary of the run; a CRITICAL one with a fixed version stops the build. A list of everything in the image (SBOM, CycloneDX) is kept with the run, and a release has `castlemock-sbom.json`, the SBOM of the application, next to the war file.
- `SECURITY.md` says how to report a vulnerability in private and which versions get fixes. Dependabot opens pull requests for newer Maven libraries, npm packages, GitHub Actions and the base image.
- A backup file holds the password hashes of the users, and nothing said so where the file is made. The page *Backup and restore* now says it, and the box *Include the users* leaves them out of a downloaded file (`users=false` in the REST API). `CASTLEMOCK_BACKUP_USERS=false` leaves them out of the scheduled backups. The default is as before, with the users. A restore from a file without the users leaves the users as they are.
- `/actuator/prometheus` and the details of `/actuator/health` are open to everybody who can reach Castle Mock. `CASTLEMOCK_ACTUATOR_LOGIN=true` now closes them: the metrics ask for a login (HTTP Basic or a token of the REST API, any role), and the health address still answers everybody with its status, so the health check of the image keeps working, but shows the details only to a user who is logged in. The setting is off by default, so nothing changes until it is set; a Prometheus that reads the metrics needs a user and `basic_auth` before it is switched on. See the README, section "Health check and metrics".
- A new installation started with the user `admin` and the password `admin`, and nothing made anybody change it. The first login now has to choose a new password (at least 8 characters, not `admin` again): the login page asks for it, and until then the login opens nothing of the REST API except the profile and `PUT /api/rest/core/profile/password`; every other call answers 403 with `"passwordChangeRequired": true`, with a token, the cookie and HTTP Basic alike. `CASTLEMOCK_ADMIN_PASSWORD` gives the first administrator a password at the first start instead, for an installation that is set up by a script. **An installation that already has users is not touched**, also when its administrator still has the password `admin`. A script that starts a fresh container and logs in with admin/admin has to set the variable or change the password first; see the README.
- A method or operation that is forwarded could be pointed at any address, so a user who may change a project could make Castle Mock call internal systems. `CASTLEMOCK_FORWARD_HOSTS` now names the hosts that mocks may forward to, for REST, SOAP and gRPC, written like `CASTLEMOCK_CALLBACK_HOSTS` (`host`, `host:port`, `*.domain`, `*`). **It is empty by default, and then every host is allowed, as before.** With the list set, a call to another host is not sent and the caller gets an error that names the host, the allowed hosts and the setting; a redirect of the real service is returned and not followed. The pages list the allowed hosts below every *Forwarded endpoint* field and warn while an address that is not allowed is typed, and `GET /api/rest/core/mock/forward/check` answers the same question for a script. See the README, section "Hosts that a mock may forward to".

## 2.6.4

### Security
- XML with a document type could make the server open a local file or an internal address (XXE). The body of a SOAP call to a mock and the body checked by an XPath expression were read with an unprotected parser, and a mock address needs no login. Imported WSDL and WADL files were read the same way. All four are now read without a document type: a SOAP call that has one answers 400, an XPath on such a body does not match, and such a WSDL or WADL file is refused.
- The container image is built on Tomcat 11.0.30 (it was 11.0.29), and the base image is pinned by its sha256 digest. Tomcat 11.0.30 closes 18 findings; the ones that reach a default Castle Mock container are the connection leak and the CPU use after `AsyncContext.dispatch()`, the request smuggling through a bare LF and the WebSocket compression fault. The rest need HTTP/2, AJP, clustering or WebDAV, which the image does not turn on.
- commons-beanutils 1.11.0 (it was 1.9.4), because of CVE-2025-48734.
- Spring Framework 7.0.12 and Spring Security 7.1.4 (they were 7.0.11 and 7.1.3). The findings closed by these two releases are in parts that Castle Mock does not use (PDF and FreeMarker views, versioned static resources, the authorization server); the move keeps the libraries on the supported release.

## 2.6.3

### Fixed
- A REST call that ends with a slash was not matched any more: `GET /organizations/` answered 404 ("Unable to identify REST method") although the mock had `/organizations`, and `/organizations/123/` did not reach `/organizations/{duns}`. Spring 6 turned the optional trailing slash off by default when Castle Mock moved to Spring Boot 3; up to 1.65 it matched. A call with one trailing slash now matches the resource without it, with the same path parameters. A resource that itself ends with a slash still needs the slash, and `//` stays a bad request.

## 2.6.2

### Fixed
- The browser icons were missing: the web manifest named `/android-chrome-192x192.png` and `/android-chrome-512x512.png` and the page `apple-touch-icon.png`, but none of the files existed, and the manifest pointed at the root of the server, outside `/castlemock`. Every visit with Chrome or Android left 404 lines in the access log and the home screen and bookmarks showed the default icon. The three icons are now in the application, made from the Castle Mock logo, and the manifest names them relative to itself (`/castlemock/android-chrome-192x192.png`).

## 2.6.1

### Fixed
- At every stop Tomcat warned about three threads that were "started but failed to stop": the cleaner of the history of changes and two threads of gRPC. The cleaner is now stopped, and the stop of the gRPC server waits, at most four seconds, until gRPC has given its shared threads back. Nothing changes while the application runs.

## 2.6

### Added
- The container image has a health check (`HEALTHCHECK`): every 30 seconds, after a start period of two minutes, it asks `/castlemock/actuator/health` and is healthy only with the HTTP status 200 and `"status":"UP"` in the answer; three failures in a row make the container `unhealthy`. Docker, Swarm and the monitoring can now tell a container that answers from one that does not, and an upgrade can be rolled back by it. A deployment that closes the health address must switch the check off (`--no-healthcheck`). See the README, section "Health check and metrics".

## 2.5.1

### Fixed
- The "What's new" notice came again in every tab that its link *See an example* opened, on top of the Help page, and that tab's links opened the next one without end. The notice is now shown once per login (also not again after a reload or in other tabs) and never on the Help page; *Got it* still closes it until a newer version runs, the cross until the next login.

## 2.5

### Added
- A Help page inside Castle Mock, opened from the menu: a section for every feature (the kinds of projects, response strategies, expressions and advanced templates, callbacks, faults, scenarios, rules by test data, record and forward, history, export and import, backup, the copy in git, the REST API) with what it does, how to set it up and an example to copy, a table of contents and a search field. Every section has its own address. The help comes with the image, needs no internet and is read by every logged-in user. See the README, section "Help inside Castle Mock".

### Changed
- The pages that users see no longer link to outside sites. *See an example* in *What's new* and *How it works* of *Use for my test* open the Help page in a new tab instead of the README on GitHub, and the version at the bottom of the pages and of the login page is plain text. The page *System*, for administrators, names where the source code is. In the answer of `GET /api/rest/core/whatsnew` the `link` of an item is now the id of a help section, not an address.

### Fixed
- The expression `${RANDOM_PASSWORD()}` gave a decimal fraction and `${RANDOM_DECIMAL()}` was not replaced at all: the two were registered under one name. `RANDOM_PASSWORD` gives a text of letters and digits now (5 to 14 characters, or by `min` and `max`), and `RANDOM_DECIMAL` the decimal fraction. A mock response that used `RANDOM_PASSWORD` to get a number must use `RANDOM_DECIMAL`.
- The dialog that deletes the selected projects on the page *Overview* had the title "Export project"; it is "Delete projects" now.

## 2.4

### Changed
- The REST API, the export files and the files in the data folder are written and read with Jackson 3 instead of Jackson 2, the JSON library that Spring Boot 4 and Spring Framework 7 use by default; their support of Jackson 2 is deprecated. Jackson 3 runs with the defaults of Jackson 2, so nothing changes for the clients: on the same data every answer of the API, every export file, the backup, the copy in git and the files in the data folder were compared before and after and are the same, and a data folder written by this version is read by 2.3 as it is. Jackson 2 is still part of the image where libraries need it (the parser of OpenAPI files).

## 2.3

### Added
- A "What's new" notice after login: every user sees once what the new versions bring, a few lines per feature with a link to an example in the README. *Got it* closes it until a newer version runs, a user who missed several versions sees all of them, newest first, and the menu entry *What's new* shows the notes again. The notes come with each version; an administrator can add a local note on the page *System*, for example who to ask to allow a host for callbacks. The REST API and the mocks are not affected. See the README, section "What's new after login".

## 2.2

### Added
- Message queue projects, a fourth kind of project next to SOAP, REST and gRPC. Castle Mock connects to a broker as a client: Apache ActiveMQ Artemis and Apache ActiveMQ Classic for JMS, and Apache Kafka. A project has channels; a channel reads a queue or a topic and answers on another one with one of its mock responses, chosen at random, in sequence, by an XPath or a JSON path of the message, or by its headers. An answer goes where the request asks for it (`JMSReplyTo`, the header `kafka_replyTopic`) or to the destination of the channel, and carries the correlation id of its request. A mock response can also be sent without a request: by hand from its page, or by itself every so many seconds. The messages that are read and sent are events that can be listed and searched. The connection to the broker is a setting of the project; its password is kept on the server apart from the project, is never shown or returned again, is left out of exports, the git copy, the history and backups, and is not written to the log. `CASTLEMOCK_MQ_ENABLED=false` keeps Castle Mock from connecting to any broker. See the README, section "Message queue projects".

## 2.1

### Added
- gRPC projects, a third kind of project next to SOAP and REST. The mocks are made from the `.proto` files of the service, uploaded as single files or as a zip archive with their folders; each service of the files becomes a service of the project and each rpc a method with its mock responses. The calls are answered on a port of their own (`CASTLEMOCK_GRPC_PORT`, default 9090, `0` switches it off; the image exposes it), without TLS, by the full name of the method. A mock response has a body in JSON that is checked against the type of the answer, a gRPC status with a text, and metadata; for a method that answers with a stream the body is a list and each element is one message. The response strategies are random, sequence, JSON path and metadata, and a method can be mocked, disabled, forwarded to a real server, recorded or echoed. Expressions and advanced templates, the events, the scenario header, the response for one test and for one request, the rules by test data, simulated faults, callbacks, the history of the changes, the owner team, backup and restore, the copy in git, the usage, export and import work for a gRPC project as for the other kinds. A method that takes a stream of requests is answered `UNIMPLEMENTED` for now. See [gRPC projects](README.md#grpc-projects).

## 2.0

### Changed
- Moved to Spring Boot 4.1, Spring Framework 7.0 and Spring Security 7.1, with CXF 4.2, spring-ldap 4.1, springdoc 3.1 and Tomcat 11.0.30. The free support of Spring Boot 3.5 and Spring Framework 6.2 ended in June 2026, so the earlier versions get no more fixes from Spring, among them the fixes for the two critical findings in spring-webmvc 6.2.19 (CVE-2026-47884 and CVE-2026-47890). Nothing changes in the use of Castle Mock: the pages, the REST API, the mock addresses, the stored files, the settings and the environment variables are the same, and a volume of 1.91 is read as it is. The REST API still writes and reads its JSON with Jackson 2.

## 1.91

### Added
- Callbacks of a mock response: calls that the mock makes by itself after its answer, to play the second step of a service that answers "accepted" at once and sends the result later. A response (SOAP and REST) has up to ten callbacks on its new tab *Callbacks*, each with a method, a URL, headers, a body and a delay after the answer. The URL, the headers and the body are filled in from the request like the body of the response, with the expressions `${...}` or as an advanced template, so a callback can carry the id of its request. A callback is sent in the background and does not delay the answer. Its result (the status and the time, the error, or the reason why it was not sent) is shown in the event of the request and written to the log as one line. Callbacks go only to the hosts of the new setting `CASTLEMOCK_CALLBACK_HOSTS`; the list is empty by default, and then no callback is sent. A response has no callback until somebody adds one, and is answered exactly as before. See *Callbacks* in the README.

## 1.90

### Added
- Advanced templates of a mock response. With the switch *Advanced template* on the page of a response (SOAP and REST) its body is read as a template with tags between `{{` and `}}`: a condition with else (`{{if xpath('//ksvnumber') == '4711'}} ... {{else}} ... {{end}}`), a loop over a list of the request with the values of each element (`{{for line in xpathList('//line')}} ... {{end}}`), and expressions with values of the request, comparisons, calculations and formats of numbers and dates (`{{formatDate(addDays(today(), 14), 'dd.MM.yyyy')}}`). So one response can answer the cases that needed a response each. The switch is off for every existing response, which is answered exactly as before; the expressions `${...}` keep working in the text outside the tags. A template that cannot be read is not saved, and the page says the line and the reason. A request that the template cannot answer gets the status 500 with the line and the reason (a SOAP fault for a SOAP mock) and one WARN line in the log. *Try the template* on the page of a response shows the answer for a request that is pasted, without a save and without a call of the mock. REST API: the field `usingAdvancedTemplate` and `POST /api/rest/core/template/try`. See *Advanced templates* in the README.

## 1.89

### Added
- A response by test data. On the page of an operation (SOAP) or method (REST), *New rule from a received request*: choose a request that was received, click the field whose value tells the test data apart and choose a mock response. From then on every request with that value in the field gets that response, also when it is switched off; every other request is answered as before. Castle Mock writes the XPath or JSON path itself; the fields are the elements and attributes of an XML body, the values of a JSON body and the query parameters. The rules are listed with the field, the value, the response and who made them, and removed with one button. They are kept with the operation or method, so they are in the history of the changes, the export, the backup and the copy in git. The event of a request shows the rule that chose its response. A header that names a response and a temporary response of the caller come before a rule. REST API: `POST` and `DELETE .../rule`. See *A response by test data* in the README.

## 1.88

### Fixed
- A backup no longer fails with 500 when a resource of a SOAP project has no WSDL or schema file in the data folder. Such a resource, a project that cannot be exported and a file that cannot be read are left out, named in `backup.json` under `leftOut` and in the log as one WARN line, and the page *Backup and restore* lists what the last backup left out. The plan of a restore and the backup that is written before a restore of everything are no longer stopped by such a resource either.
- A POST to the address of a SOAP mock whose body is not a SOAP request (not XML, an envelope without a SOAP body, or a SOAP body without an element) is answered `400 Bad Request` with a short text that says what is wrong. It was answered 500 with the stack trace logged twice as ERROR; the log gets one WARN line now, without the body. Valid requests are answered as before.
- With the LDAP login on, Castle Mock no longer logs the Spring Security WARN "Global AuthenticationManager configured with an AuthenticationProvider bean..." at every start. The LDAP login is no longer published as an AuthenticationProvider bean, so Spring Security does not put it into its own global authentication manager, which Castle Mock does not use. Login with LDAP and with a local password works as before, and a wrong password is still one failed login on the LDAP server.

## 1.87

### Added
- A copy of every project in a git repository, written by Castle Mock. With `CASTLEMOCK_GIT_URL`, `CASTLEMOCK_GIT_BRANCH` and `CASTLEMOCK_GIT_TOKEN` every project is a folder of files in the branch: one file per operation or method with its settings, and every mock response as a file with its settings and a file with the body as it is. Every change is a commit with the Castle Mock user as the author and a message that names the project and the object; what one step changes in several objects is one commit. A repository that cannot be reached does not stop a change: the commits are kept and pushed later. No secret is written: the user and password inside a forwarding address are left out. The page *Projects in git*, opened from *System*, shows the state and writes everything at once. REST API: `/api/rest/core/git`. See *Projects in git* in the README.
- A project can be managed in git. An administrator marks it on the page *Projects in git*; from then on what is merged into its folder in the branch is loaded into Castle Mock (every `CASTLEMOCK_GIT_POLL` seconds, default 60), and its pages say that it is changed in the repository and do not change it. A change that cannot be loaded (a file that cannot be read, a missing file, an id that is used twice) is refused with the reason and the file, and the project stays as it was. Projects that are not marked stay exactly as before: only written to git, and changed on their pages.

## 1.86

### Added
- A SOAP project can be checked against its WSDL. The setting is on the page of the project: *Off* (the default, nothing changes), *Warn* (a request that does not match is answered as before, and its event under *Received requests* says what did not match: an unknown element, a missing element, a wrong type or value) or *Refuse* (such a request gets a SOAP fault of the caller with the reason). The element in the SOAP body is checked against the schemas of the WSDL; headers and attachments are not. A mock response is checked when it is saved: the page shows what does not match, and the response is saved and answered as it is. A value that is an expression (`${...}`) and a SOAP fault are never a problem. When the WSDL cannot be used for the check (a schema file is missing, the style is rpc), the page says why and nothing is refused. REST API: `/api/rest/soap/project/{projectId}/definition`. See *Checking against the WSDL or the OpenAPI file* in the README.
- A WSDL that uses external schema files is uploaded as one zip archive with the WSDL and the `.xsd` files, in their folders; the files no longer have to be merged into one by hand.
- A REST project can be checked against its OpenAPI or Swagger file, with the same setting as a SOAP project: *Off* (the default), *Warn* (the event of the request says what did not match) or *Refuse* (the request gets the status 400 with the problems as JSON). Checked are the path and the method, the required query parameters and headers, the types and allowed values of the parameters, the content type, and a JSON body against its schema: types, required and unknown fields, lists of values, lengths, ranges, patterns and the formats date, date-time and uuid. A mock response is checked when it is saved: its status and its JSON body; a value that is an expression (`${...}`) is not checked. REST API: `/api/rest/rest/project/{projectId}/definition`. See *Checking against the WSDL or the OpenAPI file* in the README.
- The definition file that a REST project was created from is kept with the project, when it is uploaded or linked: the page of the project lists the kept files, with a download and a delete. An upload of a file with the same name replaces the kept one. WADL and RAML files are kept too, but nothing is checked against them. A project that was created before this version has no kept file: upload its file again to check it.
- A newer WSDL or OpenAPI/Swagger file can be compared with the project before it is uploaded: *Compare with the project* in the *Upload* dialog. The comparison changes nothing and lists the operations or methods that the file adds, the ones of the project that it does not have any more, the ones that it describes differently (with the types, parameters or properties that changed; documentation and prefixes are not a change), and the mock responses that would not match it, each with a link. REST API: `POST .../project/{projectId}/definition/compare`.

### Changed
- An upload of a definition file for a REST application that the project has already now adds the resources and the methods that the application does not have yet. Before, such an upload added nothing. What the application has already is not changed: a resource is recognised by its address, a method by its HTTP method.

### Fixed
- A SOAP resource that was deleted, for example the old WSDL when a newer one is uploaded, came back after a restart as a resource without content, and the WSDL of the mock (`?wsdl`) could then fail. The entry of the resource is now deleted together with its content.

## 1.85

### Added
- Backup and restore without access to the server. On the page *Backup and restore*, opened from *System*, an administrator downloads a backup of everything as one zip file: the projects in the format of an exported project, the users with their passwords as the hashes they are kept as, and the settings. A backup can be written on a schedule into the folder of `CASTLEMOCK_BACKUP_FOLDER` (`CASTLEMOCK_BACKUP_HOURS`, default 24; `CASTLEMOCK_BACKUP_KEEP`, default 7), and the page shows the last one with its time and size. A restore starts with what it would add, replace or leave as it is, and after a confirmation restores everything or the chosen projects; a restore of everything writes a backup of the current state first, and nothing that is not in the file is deleted. The restored projects are in the history of the changes and in the log. REST API: `/api/rest/core/backup`. See *Backup and restore* in the README.

## 1.84

### Added
- The owner team of a project. A project has the optional field *Owner team*; every existing project starts without one and works as before. A new project gets the team of the user who creates it, which the user can change or empty. The owner team, or an administrator, can switch on *Only the owner team changes this project*: the other users still see the project and call its mocks, they only cannot change it, and they are told which team owns it and whom to ask, on the page of the project and when they try a change (`403` with the owner team in the REST API). An administrator always changes every project, and sets the owner of the projects that have none on the page *Owner teams of the projects*, opened from *System*. The owner and the setting are in the history of the project, in its export and in the REST API (`ownerTeam`, `ownerOnly`). The three roles are not changed, and a client that does not send the new fields changes nothing of them. See *Owner team of a project* in the README.

## 1.83

### Added
- The history of the changes. Every change of a project, port or application, resource, operation or method and mock response is recorded with the user, the time, the kind of change and the object before and after, whether it was made on a page, with the REST API or with an import. The page of each object has the panel *History*: the list of its changes, one change field by field, and two versions next to each other. A user with the role MODIFIER or ADMIN puts an earlier version back with one button, and the restore is recorded too. A deleted object is restored from the history of its project, with what was deleted together with it; a deleted project from the page *History of the changes* that administrators open from *System*, which lists the changes of all projects with a filter by user, project and date. The history is kept for 90 days in the folder `history` of the data folder; `CASTLEMOCK_HISTORY_DAYS` sets another number and `0` switches it off. REST API: `/api/rest/core/history`. See *History of the changes* in the README.

## 1.82

### Fixed
- The login of the REST API (`POST /api/rest/core/login`) reads the field `accountType` without regard to upper and lower case. `"local"` was not taken as the local account before, and the password was sent on to LDAP, where a failed login was counted on the domain account with that name. A value other than `LOCAL` and `DOMAIN` is refused with 400 and the allowed values, and nothing is sent to LDAP. The field and its values are in the README.
- A GET on the address of a SOAP mock that does not ask for the WSDL is answered `405 Method Not Allowed` with the header `Allow: POST` and a short text that names the address of the WSDL. It was answered 500 with a stack trace in the log; the log gets one WARN line now. A GET with `?wsdl` works as before.

## 1.81

### Added
- Simulating faults: an operation or method can play a delay (fixed or random), no answer, a dropped connection, an answer with an empty body, an answer cut in the middle, or a share of errors that gives a chosen mock response to a percentage of the calls. A fault is set on the page of the operation or method for everybody, with an end time or without, and the page says in red that it is on, by whom and until when. One request asks for a fault of its own with the header `X-Mock-Fault`, without changing anything for the others. The page of an event shows the fault that was played. See *Simulating faults* in the README.
- Checking the requests that a mock received. The page *Received requests* of a project searches its events by operation or method, time, HTTP status, caller, a text in the body, or an XPath or JSON path with its value. A test asks the same with `GET /api/rest/{rest|soap}/project/<id>/event` and gets the number of matching requests and the requests; `DELETE` with the id of one operation or method forgets its requests, so that a test starts from zero. A project can keep a number of events and a number of days of its own, apart from the shared store of the latest 100. See *Checking the requests that a mock received* in the README.
- The usage of the mocks: Castle Mock counts the calls of every project, port or application, resource, operation or method and mock response, with the calls of the last 31 days and the time of the last call. The project list and the tables of the project pages show *Calls, 30 days* and *Last called*, sortable, and say since when it counts. The page *System* lists for administrators the projects with no call for a chosen time and gives the list as a CSV file. The counters are kept in `usage/usage.json` of the data folder and written in the background. See *Usage of the mocks* in the README.
- A response only for your test, for a mock that is called by a system and not by the tester. The button **Use for my test** on the row of a mock response gives that response to the calls of one caller for a time (15 minutes up to one day); everybody else is answered as before and nothing is switched on or off. The page of the operation or method lists the active ones with who set them, for which caller and until when, and *Stop* ends one earlier. A caller is known by a mark in the address of the mock, `?mockCaller=<name>`, set once in the configuration of the calling system; a caller without a mark is known by its address. The mark is optional and is taken out of the request before a response is chosen. See *A response only for your test* in the README.
- The page of an event shows the caller and, when it was not the strategy, what chose the response: the header of the request or a temporary response.
- After mock responses were switched off the usual way, a short note tells about the response for one test; it can be turned off for good. A line at the top of the page says it once after the upgrade. The page *System* shows administrators how often each way was used.
- A request chooses its mock response with the header `X-Mock-Scenario: <name of the response>`, for REST and SOAP. Only that request gets the response; nothing is switched on or off for the others. A disabled response can be named, a name that does not exist is answered with a REST 404 or a SOAP fault that says so, and a request without the header is answered as before. `CASTLEMOCK_MOCK_SCENARIO_HEADER` sets another name for the header. The page of a mock response shows the header line ready to copy, and the page of an event shows the asked and the given response. See *A response for one request only* in the README.

### Changed
- The values of the headers `Authorization`, `Proxy-Authorization`, `Cookie` and `Set-Cookie` are no longer kept in the events of the requests; an event shows `(hidden)` in their place. `CASTLEMOCK_EVENT_HIDDEN_HEADERS` sets another list. Events stored before keep what they had.

## 1.80

### Added
- A health check and metrics for the monitoring. `/actuator/health` answers `UP` only while the data folder can be read and written and the projects can be read; with the LDAP login on it shows for each LDAP server whether it can be reached, without turning the health `DOWN`. `/actuator/prometheus` gives the calls of the mocks by kind, project id and result with their answer time, the sign-ins, and the usual values of the Java runtime and Tomcat. Both answer without a sign-in, nothing else of the actuator is opened, and which addresses are open is a setting. See *Health check and metrics* in the README.
- The contact of the team that runs Castle Mock: an administrator sets a name and an e-mail address on the page *System*, and every page and the login page show `Contact: <team>, <address>`. A user with the role READER reads there whom to ask for more rights. It is kept in `contact.properties` of the data folder; `CASTLEMOCK_CONTACT_NAME` and `CASTLEMOCK_CONTACT_EMAIL` fill a field that is empty. REST API: `GET /api/rest/core/contact` for everybody, `PUT` for an administrator.
- A domain login that Active Directory refuses because the account is locked, the password has expired or must be changed, or the account is disabled or has expired, is no longer answered like a wrong password. The login page says which of the three it is and what to do, also when a local user is being connected to a domain account, and the log line of the refused login names the reason. The REST API gives it as `reason` of the answer 401: `LDAP_ACCOUNT_LOCKED`, `LDAP_PASSWORD_EXPIRED` or `LDAP_ACCOUNT_NOT_ACTIVE`.
- `CASTLEMOCK_LDAP_URL` takes several LDAP servers, separated by a space or a comma, and `CASTLEMOCK_LDAP_BASE` is added to each of them. They are tried in the given order: the next one is used only when the one before it cannot be reached. A server that cannot be reached is left out for 60 seconds, so that not every login waits for its connect timeout. The log names the servers at the start, the server that does not answer and the one that took over. A wrong password is not sent to the next server. One address works as before. See *Several LDAP servers* in the README.

### Changed
- The LDAP searches open a new connection for each login. The pool of connections is not used any more: a pooled connection to a server that stopped answering made every login wait for the read timeout.

### Fixed
- Two addresses in `CASTLEMOCK_LDAP_URL` together with `CASTLEMOCK_LDAP_BASE` did not start: the base DN was added only to the last address.

## 1.79

### Fixed
- A SOAP request for a mocked operation that has no enabled mock response was answered with the HTTP status 500 and the general error page, and the log got two errors with a stack of about a hundred lines each. The client now gets a SOAP fault in the SOAP version of the request (`Server` in SOAP 1.1, `Receiver` in SOAP 1.2) with the reason `No enabled mock response for the operation <name>`, and the log gets one warning line with the ids of the project, the port and the operation.
- The body, the envelope and the values of the HTTP headers of a SOAP request are no longer part of its text form, so they do not end in the log or in the message of an error. Before, the error above wrote the whole request to the log, the `Cookie` and `Authorization` headers among them.

### Added
- The list of operations of a port and the page of an operation mark a mocked operation that has no enabled mock response: such an operation answers every request with a fault. An operation that forwards what it cannot answer is not marked. The REST API gives the mark as `noEnabledMockResponse` of an operation.
- Switching off the last enabled mock response of a mocked operation asks for a confirmation, in the *Update status* dialog of the operation and on the page of the mock response.

## 1.78

### Added
- `CASTLEMOCK_LDAP_DEFAULT_ROLE` (`READER`, `MODIFIER` or `ADMIN`) is the role of a new user that LDAP accepts and that is in no group that gives a role. With it the groups are optional: `CASTLEMOCK_LDAP_ROLE_ADMIN`, `_MODIFIER` and `_READER` can stay empty, and a group that gives a role still wins over the default. The default counts only when the user is created at the first login; the role of an existing user is not changed by it. Empty, as before: a user in no group that gives a role is refused. The log says at the start which default role is set, and another value than the three stops the start with the reason.

## 1.77

### Fixed
- An empty or blank `CASTLEMOCK_LDAP_URL` left the LDAP login half on: no server was asked, but a wrong login was answered as an LDAP login, no local user could be created, and every wrong login wrote two warnings about a server that cannot be reached. An empty value is now the same as no value, the LDAP login is off. `${CASTLEMOCK_LDAP_URL:-}` in a compose file gives such an empty value.

### Added
- The photo and the team of a user can be read from LDAP. `CASTLEMOCK_LDAP_PHOTO_ATTRIBUTE` (for example `thumbnailPhoto`) and `CASTLEMOCK_LDAP_TEAM_ATTRIBUTE` (for example `department`) name the attributes; each one is off while its setting is empty. Both follow LDAP at every login of the user. The photo is shown on the profile page, on the page of a user and in the header, the team on the profile page, on the page of a user and as a column of the user page. The photo is scaled down to at most 128 pixels when it is read and served by its own request (`GET /api/rest/core/profile/photo`, `GET /api/rest/core/user/{id}/photo`), so the list of users does not carry pictures. Local users are not changed.
- With the LDAP login on, the profile page and the page of a user say what kind of account it is: *Local* or *Domain (LDAP)* with the date since when it is connected. The user page uses the same words in the column *Account*.

### Changed
- With the LDAP login on, nobody changes the own password. The profile page has no password field and says where the password is changed, and `PUT /api/rest/core/profile` with a password answers 403 with the reason; without a password the other fields are saved as before.
- With the LDAP login on, an administrator sets the password of a local user that is not connected to a domain account, and this is the only way a password is changed. For a connected user the edit dialog has no password field and `PUT /api/rest/core/user/{id}` with a password answers 403.
- With the LDAP login on, a connected user signs in with the domain account only. A local password that an administrator set for it while LDAP was switched off does not work any more once LDAP is on again.
- The log says at the start whether the LDAP login is on, and with which server and base DN.
- The README says what happens to the connected users when LDAP is switched off again: they need a new local password from an administrator.

## 1.76

### Changed
- With the LDAP login on, a local user always signs in with the right local password, on the login page and with HTTP Basic, also when LDAP has an account with the same username. In 1.75 such a user was refused and had to connect a domain account first. The same name does not prove the same person, and shared or technical accounts cannot be connected at all.
- Connecting a local user to a domain account is an offer: after the sign in with the local account the login page asks, and *Continue with the local account* goes on. The login answers 200 with the token and `"ldapLinkOffered": true`; the answer 401 with `ldapLinkRequired` is gone.
- The local password is tried before LDAP, so a right local password is never sent to the LDAP server as a failed login.
- Not changed: a login with the domain account connects the local user with the same username and e-mail name, a connected user cannot use the local password any more, and no local user can be created while LDAP is on.

## 1.75

### Changed
- With the LDAP login on, a local user whose username is not in LDAP keeps the local password, on the login page and with HTTP Basic. Before, such a user was refused unless the name was listed in `CASTLEMOCK_LDAP_LOCAL_USERS`. A local user whose username is in LDAP still signs in with the domain account and is connected to it. When the LDAP server cannot be reached, the local users that are not connected sign in with their local password meanwhile.
- With the LDAP login on, no local user can be created: the user page has no *New user* button and `POST /api/rest/core/user` answers 403 with the reason. A new user appears at the first login with the domain account. Editing and deleting users is not changed.
- The user page says for every user whether it is local or connected to a domain account (column *Account*, before *Domain account*), and with the LDAP login on it counts both.
- A login of a local user without an account in LDAP no longer writes a warning to the log. Whether a username is in LDAP is remembered for a minute, so a script that calls the REST API with HTTP Basic does not cause a search on the LDAP server with every request.

## 1.74

### Fixed
- The OpenAPI description `/v3/api-docs` answered 500, so the Swagger UI had nothing to show. The war had two versions of the swagger libraries and the older one was loaded. They are now the same version, and the start-up check of the image asks for the description.
- A file of the data directory is written under a temporary name and gets its own name when it is complete. Before, stopping the application in the middle of a request could leave half a file, for example a record of the event log. A temporary file left by a stop is removed at the next start.
- A file of the data directory that cannot be parsed was logged as an error with a full stack trace at every start, although it is only skipped. It is now one warning line with the name of the file and the message of the parser. The file is left where it is: repair it or delete it.
- With the LDAP login on, a refused login was sent to the LDAP server twice, so a wrong password counted twice towards the lock of the account there.

### Changed
- With the LDAP login on, a local user is connected to the LDAP account with the same username at the first login with the domain password, without the old local password. This happens only when the e-mail of the local user and of the LDAP account have the same name before the `@`; otherwise the old local password is still needed once. Before, the old local password was always needed, which shut out everybody who had forgotten it. The users in `CASTLEMOCK_LDAP_LOCAL_USERS` are never connected. See the [README](README.md#moving-the-existing-local-users-to-ldap).
- With the LDAP login on, the login page says so and offers the choice between *Domain account* (the default) and *Local account*. With *Local account* the password is not sent to the LDAP server.
- A login refused by LDAP is logged as a warning with its reason (user not found in LDAP, password not accepted, local user not connected, no group that gives a role). Before, most of these were only visible at the level DEBUG.

## 1.73

### Fixed
- Editing a user without typing a new password made the password of that user unusable: the user could not log in until an administrator set a new one. This happened on every change of a role or status in the user page. The password is now kept. A user that was locked out this way before needs a new password from an administrator; users connected to an LDAP account were not affected.

### Changed
- The container image is built on Tomcat 11.0.29 with Java 21.0.13 (it was Tomcat 11.0.5 with Java 21.0.6), with the current Ubuntu packages of that base image.
- The libraries packaged with the application are moved to the newest release of the line they were on, because of known vulnerabilities in the old ones: Spring Boot 3.5.16, Spring Framework 6.2.19, Spring Security 6.5.11, Spring LDAP 3.3.8, the Tomcat classes 11.0.29, Jackson 2.18.12, CXF 4.1.9, Log4j 2.25.6, Guava 33.8.0, commons-lang3 3.18.0, json-smart 2.5.2.

## 1.72

### Fixed
- Everything Castle Mock itself logged was thrown away, only Spring and Tomcat were visible in the container log. The messages of the application are now written from the level INFO. **The log has more lines than before**; the level can be changed with `LOGGING_LEVEL_COM_CASTLEMOCK`. See the [README](README.md#log).

### Added
- Every login is logged, and every refused login with the reason.

## 1.71

### Added
- Existing local users move to LDAP on their own. While LDAP is on, a local user who signs in with the local password is asked for the LDAP username and password; the user is then renamed to the LDAP name and keeps its role. The user page shows who is connected. See the [README](README.md#moving-the-existing-local-users-to-ldap).

### Changed
- With LDAP on, the role of a user is taken from the LDAP groups only when the user is created by the first LDAP login. Afterwards it is managed in the user page. In 1.70 every login set the role from the groups again.
- With LDAP on, an LDAP account no longer takes over a local user with the same name. The local user has to be connected first.

### Fixed
- With LDAP on, HTTP Basic on the REST API refused every local user, also `admin` and the users in `CASTLEMOCK_LDAP_LOCAL_USERS`.

## 1.70

### Added
- Login with LDAP or Active Directory. It is switched on by `CASTLEMOCK_LDAP_URL`; the LDAP groups give the role ADMIN, MODIFIER or READER and all settings are environment variables. While it is on, only the users in `CASTLEMOCK_LDAP_LOCAL_USERS` (default `admin`) can log in with a local password. See the [README](README.md#login-with-ldap-or-active-directory).

### Changed
- A request to a REST mock that matches no method, or a method without a mocked response, is answered with `404` and the reason as plain text. It used to be `500` with an empty error, logged as ERROR with a full stack trace. **Clients that relied on the `500` see a `404` now.**

### Fixed
- Every start logged "Failed to set up a Bean Validation provider". Hibernate Validator is now packaged.

## 1.69

The first release of the continuation.

### Fixed
- The application did not start when built from the code after 1.68: Spring Boot had been raised to 3.5.2 without Spring Framework and Spring Security. They are now 6.2.8 and 6.5.1.
- Duplicating a REST mock response failed with `NullPointerException: id`. The copy now gets its own id.
- Deleting an entity failed with "Unable to delete the following file" when its file was already gone, and the entity could then never be removed. A missing file is now only a warning; a real failure is reported with its cause.

### Changed
- Dependencies raised after 1.68: Spring Boot 3.5.2, embedded Tomcat 11.0.8, Spring Framework 6.2.8, Spring Security 6.5.1.
- Container images are published to `ghcr.io/khan-tzar/castlemock` (the Docker Hub repository of the original project is no longer available). Every pull request and release now checks that the application starts in the image.
