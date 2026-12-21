# Getting started

## What Castle Mock is {#what-castle-mock-is}
keywords: introduction, overview, about, roles, reader, modifier, admin, rights, permissions, start

Castle Mock stands in for a service that your system calls, so that you can test without the real service. It mocks SOAP web services, REST APIs, gRPC services and message queues (JMS and Kafka). You decide what each mock answers, and Castle Mock keeps the requests that it received, so a test can also check what was sent.

Castle Mock is meant for testing on an internal network. Do not put real data of customers into mock responses.

### How the mocks are organised

- A **project** holds the mocks of one service. There are four kinds: SOAP, REST, gRPC and message queue.
- A SOAP project has **ports** with **operations**. A REST project has **applications** with **resources** and **methods**. A gRPC project has **services** with **methods**. A message queue project has **channels**.
- Each operation, method or channel has **mock responses**. Its **status** says whether it answers from the mock, forwards to the real service, records, or echoes. Its **response strategy** says which mock response a request gets.

### Roles

- **READER** sees everything, exports projects and reads the received requests. A reader changes nothing.
- **MODIFIER** also creates and changes projects, operations, methods and mock responses.
- **ADMIN** also manages the users and opens the page *System* (backup, history of all projects, owner teams, copy in git, unused projects).

Your role is shown on your profile page. When the team that runs Castle Mock has set a contact, it is shown at the bottom of every page: write there to get more rights.

### How this help is organised

The sections are grouped as the table of contents shows: the kinds of projects, the responses, the tools for testing, working in a team, the REST API, and at the end the settings that only an administrator of the installation can change. Start with [Projects](help:projects) and [Mock responses](help:mock-responses), then read [The address of a mock](help:address-of-a-mock).

Example of a first mock, for a REST method that should answer with one customer:

```
{"id": 42, "name": "Example Ltd", "active": true}
```

## Signing in and the menu {#signing-in}
keywords: login, log in, password, logout, menu, header, profile, domain account, local account, ldap

Open Castle Mock in the browser and sign in with your username and password. When the installation uses domain accounts (LDAP or Active Directory), the login page offers **Domain account** and **Local account**: choose *Domain account* and use the name and password of your domain account. A *Local account* is a user that was created in Castle Mock itself.

The icons in the header are the menu:

- **Projects** opens the list of projects.
- Your username opens your profile. **Update profile** changes your name, e-mail and password. With domain accounts the password is changed in the domain, not here.
- **Logs** shows the latest events, see [Events](help:events).
- **What's new** shows the notes of the versions, see [What's new](help:whats-new).
- **Help** opens this help.
- **Users** and **System** are shown to administrators only.
- **Logout** ends your session.

A login stays valid for 12 hours, unless the team that runs Castle Mock set another time, see [Settings of the installation](help:settings-of-the-installation).

If you signed in with a local account and a domain account with the same name exists, the login page asks *Connect your domain account?*. *Continue with the local account* changes nothing. If you connect, you sign in with the domain account from then on and the local password stops working.

Example of the address of the login page on a local installation:

```
http://localhost:8080/castlemock
```

# Projects

## Projects {#projects}
keywords: new project, create project, delete project, overview, list, project type

The page *Overview* lists all projects with their type, and with the columns *Calls, 30 days* and *Last called* (see [Usage of the mocks](help:usage-of-the-mocks)).

### Create a project

1. On *Overview* press **New project**.
2. Fill in **Name** and **Description**.
3. **Owner team** is filled with your team when you have one. You can change it or leave it empty, see [Owner team of a project](help:owner-team).
4. Choose the **Type**: *REST*, *SOAP*, *gRPC* or *Message queue (JMS, Kafka)*.
5. Press **Create**.

A new project is empty. What you do next depends on the kind:

- [SOAP projects](help:soap-projects): upload a WSDL.
- [REST projects](help:rest-projects): create applications, resources and methods by hand, or upload a definition file.
- [gRPC projects](help:grpc-projects): upload the `.proto` files.
- [Message queue projects](help:message-queue-projects): set the broker and create channels.

### Change or delete a project

On the page of a project, **Update project** changes the name, the description and the owner team. **Delete project** deletes the project with everything in it. On *Overview* you can select several projects and press **Delete projects**. A deleted project can be brought back by an administrator, see [History of the changes](help:history-of-the-changes).

Example of a name and a description that tell others what the project is for:

```
Name:        Customer service (test environment 3)
Description: Mocks of the customer SOAP service for the order tests. Ask the order team before changing.
```

## SOAP projects {#soap-projects}
keywords: wsdl, soap, port, operation, upload wsdl, xsd, schema, zip, soap 1.1, soap 1.2, identify strategy

A SOAP project is made from the WSDL of the service. Each port of the WSDL becomes a port of the project, and each operation of the port becomes an operation with its own mock responses.

### Upload the WSDL

1. Open the project and press **Upload**, then **WSDL**.
2. Either fill in **URL** under *Link* to load the WSDL from an address, or choose a file under *Upload*. The file is a WSDL file, or a zip archive with the WSDL and the schema files (`.xsd`) that it uses.
3. With a link, tick **Import linked WSDLs** to load the WSDL files that the first one refers to.
4. Tick **Generate responses for each operation** to get a first mock response for every operation.
5. Press **Upload**.

When the WSDL uses schema files, upload them together with the WSDL as one zip archive. The folders inside the archive are kept. A zip archive can have up to 300 files and 30 MB.

A WSDL file, a schema file or a SOAP call with a document type (`<!DOCTYPE ...>`) is refused: a call answers 400 and the file is not imported. Remove the document type from the file.

The page of the project then lists the **Ports** and the **Resources** (the uploaded files). The page of a port shows its **Address** and the address of its **WSDL**, see [The address of a mock](help:address-of-a-mock).

### The operation

The page of an operation shows the *Identifier*, the *SOAP Version* (SOAP 1.1 or SOAP 1.2), the *Status*, the *Response strategy* and the list *Mock responses*. **Update operation** changes the settings, **Create response** adds a mock response.

**Identify strategy** says how Castle Mock finds the operation of a request: *Element* compares the name of the element in the SOAP body, *Element and namespace* compares the name and its namespace.

A newly uploaded WSDL adds the operations that are new. It changes or deletes no existing operation or mock response. See [A newer WSDL or definition file](help:a-newer-definition-file).

The body of a SOAP mock response is the whole SOAP envelope. The easiest start is a generated response (*Generate responses for each operation*): keep its envelope and namespaces, and change the content of the SOAP body. Example of the part inside the SOAP body:

```xml
<getCustomerResponse>
  <id>4711</id>
  <name>Example Ltd</name>
  <status>ACTIVE</status>
</getCustomerResponse>
```

## REST projects {#rest-projects}
keywords: rest, application, resource, method, openapi, swagger, raml, wadl, upload definition, path parameter, uri, http method

A REST project has **applications**. An application has **resources** (a path such as `/company/{id}`), and a resource has **methods** (GET, POST and so on). Each method has its own mock responses. You can build this by hand or let Castle Mock build it from a definition file.

### From a definition file

1. Open the project and press **Upload**, then choose the kind of file: **RAML**, **Swagger V2**, **OpenAPI V3** or **WADL**.
2. Either fill in **URL** under *Link*, or choose a file under *Upload*.
3. Tick **Generate responses for each operation** to get a first mock response for every method.
4. Press **Upload**.

The file is kept with the project. An OpenAPI or Swagger file can then be used to check requests and responses, see [Checking against the WSDL or the definition](help:checking-against-the-definition).

### By hand

1. On the page of the project press **Create application** and give it a name.
2. Open the application and press **Create resource**. Fill in **Name** and **Uri**, for example `/company/{id}`.
3. Open the resource and press **Create method**. Fill in **Name** and choose the **HTTP method**: GET, POST, PUT, HEAD, DELETE, OPTIONS, TRACE or PATCH.
4. Open the method and press **Create response**.

A part of the URI in curly brackets is a path parameter: `/company/{id}` answers `/company/42` and `/company/77`. A call may end with one slash: `/company/42/` answers the resource `/company/{id}` as well. A query parameter is declared in the same way after a question mark. Declared parameters can be used by the response strategy *Parameter query match* and by expressions.

```
/company/{id}
/company/{id}/orders?status={status}
```

A request is matched to a resource by its path, and to a method of that resource by its HTTP method.

## gRPC projects {#grpc-projects}
keywords: grpc, proto, protobuf, service, rpc, grpcurl, metadata, stream, status code, x-mock-project

A gRPC project mocks the services of `.proto` files. Each `service` of the files becomes a service of the project, each `rpc` a method, and each method can have several mock responses.

### Upload the .proto files

1. Open the project and press **Upload .proto files**.
2. Choose one or more `.proto` files, or one zip archive with the `.proto` files in their folders. Choose a zip archive when the files import each other by a path with folders, like `shop/v1/order.proto`.
3. Tick **Generate a response for each method** to get a first mock response for every method.
4. Before the upload, **Compare with the project** shows which services and methods a newer set of files adds, removes or changes. Nothing is changed by the comparison.
5. Press **Upload**.

Files that import each other must come together. The well-known types of Google (`google/protobuf/...`) are already there. An upload that cannot be read is refused with the file, the line and the reason, and the project stays as it was.

### Calling a gRPC mock

The gRPC mocks are served on a port of their own, in plain text, or with TLS when the team that runs Castle Mock set a certificate; the page says which. With TLS, leave `-plaintext` out of the commands below. The pages of a project, a service and a method show it under *Called on*, and the page of a method shows a ready `grpcurl` command. A method is called by its full name, `package.Service/Method`. Server reflection is not offered, so the client needs the `.proto` files.

```
grpcurl -plaintext -proto shop/v1/order.proto -d '{"orderId": "A-7"}' castlemock.example.com:9090 shop.v1.OrderService/GetOrder
```

When several projects have a service with the same name, the oldest project answers. A caller chooses another project with the metadata entry `x-mock-project`, whose value is the id or the name of the project:

```
grpcurl -plaintext -proto shop/v1/order.proto -H "x-mock-project: Shop test 3" -d '{"orderId": "A-7"}' castlemock.example.com:9090 shop.v1.OrderService/GetOrder
```

If the page says that the gRPC mocks are off on this server, ask the team that runs Castle Mock to open the gRPC port (see [Settings of the installation](help:settings-of-the-installation)).

### The mock response

- **Body** (tab *Body*): the answer as JSON, in the form that protobuf defines for JSON. The page says whether the saved body matches the type of the answer. A call that would get a body that does not fit is answered with the status `INTERNAL` and the reason. For a method that answers with a stream, the body is a JSON list and each element is sent as one message. **Format the JSON** tidies the body.
- **Status code**: `OK` or another gRPC status code such as `NOT_FOUND` or `PERMISSION_DENIED`, with an optional **Status message**. With a status other than `OK` only the status and its message are sent, not the body.
- **Metadata** (tab *Metadata*): the metadata entries that are sent with the answer.

```json
{"orderId": "A-7", "total": {"currency": "EUR", "units": "42"}}
```

The body, the status message and the metadata can use [Expressions](help:expressions) and [Advanced templates](help:advanced-templates). The request is given to them as JSON, so `${BODY_JSON_PATH(expression="$.orderId")}` and `{{jsonPath('$.orderId')}}` read a field of the request, and `header('name')` reads a metadata entry of the call.

### Strategies and statuses

The response strategies of a method are *Random*, *Sequence*, *JSON path* and *Metadata*, see [Response strategies](help:response-strategies). A method is *Mocked*, *Disabled*, *Forwarded*, *Recording*, *Record once* or *Echo*, see [Status: mocked, forwarded, recording, echo](help:status-of-an-operation). The **Forwarded endpoint** of a gRPC method is `host:port` for plain text, or `grpcs://host:port` for TLS.

### What works as for the other kinds

The received requests (request and answer as JSON), a response named by the metadata entry `X-Mock-Scenario`, a response only for your test (the mark of the caller is the metadata entry `mockCaller`), the rules by test data (by a JSON path), simulated faults (`X-Mock-Fault` as a metadata entry; a dropped connection is seen by the client as `UNAVAILABLE`), callbacks, the history, the owner team, the usage, export and import.

### Limits

- A method that takes a stream of requests is not mocked: every call is answered with the status `UNIMPLEMENTED`.
- A mocked method without an enabled mock response answers every call with `UNIMPLEMENTED`.
- The mocks are served without TLS.

## Message queue projects {#message-queue-projects}
keywords: mq, jms, kafka, activemq, artemis, broker, queue, topic, channel, message, publish, send now, JMSReplyTo, correlation id

A message queue project mocks a system that talks through a broker. Castle Mock connects to the broker as a client, reads a queue or a topic, and answers on another one with a mock response. The brokers are the JMS brokers Apache ActiveMQ Artemis and Apache ActiveMQ Classic, and Apache Kafka.

### Set the broker

1. Open the project and press **Broker**.
2. Choose the **Kind**: *JMS: Apache ActiveMQ Artemis*, *JMS: Apache ActiveMQ Classic* or *Apache Kafka*.
3. Fill in the **Address** (for Kafka: **Bootstrap servers**).
4. Fill in **User** and **Password** when the broker asks for them, and press **Save**.

```
JMS:    tcp://broker.example.com:61616
Kafka:  broker1.example.com:9092,broker2.example.com:9092
Kafka with TLS and SCRAM:  ssl://broker1.example.com:9093?mechanism=SCRAM-SHA-512
```

For Kafka, `ssl://` in front encrypts the connection. With a user the login is SASL `PLAIN`; another mechanism is named at the end with `?mechanism=`.

The password is kept on the server, apart from the project. It is not shown again, not exported, not copied to git, not part of a backup file and not written to the log. An imported or restored project is therefore connected only after its password is entered again. The page of the project shows whether the broker is *Connected*, *Connecting*, *Not connected* or *Switched off*, with the reason. A broker that cannot be reached is tried again every half a minute.

### Channels

1. Press **Create channel** and give it a **Name**.
2. **Reads** is the queue or topic whose messages Castle Mock reads. Empty: the channel only sends.
3. **Sends to** is where the answers go. Empty: the channel only reads.
4. For JMS choose the **Kind**: *Queues* or *Topics*. For Kafka both are topics.
5. A new channel is switched off. Open it, press **Update channel** and set the **Status** to *Mocked* to start reading.

The statuses of a channel:

- **Mocked**: a message that is read is answered with a mock response, and the mock responses with a schedule are sent.
- **Echo**: a message is answered with itself.
- **Disabled**: nothing is read and nothing is sent. The messages stay with the broker.

A request that names its own destination for the answer is answered there: `JMSReplyTo` of a JMS message, the header `kafka_replyTopic` of a Kafka record. The answer carries what ties it to its request: for JMS the correlation id of the request (its message id when it has none), for Kafka the header `kafka_correlationId` and, when the mock response has no key of its own, the key of the request.

**Delay the answers** with a **Delay (ms)** in *Update channel* makes every answer wait.

### Mock responses

A mock response of a channel has a **Body**, which is any text (XML, JSON or other), and headers: the properties of a JMS message or the headers of a Kafka record. A JMS property name is a word without spaces or dashes; `JMSType` sets the type of the message. For Kafka there is also a **Key**.

The body can use [Expressions](help:expressions) and [Advanced templates](help:advanced-templates), with the message that was read as the request:

```xml
<orderConfirmed>
  <id>${BODY_XPATH(expression="//order/id/text()")}</id>
  <confirmedAt>${RANDOM_DATE_TIME()}</confirmedAt>
</orderConfirmed>
```

The response strategies of a channel are *Random*, *Sequence*, *XPath*, *JSON path* and *Header*, see [Response strategies](help:response-strategies). A mocked channel without an enabled response reads its messages and answers none.

### Sending without a request

- **Send now** on the page of a mock response sends it to the destination its channel sends to. Press **Update response** first: what is saved is sent.
- **Send every ... seconds** sends it by itself for as long as it is enabled and its channel is mocked. `0` means it is sent only as an answer, or by hand.

### Messages

**Messages** on the page of the project lists every message that was read, with its answer, and every message that was sent without a request. It searches by channel, time, text and XPath or JSON path, see [Received requests](help:received-requests). The owner team, the history with its restore, export and import work as for the other kinds.

### Limits

- Castle Mock reads text messages. A JMS bytes message is read as UTF-8 text, and the other kinds of JMS message as an empty text.
- A Kafka channel answers the records that arrive while it reads, not the ones sent before it was first switched on.
- Not available for message queues: a response only for your test, a response for one request, simulated faults and the rules by test data.
- If no project connects at all, the team that runs Castle Mock may have switched the message queues off (see [Settings of the installation](help:settings-of-the-installation)).

## The address of a mock {#address-of-a-mock}
keywords: url, endpoint, mock url, address, wsdl address, where to call, base url, port, host

The system under test must call Castle Mock instead of the real service. Every page shows the address to use in the field **Address** (for gRPC: *Called on*). Copy it from there into the configuration of the calling system.

### SOAP

The address of a port is the address of Castle Mock, then `/mock/soap/project/`, the id of the project and the **URI** of the port. All operations of a port share this address. Requests are sent with POST.

```
http://castlemock.example.com/castlemock/mock/soap/project/<projectId>/<port URI>
```

The WSDL of the port is served at the same address with `?wsdl`:

```
http://castlemock.example.com/castlemock/mock/soap/project/<projectId>/<port URI>?wsdl
```

**Update port** changes the URI of a port. A GET on the address without `?wsdl` is answered with the status 405.

### REST

The address of a method is the address of Castle Mock, then `/mock/rest/project/`, the id of the project, `/application/`, the id of the application and the URI of the resource:

```
http://castlemock.example.com/castlemock/mock/rest/project/<projectId>/application/<applicationId>/company/42
```

```
curl http://castlemock.example.com/castlemock/mock/rest/project/<projectId>/application/<applicationId>/company/42
```

### gRPC

A gRPC method is called on the host of Castle Mock and the gRPC port, by its full name `package.Service/Method`. See [gRPC projects](help:grpc-projects).

```
castlemock.example.com:9090   shop.v1.OrderService/GetOrder
```

### Message queues

A message queue mock has no address of its own. Castle Mock connects to your broker, and the calling system keeps using its queues and topics. See [Message queue projects](help:message-queue-projects).

## Status: mocked, forwarded, recording, echo {#status-of-an-operation}
keywords: status, mocked, disabled, forwarded, forward, allowed hosts, will not be called, CASTLEMOCK_FORWARD_HOSTS, proxy, recording, record, record once, echo, forwarded endpoint, original endpoint, mock on failure, automatic forward, update status, update endpoint

The status of an operation (SOAP) or a method (REST, gRPC) decides what happens with a request.

- **Mocked**: the request is answered with a mock response, chosen by the response strategy.
- **Disabled**: the request is not answered with a response; the caller gets an error.
- **Forwarded**: the request is sent on to the **Forwarded endpoint**, the real service, and its answer is returned.
- **Recording**: forwarded, and each answer of the real service is also kept as a new mock response.
- **Record once**: forwarded and recorded once; then the status changes to *Mocked* by itself.
- **Echo**: the request is answered with its own body.

### Set the status

1. Open the operation or method and press **Update operation** or **Update method**.
2. Choose the **Status**.
3. For *Forwarded*, *Recording* and *Record once* fill in the **Forwarded endpoint**, the address of the real service.
4. Press **Update**.

To set several at once, select them in the table of the port, resource, application or project and press **Update status** or **Update endpoint**.

```
Status:              Record once
Forwarded endpoint:  https://real-service.example.com/customer/v2
```

If the page shows *This address will not be called* below the field, the team that runs Castle Mock has limited the hosts that mocks may forward to, and this one is not among them. The line below the field lists the allowed hosts. You can still save the address; until the host is allowed, a call to the mock gets an error that says the same. See [Settings of the installation](help:settings-of-the-installation).

### Other settings of an operation or method

- **Automatic forward with no match**: a mocked operation or method whose response strategy finds no matching mock response, and has no enabled default response, forwards the request to the forwarded endpoint instead. A REST method with no enabled mock response at all is not forwarded: it answers with the status 404.
- **Mock on failure** (SOAP and gRPC): when the request is forwarded and the real service fails, the mock answers instead. For SOAP this is an answer of the real service with a status of 500 or higher; for gRPC a server that cannot be reached.
- **Simulate network delay** with **Network delay** in milliseconds: every answer waits that long. See also [Simulating faults](help:simulating-faults).
- **Default response**: used by some response strategies when no response matches, see [Response strategies](help:response-strategies).

A mocked SOAP operation without an enabled mock response answers every request with a fault, unless *Automatic forward with no match* is on. The pages mark it with *No enabled response*.

Recorded responses are new mock responses with the status *Enabled*. Review and rename them after recording.

## Export and import {#export-and-import}
keywords: export, import, download project, upload project, xml, move project, copy project

A project can be saved as one file and loaded into the same or another Castle Mock. The file holds the project with everything in it: ports or applications, operations or methods, mock responses, rules by test data and the owner team.

### Export

1. Open the project.
2. Press **Export project**. The browser downloads a file named with the id of the project and `.xml`.

### Import

1. On *Overview* press **Import project**.
2. Choose the **File** and the **Type** of the project: *REST*, *SOAP*, *gRPC* or *Message queue (JMS, Kafka)*. The type must be the kind of the exported project.
3. Press **Import**.

An imported project keeps the owner team of its file, and gets your team when the file names none. The password of the broker of a message queue project is not in the file: enter it again after the import.

The same with the REST API (see [REST API](help:rest-api)):

```
curl -s -u tester:secret -o project.xml "http://castlemock.example.com/castlemock/api/rest/rest/project/<projectId>/export"
curl -s -u tester:secret -F "file=@project.xml" "http://castlemock.example.com/castlemock/api/rest/rest/project/import"
```

# Responses

## Mock responses {#mock-responses}
keywords: response, create response, body, headers, http status code, enabled, disabled, duplicate, update response, content type

A mock response is one answer that an operation or method can give. An operation or method can have many; the [response strategy](help:response-strategies) chooses one of the enabled ones for each request.

### Create a mock response

1. Open the operation or method and press **Create response**.
2. Give it a **Name** and a **Status** (*Enabled* or *Disabled*) and press **Create**.
3. Open the response. Fill in the **HTTP Status code** and, on the tab **Body**, the body.
4. On the tab **Headers** add the headers of the answer, for example `Content-Type`.
5. Press **Update response**. **Discard changes** puts the page back as it was saved.

Give a response a name that says what it is for, such as *Inactive company*: tests can ask for a response by its name, see [A response for one request](help:a-response-for-one-request).

```
Name:              Inactive company
HTTP Status code:  200
Header:            Content-Type: application/json
```

```json
{"id": 42, "name": "Example Ltd", "active": false}
```

### Enabled and disabled

Only enabled responses are chosen by the response strategy. To change the status of several responses, select them in the table *Mock responses* and press **Update status**. **Duplicate** copies the selected responses, **Delete responses** (on the page of a REST method: **Delete mock response**) deletes them.

Switching a response off changes the answer for everybody who calls the mock. When you need a certain response only for your own test, do not switch the others off: use [A response only for your test](help:a-response-only-for-your-test) or [A response for one request](help:a-response-for-one-request).

### The tabs of a mock response

- SOAP: *Body*, *Headers*, *XPath*, *Callbacks*.
- REST: *Body*, *Headers*, *XPath*, *JSON Path*, *Parameter Queries*, *Header Queries*, *Callbacks*.
- gRPC: *Body*, *Metadata*, *JSON path*, *Metadata queries*, *Callbacks*.
- Message queue: *Body*, the headers or properties, *Expressions* and the queries for the strategy *Header*.

The tabs *XPath*, *JSON Path* and the queries hold what the response strategies compare a request with. **Use Expression** and **Advanced template** make the body dynamic, see [Expressions](help:expressions) and [Advanced templates](help:advanced-templates).

For a REST method, when a request has an `Accept` header, the enabled responses whose `Content-Type` header fits it are preferred. When none fits, all enabled responses are candidates.

## Response strategies {#response-strategies}
keywords: strategy, random, sequence, xpath, json path, jsonpath, query match, parameter query, header query, metadata, default response, match regex, match case, match any, which response

The response strategy of an operation, method or channel chooses one of its enabled mock responses for a request. Set it with **Update operation**, **Update method** or **Update channel**, field **Response strategy**.

### The strategies of each kind

- SOAP: *Random*, *Sequence*, *XPath*.
- REST: *Random*, *Sequence*, *XPath*, *JSON Path*, *Parameter query match*, *Header query match*.
- gRPC: *Random*, *Sequence*, *JSON path*, *Metadata*.
- Message queue: *Random*, *Sequence*, *XPath*, *JSON path*, *Header*.

### What each one does

- **Random**: one of the enabled responses, chosen at random.
- **Sequence**: the enabled responses one after the other, in the order of their names, and then again from the first.
- **XPath**: the first response that has an XPath expression (tab *XPath*) that matches the request. For SOAP the expression is evaluated on the whole SOAP envelope, for REST and message queues on the body.
- **JSON Path**: the first response that has a JSON path (tab *JSON Path*) that matches the body of the request. The path must be one that gives a list, such as the filter `$.order[?(@.id == '42')]`; a path to a single value, such as `$.order.id`, does not work here.
- **Parameter query match** (REST): the first response whose parameter queries (tab *Parameter Queries*) fit the parameters of the request. The parameters are the ones declared in the URI of the resource, for example `{id}`.
- **Header query match** (REST), **Metadata** (gRPC), **Header** (message queue): the first response that has a query that a header, metadata entry or property of the request matches.

With the strategies that compare (all but *Random* and *Sequence*), a request that matches no response gets the **Default response** of the operation, method or channel, when that response is enabled. When there is none, and *Automatic forward with no match* is on, the request is forwarded; otherwise the caller gets an error.

### Queries

A parameter query or header query has a name, a **Query** value and these switches:

- **Match Any**: any value of that parameter or header fits.
- **Match Case**: upper and lower case must be the same. Without it they are ignored.
- **Match Regex**: the query is a regular expression for the whole value.
- **URL Encoded** (parameter queries): the value of the request is URL-encoded before it is compared.

### Examples

An XPath expression on the tab *XPath* of a SOAP response; the response is given when the request has this customer number:

```
//getCustomer[customerNumber='4711']
```

A JSON path on the tab *JSON Path*; the response is given when the order has this id:

```
$.order[?(@.id == '42')]
```

A header query on the tab *Header Queries*, with *Match Regex* on:

```
Header:  X-Tenant
Query:   test-[0-9]+
```

To see which expression matches a request, send the request once and look at it in [Received requests](help:received-requests).

## Expressions {#expressions}
keywords: expression, use expression, random, dynamic, placeholder, ${, faker, uuid, body_xpath, body_json_path, query_string, path_parameter, validate expression

An expression is a placeholder in the body of a mock response that is replaced with a value every time the response is given: a random value, or a value from the request. Expressions are written as `${NAME(argument=value)}`.

### Switch expressions on

1. Open the mock response and tick **Use Expression**.
2. Write expressions in the body.
3. Press **Update response**.

Write the names in capital letters. A text value stands in double quotes, a number is written without quotes, and several arguments are separated by commas. Without *Use Expression* the body is returned exactly as it is written.

**Validate expression** on the page of the response opens a dialog: paste a request under *Request Body* and a text with expressions under *Response Body / Expression*, and **Validate** shows the result.

### Values from the request

- `BODY_XPATH(expression)` gives the value of an XPath in the body of the request: `${BODY_XPATH(expression="//order/id/text()")}`
- `BODY_JSON_PATH(expression)` gives the value of a JSON path in the body of the request: `${BODY_JSON_PATH(expression="$.order.id")}`
- `QUERY_STRING(query)` gives a query parameter of the request, REST only: `${QUERY_STRING(query="status")}`
- `PATH_PARAMETER(parameter)` gives a parameter declared in the URI of the resource, REST only: `${PATH_PARAMETER(parameter="id")}`
- `URL_HOST` gives the host name of the address that was called: `${URL_HOST()}`

A value that the request does not have gives an empty text.

### Random values

- `RANDOM_INTEGER(min, max)` gives a whole number. Both arguments are optional; `max` is the size of the range and `min` is added to the result, so `${RANDOM_INTEGER(min=1, max=100)}` gives 1 to 100.
- `RANDOM_DOUBLE(min, max)` takes `min` and `max` like `RANDOM_INTEGER` and writes a whole number with `.0`: `${RANDOM_DOUBLE(min=1, max=100)}` gives for example `57.0`. Without arguments the number is between 0 and about 2 billion.
- `RANDOM_LONG` gives a large whole number, positive or negative: `${RANDOM_LONG()}`
- `RANDOM_FLOAT` gives a number between 0 and 1: `${RANDOM_FLOAT()}`
- `RANDOM_BOOLEAN` gives `true` or `false`: `${RANDOM_BOOLEAN()}`
- `RANDOM_STRING` gives a text of letters and digits: `${RANDOM_STRING()}`
- `RANDOM_UUID` gives a UUID: `${RANDOM_UUID()}`
- `RANDOM_PASSWORD(min, max)` gives a text of letters and digits to use as a password. Both arguments are optional; `max` is the size of the range and `min` is added to it, so without arguments the text has 5 to 14 characters: `${RANDOM_PASSWORD()}`
- `RANDOM_DECIMAL` gives a decimal fraction between 0 and 1: `${RANDOM_DECIMAL()}`
- `RANDOM_DATE` gives a date in the form `2026-12-31`: `${RANDOM_DATE()}`
- `RANDOM_DATE_TIME` gives a date and time in the form `2026-12-31T23:59:59`: `${RANDOM_DATE_TIME()}`
- `RANDOM_EMAIL(domain, topDomain, min, max)` gives an e-mail address. All arguments are optional; `min` and `max` shape the length of the name: `${RANDOM_EMAIL(domain="example", topDomain="com")}`
- `RANDOM_ENUM(values)` gives one of the listed values: `${RANDOM_ENUM(values=["NEW","PAID","SHIPPED"])}`
- `FAKER(api, locale)` gives realistic test data such as names and addresses. `api` is the call of the data generator, `locale` is optional and `en` by default: `${FAKER(api="name().fullName()")}` or `${FAKER(api="address().city()", locale="de")}`

### Example

```json
{
  "orderId": "${BODY_JSON_PATH(expression="$.order.id")}",
  "confirmation": "${RANDOM_UUID()}",
  "status": "${RANDOM_ENUM(values=["NEW","PAID"])}",
  "contact": "${FAKER(api="name().fullName()")}"
}
```

For conditions, loops, calculations and date formats use [Advanced templates](help:advanced-templates). Both can be used in one body.

## Advanced templates {#advanced-templates}
keywords: template, advanced template, if, else, for, loop, condition, calculate, format date, format number, try the template, {{, xpath, jsonPath, dynamic response

With an advanced template one mock response gives a different body for different requests: parts that appear only on a condition, a part repeated for every element of a list in the request, calculations and formatted dates and numbers. The body is then read as a template with tags between `{{` and `}}`.

### Switch it on

1. Open the mock response and tick **Advanced template**.
2. Write the template in the body.
3. Press **Try the template**, paste a request and press **Try**. The page shows the answer that the body gives for that request, saved or not. Nothing is saved and the mock is not called.
4. Press **Update response**.

A response without *Advanced template* is answered exactly as before, also when its body contains `{{`.

### Examples

A condition gives a part of the body only when it is met:

```
<status>{{if xpath('/Envelope/Body/getCustomer/customerNumber') == '4711'}}BLOCKED{{else if number(xpath('//amount')) > 1000}}CHECK{{else}}OK{{end}}</status>
```

A loop repeats a part for every element of a list in the request:

```
<lines>
  {{for line, n in xpathList('/Envelope/Body/order/line')}}
  <line number="{{n}}">
    <article>{{xpath(line, 'article')}}</article>
    <total>{{round(xpath(line, 'quantity') * xpath(line, 'price'), 2)}}</total>
  </line>
  {{end}}
</lines>
```

A calculation or a format writes a value:

```
{"dueDate": "{{formatDate(addDays(jsonPath('$.order.date'), 14), 'dd.MM.yyyy')}}", "total": "{{formatNumber(jsonPath('$.order.net') * 1.2, '#,##0.00')}}"}
```

### Tags

- `{{if condition}}`, `{{else if condition}}`, `{{else}}` and `{{end}}`.
- `{{for item in list}}` or `{{for item, number in list}}` and `{{end}}`. The number counts from 1.
- `{{expression}}` writes a value.
- `{{! text}}` is a comment.
- A tag of a condition, loop or comment that stands alone on its line leaves no empty line. To write two opening brackets themselves, use `{{'{{'}}`.

### Values of the request

- `xpath('path')` and `jsonPath('path')` give a value of the body.
- `query('name')`, `pathParameter('name')`, `header('name')`, `url()` and `body()` give the other parts of the request.
- `xpathList('path')` and `jsonPathList('path')` give a list for a loop.
- Inside a loop, `xpath(item, 'path')` and `jsonPath(item, '$.path')` give a value of the element, and `{{item}}` writes the element when it is a value itself.

An XPath is written without namespaces and prefixes: `/Envelope/Body/order`. A value that the request does not have is empty.

### Conditions

- The comparisons `==`, `!=`, `>`, `<`, `>=`, `<=`, joined with `and`, `or`, `not` and brackets.
- `empty(value)`, `contains(value, text)`, `startsWith(value, text)`, `endsWith(value, text)`.
- `matches(value, 'pattern')`, a regular expression for the whole value.

Two values are compared as numbers when both are written as numbers, otherwise as texts. Dates in the form `2026-12-31` compare by time. With `==` and `!=` a text is only a number when the other side is one: `xpath('//id') == '0042'` is not met by `42`, but `xpath('//id') == 42` is.

### Numbers, dates and text

- Numbers: `+`, `-`, `*`, `/`, `number(value)`, `round(value, digits)`, `formatNumber(value, '#,##0.00')` with an optional language as third value (`'de'` gives `1.234,50`).
- Dates: `today()`, `now()`, `date(text, 'dd/MM/yyyy')` for a date that is not in the ISO form, `addDays`, `addMonths`, `addYears`, `addHours`, `addMinutes` (a negative number goes back), `formatDate(date, 'dd.MM.yyyy')` with an optional language.
- Text: `concat(a, b, ...)`, `upper`, `lower`, `trim`, `length`, `substring(value, start, length)` (the first character is 1), `default(value, other)`, `count(list)`, `escapeXml(value)`, `escapeJson(value)`.

A value of the request is written as it is. Use `escapeXml` or `escapeJson` when it can contain `<`, `&` or a double quote.

### Good to know

- The expressions `${...}` keep working when *Use Expression* is on as well, in the text outside the tags. Inside a loop they are answered again in every round.
- A template that cannot be read is not saved. The page says the line and the reason, for example `line 4: the if of this line has no {{end}}`.
- A request that the template cannot answer (its body is not XML, a value is not a number or a date) gets the status 500 with the line and the reason as text; a SOAP mock answers with a SOAP fault.
- The loops of one answer make at most 10 000 rounds together, and one answer is at most 10 MB.

## Callbacks {#callbacks}
keywords: callback, webhook, asynchronous, async, accepted, second step, notify, call back, CASTLEMOCK_CALLBACK_HOSTS, allowed hosts

Some services answer a request at once with "accepted" and send the result later, with a request of their own to the caller. A mock response can play that second step: after its answer, the mock calls the URLs of its callbacks by itself, in the background. Callbacks are available for SOAP, REST and gRPC mock responses.

### Add a callback

1. Open the mock response and go to the tab **Callbacks**.
2. Press **Add a callback**.
3. Choose the **Method** (`POST`, `PUT`, `PATCH`, `DELETE` or `GET`) and fill in the **URL**.
4. Fill in **Delay after the answer (ms)**: how long after the answer the callback is sent, up to one hour.
5. Add the headers, one per line as `Name: value`, and the **Body**. A body is not sent with GET.
6. Press **Update response**.

A response can have up to ten callbacks. **Remove this callback** takes one away.

The URL, the headers and the body are filled in from the request like the body of the response: with [Expressions](help:expressions) when *Use Expression* is on, and as a template when *Advanced template* is on. So the callback can carry the id of the request that it belongs to:

```
URL      http://partner.example.com:8080/orders/{{jsonPath('$.orderId')}}/result
Headers  Content-Type: application/json
Body     {"orderId": "{{jsonPath('$.orderId')}}", "status": "DONE", "at": "{{now()}}"}
```

### Allowed hosts

Callbacks go only to the hosts that the administrator of the installation allows. The tab shows the list under *Callbacks may call*. When the tab says that no host is allowed, no callback is sent: ask the team that runs Castle Mock to allow your host (see [Settings of the installation](help:settings-of-the-installation)).

### How a callback is sent

- A callback is sent in the background and does not delay the answer of the mock.
- The delay counts from the moment the answer is ready. With a delay of 0 the callback can reach the other side at the same time as the answer.
- A redirect in the answer to a callback is not followed.
- A callback that still waits when Castle Mock stops is not sent.
- A callback that cannot be called (no URL, a URL that is not http or https, a delay out of range, a template that cannot be read) is refused when the response is saved, with its number and the reason.

### The result

The event of the request shows the result of each callback in the line *Callbacks*: the status and the time, the error when the other side cannot be reached, or the reason why it was not sent. The URL is shown without a user and password and without its query.

```
POST http://partner.example.com:8080/orders/4711/result: status 200 in 35 ms
```

# Testing

## A response only for your test {#a-response-only-for-your-test}
keywords: use for my test, my test, temporary response, caller, mockCaller, one test, without switching off, test environment, stop

When you need one mock response for a test, you do not have to switch the other responses off. Switching off changes the answer for everybody who calls the mock, and a response that is left switched off stays that way. With **Use for my test** only the calls of one caller get the response, for a limited time. Nothing is switched on or off, and everybody else is answered as usual.

This works for SOAP, REST and gRPC, for an operation or method with the status *Mocked*.

### When a system calls the mock for your test

1. Open the operation (SOAP) or the method (REST, gRPC) and press **Use for my test** on the row of the response.
2. Choose the **Caller**, the system that runs your test. *Another caller...* lets you type a mark that is not in the list yet.
3. Choose for how long: *15 minutes*, *1 hour*, *4 hours* or *1 day*.
4. Press **Use for my test** in the dialog, and run the test. Only the calls of that caller get the response.
5. It ends by itself. **Stop** on the page ends it earlier.

The page shows the active ones to everybody under *Responses for one test, active now*, for example: ivan uses *Inactive company* for test-env-3 until 15:00. A disabled response can be used as well.

### How callers are told apart

The calling system puts a mark into the address of the mock, once, in its configuration:

```
http://castlemock.example.com/castlemock/mock/soap/project/<projectId>/<port URI>?mockCaller=test-env-3
```

- The mark is optional. A call without it is answered exactly as before.
- The mark is taken out of the request before a response is chosen. Query matching, parameter queries and a forwarded request do not see it.
- For gRPC the mark is the metadata entry `mockCaller: test-env-3`.
- The dialog lists the callers that were seen on the operation or method since the start of Castle Mock. A caller without a mark is listed by its address as *Calls without a mark from ...*. An address stands for every system on that host, so use the mark where several systems share a host.
- A temporary response applies only to the calls with that mark, or, when it is set for an address, to the calls from that address that have no mark.
- A restart of Castle Mock ends the temporary responses. At most 500 are active at a time.

The name of the parameter can be different on your installation; the dialog shows the real one.

### When you send the request yourself

You need none of this. Add one header to the request, see [A response for one request](help:a-response-for-one-request). The dialog of *Use for my test* shows the header line as well.

The page of an event shows the caller and what chose the response.

## A response for one request {#a-response-for-one-request}
keywords: scenario, scenario header, X-Mock-Scenario, header, name the response, choose response, one request, curl, postman

A request can name the mock response that it wants with the header `X-Mock-Scenario`. Nothing is switched on or off, so everybody else who calls the same mock is answered as before. Use it when you send the request yourself, or when your test tool can add a header.

The page of a mock response shows the header line ready to copy, under **Only for one request**.

```
curl -H "X-Mock-Scenario: Inactive company" http://castlemock.example.com/castlemock/mock/rest/project/<projectId>/application/<applicationId>/company/42
```

- The request is answered with the response of that name of the called method (REST, gRPC) or operation (SOAP).
- A disabled response can be named too.
- Without the header nothing changes: the response strategy decides. A named response does not move a sequence on.
- A name that the method or operation does not have is answered with the reason, a REST 404 or a SOAP fault, and never with another response.
- The name is compared without regard to upper and lower case. A header holds plain characters only, so a name with other letters is sent percent-encoded. The line on the page of the response is already encoded.
- For gRPC the name is sent as the metadata entry `X-Mock-Scenario`.
- It works for a method or operation with the status *Mocked*.

The page of an event shows which response the request asked for (*Asked for the response*) and which one was given (*Given response*).

The name of the header can be different on your installation; the page of the mock response shows the real one.

### Which choice comes first

1. The response that the request names with the header.
2. A temporary response of the caller, see [A response only for your test](help:a-response-only-for-your-test).
3. A rule by test data, see [Responses by test data](help:responses-by-test-data).
4. The response strategy.

## Responses by test data {#responses-by-test-data}
keywords: rule, test data, customer number, value, field, new rule from a received request, responses by test data, match value

When the requests of a test carry their own test data (a customer number, an order type), a rule answers them with a mock response by that value. The rule applies to everybody, and nothing is switched off. You make the rule from a request that the mock received, so you type no XPath or JSON path.

Rules are available for SOAP, REST and gRPC.

### Make a rule

1. Send the request of the test once, or let the system under test send it.
2. Open the operation or the method. Under **Responses by test data** press **New rule from a received request**.
3. Under *A received request* choose the request.
4. Click the field whose value tells the test data apart, for example `Envelope/Body/getCustomer/customerNumber` with the value `4711`.
5. Under *The mock response for this value* choose the mock response.
6. Press **Save the rule**.

```
Field:     Envelope/Body/getCustomer/customerNumber
Value:     4711
Response:  Blocked customer
```

- A request whose field has that value gets that response, also when the response is switched off. Every other request is answered as before.
- An operation or method can have many rules, one per field and value (at most 200). A rule for a field and value that has one already replaces it.
- The fields offered are the elements and attributes of an XML body, the values of a JSON body and the query parameters. The namespace prefixes of XML are ignored.
- The table lists the rules with the field, the value, the response, who made them and when. **Remove** takes one away.
- The rules are kept with the operation or method: they are in the history of the changes and in an exported project.
- If the list of requests is empty, no request was received yet or the received requests are not kept any more. Send one first.

The page of an event shows the rule that chose the response, in the line *Response chosen by*.

## Simulating faults {#simulating-faults}
keywords: fault, delay, slow, timeout, no answer, dropped connection, broken answer, error rate, share of errors, X-Mock-Fault, resilience, network delay, chaos

A mock can play the faults of a real partner, to test how the calling system behaves when the partner is slow, does not answer, cuts the connection or fails now and then. Faults are available for SOAP, REST and gRPC.

### The faults

- **Delay**: the answer comes after a fixed time, or after a random time between two values.
- **No answer**: nothing comes. The connection stays open for a time (at most 300 seconds) and is closed then. Choose more than the timeout of the caller.
- **Dropped connection**: the connection is closed at once, without an answer.
- **Broken answer: an empty body**: the status and the headers of the answer, with an empty body.
- **Broken answer: cut in the middle**: the body is cut in the middle, then the connection is closed.
- **Share of errors**: a percentage of the calls gets a chosen mock response, for example the one with the status 500. The rest is answered as usual.

### For everybody who calls the operation or method

1. Open the operation or method and press **Simulate a fault...**.
2. Choose the **Fault** and fill in its values: *Milliseconds* for a delay (the second field makes it a random time between the two), *Seconds* for no answer, *Percent of the calls* and the response for a share of errors.
3. Choose **Switch off after**: *15 minutes*, *1 hour*, *4 hours*, *1 day* or *No end: until somebody switches it off*.
4. Press **Switch the fault on for everybody**.

While a fault is on, the page says so, with who set it and until when. **Switch the fault off** ends it.

### For one request only

Nothing is set on the page. The request carries a header, and nobody else is affected:

```
X-Mock-Fault: delay=500
X-Mock-Fault: delay=200-800
X-Mock-Fault: no-answer=30
X-Mock-Fault: drop
X-Mock-Fault: empty
X-Mock-Fault: cut
```

```
curl -H "X-Mock-Fault: delay=2000" http://castlemock.example.com/castlemock/mock/rest/project/<projectId>/application/<applicationId>/company/42
```

- A value that is not one of these is answered with the list of what is possible, a REST 404 or a SOAP fault.
- The share of errors has no header: a request that wants the error response names it with `X-Mock-Scenario`.
- The header and the temporary response of a test come before the share of errors, so a test gets the response that it asked for.
- For gRPC the header is sent as a metadata entry, and a dropped connection is seen by the client as the status `UNAVAILABLE`.
- The page of an event shows which fault was played, in the line *Fault played*.

### Limits

- No delay and no silence is longer than 300 seconds.
- At most 20 calls wait at the same time. The next ones are not held, so that the other mocks keep answering.
- A fault with no end is still on after a restart of Castle Mock.
- The fixed delay in the settings of an operation or method (*Simulate network delay*) keeps working and is added to every answer, also next to a fault.

The name of the header can be different on your installation; the dialog shows the real one.

## Received requests {#received-requests}
keywords: received requests, verify, verification, did the system send, count, search, events of a project, xpath search, json path search, retention, keep events, messages, assert

A mock answers, but a test also has to know the other direction: whether the system under test sent the request at all, how often, and with the right content. Castle Mock keeps the received requests as events, and you can search them on a page or from a test.

### Search on the page

1. Open the project and press **Received requests** (for a message queue project: **Messages**).
2. Narrow the search: the operation, method or channel, **From** and **To**, **Status**, **Caller**, **Text in the body**, and **XPath or JSON path** with **Its value**.
3. Press **Search**.
4. **Open** on a line shows the event with the request and the response.

An XPath is written with the plain names of the elements, without namespace prefixes:

```
//customerNumber
```

### Ask from a test

A test asks the same through the REST API, after its action. This asks how often the operation got a request with this number in the last minute:

```
curl -s -u tester:secret "http://castlemock.example.com/castlemock/api/rest/soap/project/<projectId>/event?operationId=<operationId>&from=$(date -d '1 minute ago' +%s%3N)&xpath=//customerNumber&value=12345"
```

```json
{"count": 1, "events": [ ... ]}
```

The test checks `count`: 0 means the request was not sent, 2 means it was sent twice. `events` holds the requests with their bodies, for a check of the content.

- SOAP projects: `/api/rest/soap/project/<projectId>/event` with `portId` and `operationId`.
- REST projects: `/api/rest/rest/project/<projectId>/event` with `applicationId`, `resourceId` and `methodId`.
- Message queue projects: `/api/rest/mq/project/<projectId>/event`.
- Conditions: `from` and `to` (milliseconds, or a date and time like `2026-12-03T10:15:00Z`), `status`, `text` (contained in the body), `jsonPath` or `xpath` with an optional `value`, `header` (`Name` or `Name:value`), `caller`, and `limit` (100 by default, at most 1000).
- `count` is always the whole number of matching requests, also when fewer are returned.

To start a test from zero, send `DELETE` to the same address with `operationId` or `methodId`. It forgets the requests of that one operation or method; the others are not touched.

```
curl -s -u tester:secret -X DELETE "http://castlemock.example.com/castlemock/api/rest/soap/project/<projectId>/event?operationId=<operationId>"
```

### How many events are kept

By default all projects of a kind share one store of the latest 100 events. A project whose tests check the received requests needs more. At the bottom of the page, under **Events kept by this project**, give the project a number of **Events** (up to 10000) and a number of **Days** of its own and press **Save**. Its events are then kept apart from the other projects. Leave both fields empty to use the shared store again.

The values of the headers `Authorization`, `Proxy-Authorization`, `Cookie` and `Set-Cookie` are not kept in an event; the event shows `(hidden)` in their place.

## Events {#events}
keywords: event, log, logs, clear events, request and response, what was sent, debug, why this response

Every request to a mock is stored as an event, with the request and the response. The page *Events*, opened with **Logs** in the menu, lists the latest events of all projects, with the resource name, the type, the start date and the end date. To search the events of one project, use [Received requests](help:received-requests).

Open an event to see:

- the ids of the project and of the operation or method, the start and end date, the URI and the HTTP method;
- under *Request* and *Response*: the body and the headers;
- *Asked for the response*: the response that the request named with the header;
- *Caller*: the mark or the address of the caller;
- *Response chosen by*: what chose the response, for example a rule or a temporary response;
- *Fault played*: the simulated fault;
- *Does not match the definition*: what did not match the WSDL or the definition file;
- *Callbacks*: the result of each callback;
- *Given response*: the name of the mock response that was given.

The lines are shown only when they apply. This is the place to look when a mock gave another response than you expected.

**Clear events** on the page *Events* deletes all events.

Example of what the lines of an event can show:

```
Caller:              test-env-3
Response chosen by:  the header X-Mock-Scenario
Given response:      Inactive company
```

## Checking against the WSDL or the definition {#checking-against-the-definition}
keywords: validate, validation, check, wsdl check, openapi check, schema, contract, warn, refuse, definition files, swagger check, invalid request

A mock answers whatever it is sent, so a test can pass against the mock and fail against the real service. A SOAP project can be checked against its WSDL, and a REST project against its OpenAPI or Swagger file.

### Switch the check on

On the page of the project, choose a value for **Check against the WSDL** (SOAP) or **Check against the definition** (REST):

- **Off** (the default): nothing is checked.
- **Warn**: the request is answered as always. Its event says what did not match.
- **Refuse**: a request that does not match is answered with the reason, and the event is kept too. A SOAP request gets a SOAP fault; a REST request gets the status 400 and a body like this:

```json
{"message": "...", "problems": ["..."]}
```

The page says whether the WSDL or the definition can be used for the check.

### What is checked for SOAP

The element in the SOAP body, against the schemas of the WSDL: that the element is known, that the elements inside it are the expected ones in the expected order, and that the values have the right type and are allowed. SOAP headers and attachments are not checked.

Two cases cannot be checked:

- The WSDL uses schema files that were not uploaded. Upload the WSDL together with its `.xsd` files as one zip archive.
- A binding of the WSDL has the style `rpc`. Only the style `document` is checked.

With *Refuse* and a WSDL that cannot be used, requests are answered and the event says that they were not checked.

### What is checked for REST

That the path and the method are in the definition; the required query parameters and headers; the type and the allowed values of the query, header and path parameters; the content type of the body; and a JSON body against its schema. Bodies in other formats than JSON are not checked.

The page of the project lists the kept **Definition files** with who uploaded them and when. **Delete** removes a kept file; the project itself stays as it is, but its requests are then no longer checked. An upload of a file with the same name replaces the kept one. WADL and RAML files are kept too, but nothing is checked against them. A project keeps up to 20 files of up to 10 MB each.

### Mock responses are checked too

A mock response is checked every time it is saved, whatever the setting of the project. When it does not match, the page lists the problems. The response is saved and answered as it is, because a test sometimes needs a wrong answer on purpose. A SOAP fault is never a problem, and a value that is an expression such as `${RANDOM_INTEGER()}` is not checked. For REST the check is that the status is defined for the method, and the JSON body against the schema of that status.

## A newer WSDL or definition file {#a-newer-definition-file}
keywords: new version, update wsdl, compare, compare with the project, difference, changed operations, upgrade definition, re-upload

When the service gets a new version, you can compare its new WSDL or definition file with the project before you upload it.

1. Open the project, press **Upload** and choose the kind of file.
2. Choose the file under *Upload*.
3. Press **Compare with the project**. Nothing is changed by the comparison.
4. Read the result, then press **Upload** if you want the new file.

The comparison lists:

- the operations (SOAP) or methods (REST) that the file **adds**; the upload creates them;
- the ones that are **not in the file any more**; they stay in the project, with their mock responses, until you delete them;
- the ones that are **described differently**, with what changed;
- the **mock responses that would not match** the file, each with a link to it and with what does not match. The ones that do not match the present definition either are listed apart.

The upload adds what is new and replaces the kept WSDL or definition file. It changes or deletes no operation, method or mock response. For a REST project, an upload for an application that the project already has adds the resources and methods that the application does not have yet.

A WSDL is compared alone or as a zip archive with its schema files. For REST, only OpenAPI and Swagger files are compared. For gRPC the same button compares a newer set of `.proto` files.

The same comparison through the REST API, for a SOAP project:

```
curl -s -u tester:secret -F "file=@customer-v2.wsdl" "http://castlemock.example.com/castlemock/api/rest/soap/project/<projectId>/definition/compare"
```

## Usage of the mocks {#usage-of-the-mocks}
keywords: usage, counter, calls, last called, unused, never called, statistics, cleanup, 30 days

Castle Mock counts the calls of the mocks, so that mocks and projects that nobody calls any more can be found. A mock that nobody edits can still be called every day by tests; the counters tell the difference.

- For every project, port or application, resource, operation or method and mock response it keeps the number of calls and the time of the last call.
- The project list and the tables of the project pages have the columns **Calls, 30 days** and **Last called**. They sort like the other columns: sort by *Last called* to see the unused ones first.
- A mock response that was never given shows 0 and *never*.
- The pages say since when the calls are counted, in the title of the column and in a line above the project list. Read *never* with that date in mind.
- Nothing is deleted automatically.

An administrator finds the list *Unused projects* on the page *System*, see [The page System](help:the-page-system).

The same numbers through the REST API:

```
curl -s -u tester:secret "http://castlemock.example.com/castlemock/api/rest/core/usage/projects"
```

# Team work

## History of the changes {#history-of-the-changes}
keywords: history, audit, who changed, restore, undo, version, compare versions, deleted, bring back, revert

Castle Mock records every change of a project, port or application, resource, operation or method and mock response: who made it, when, what kind of change it was, and the object before and after. It does not matter how the change was made: on the pages, with the REST API or with an import.

### See the history of an object

1. Open the page of the project, port, operation, method or mock response.
2. In the panel **History** at the bottom press **Show the history of this ...**. The changes are listed, the newest first.
3. **View** opens one change with every field *Before* and *After*. Tick **Only the fields that differ** to hide the rest.
4. To compare two versions, select two lines and press **Compare the two selected versions**.

### Restore a version

**Restore this version** in the view of a change puts the object back as it was after that change. A user with the role MODIFIER or ADMIN can do it, and the restore is a change in the history like any other. Only that object is put back, not what is inside it: restoring an operation does not touch its mock responses.

### Bring back what was deleted

On the page of a project, tick **With everything in the project, also what was deleted** to see the changes of the whole project. **Restore** on a line that deleted an object brings it back, together with what was deleted with it: a deleted port comes back with its operations and their mock responses. An object cannot come back while the one that it belongs to is missing; restore that one first.

A deleted project is restored by an administrator, from *Open the latest changes of all projects* on the page *System*.

### Good to know

- The history is kept for a number of days that the installation sets; the panel says how many. The default is 90.
- A save that changes nothing is not recorded.
- A change that a mock call makes by itself, such as a recorded response, is recorded with the user `(mock call)`.

The same through the REST API:

```
curl -s -u tester:secret "http://castlemock.example.com/castlemock/api/rest/core/history/project/soap/<projectId>"
```

## Owner team of a project {#owner-team}
keywords: owner, team, owner team, lock, only the owner team changes this project, protect project, who may change, permission denied, 403

A project can have an owner team, and the owner team can decide that only it changes the project. Nothing changes for a project until its owner team decides so: a project without an owner team, or one whose owner team did not switch the setting on, is changed by every user with the role MODIFIER or ADMIN.

Your team comes from your domain account. A local user has no team. Your profile page shows your team.

### Set the owner

- **A new project** gets your team. The dialog *New project* shows it in the field **Owner team**, where you can change or empty it.
- **An existing project**: a user of the owner team or an administrator changes the owner in the dialog **Update project**.
- **A project without an owner team** gets one from an administrator, see [The page System](help:the-page-system).

### Only the owner team changes this project

This is a checkbox in the dialog *Update project*, off by default. The owner team or an administrator switches it on and off.

While it is on, the other users still see the project, export it and call its mocks. They can still set [a response only for their test](help:a-response-only-for-your-test) and forget the received requests of a method. They cannot change the project or anything in it, switch a fault on, change the events it keeps or restore a version from its history. An administrator always can.

The page of the project shows the owner team and, while the setting is on, who changes the project and the users of the owner team to ask.

### Giving a project away

The owner team sets another team as the owner, with the setting off. The new owner team switches it on itself.

The names of the teams are compared without regard to upper and lower case. The REST API answers a refused change with the status 403 and a body like this:

```json
{"code": "PROJECT_OWNER", "message": "...", "ownerTeam": "Payments"}
```

## Projects in git {#projects-in-git}
keywords: git, repository, review, managed in git, version control, commit, merge request, PROJECT_IN_GIT, read only project

The installation can write a copy of every project to a git repository, so that the mocks can be read, compared and reviewed outside Castle Mock. Whether this is on, and which repository is used, is decided by the team that runs Castle Mock (see [The copy in git](help:the-copy-in-git)).

### The copy

- Every change that you make on the pages becomes one commit, with you as the author and a message that names the project and the object, for example `Changed the SOAP mock response "Shop / OrderPort / GetOrder / Found"`.
- Each project has one folder. The settings of an operation or method are in one file, and every mock response is two files: its settings and its body exactly as it is. So a difference in git shows the real change of a body or of one setting.
- The copy is only written. Change the mocks in Castle Mock, not in the repository; what somebody else pushes to the files of such a project is written over.

```
soap/<project>/<port>/<operation>/operation.xml
soap/<project>/<port>/<operation>/responses/<name>.settings.xml
soap/<project>/<port>/<operation>/responses/<name>.xml
rest/<project>/<application>/<resource>/<method>/method.xml
```

### A project managed in git

An administrator can mark a project as **Managed in git**. Such a project is changed in the repository instead of on its pages:

- What is merged into the folder of the project on the branch is loaded into Castle Mock, with the author of the commit as the user in the history of the project.
- The page of the project says *Managed in git*, with the repository, the branch and the folder. The pages refuse a change, also for an administrator. The REST API answers with the status 403 and the code `PROJECT_IN_GIT`.
- The mocks answer as always.
- The structure of the folder decides where an object belongs: a mock response copied into another `responses` folder belongs to that operation or method. It only needs an id of its own (letters, digits, `-` and `_`).
- A change that cannot be loaded is refused and the project stays as it was, for example a file that is not XML or an id that is used twice. An administrator sees the reason with the file and the commit.

## What's new {#whats-new}
keywords: news, release notes, new version, notice, got it, changes of the version

After login you see once a short notice, *What's new in Castle Mock*, with what the new versions bring: a few lines per feature. **See an example** under a feature opens its section of this help in a new tab.

- **Got it** closes it until a newer version runs.
- The cross closes it until the next login. It is shown once per login: not again in other tabs, after a reload or on the Help page that *See an example* opens.
- If you log in after several versions, you see the notes of all the versions you missed, the newest first.
- The menu entry **What's new** shows the notes again at any time.

Under the notes there can be a text *From the team that runs Castle Mock*, for example whom to ask to allow a host for callbacks.

Example of such a note:

```
To allow a host for callbacks, write to the DevOps team.
```

# REST API

## REST API {#rest-api}
keywords: api, rest api, token, login, bearer, basic auth, swagger, api reference, documentation, automation, script, curl

Everything that the pages do can also be done with the REST API of Castle Mock, for example from a test or a build script. The addresses start with `/api/rest/` after the address of Castle Mock.

### The API reference

The link **REST API** at the bottom of every page (and of the login page) opens the reference with every request, its parameters and the role that it needs. Its address is:

```
http://castlemock.example.com/castlemock/doc/api/rest
```

### Sign in

There are two ways. Both use a Castle Mock user, and the role of the user decides what is allowed.

With HTTP Basic, the name and the password are sent with every request:

```
curl -s -u tester:secret "http://castlemock.example.com/castlemock/api/rest/core/project"
```

With a token: log in once and send the token with the next requests.

```
curl -s -X POST -H "Content-Type: application/json" -d '{"username": "tester", "password": "secret"}' "http://castlemock.example.com/castlemock/api/rest/core/login"
```

```json
{"token": "eyJ...", "username": "tester", "role": "MODIFIER"}
```

```
curl -s -H "Authorization: Bearer eyJ..." "http://castlemock.example.com/castlemock/api/rest/core/project"
```

When the answer of the login has `"passwordChangeRequired": true`, the user still has the password that came with the installation, and every other call answers 403 until a new one is set:

```
curl -s -X PUT -H "Authorization: Bearer eyJ..." -H "Content-Type: application/json" -d '{"password":"a password of your own"}' "http://castlemock.example.com/castlemock/api/rest/core/profile/password"
```

A token is valid for 12 hours, or for the time set with `CASTLEMOCK_LOGIN_HOURS`; log in again when a call answers 401. On an installation with domain accounts, the login takes the optional field `accountType` with the value `LOCAL` or `DOMAIN`:

```json
{"username": "tester", "password": "secret", "accountType": "LOCAL"}
```

Use a local user for scripts, so that they do not depend on a personal domain account.

### The addresses by kind

- `/api/rest/core/...`: projects of all kinds, users, events, history, usage.
- `/api/rest/soap/project/...`: SOAP projects, with `port`, `operation` and `mockresponse` below a project.
- `/api/rest/rest/project/...`: REST projects, with `application`, `resource`, `method` and `mockresponse`.
- `/api/rest/grpc/project/...`: gRPC projects, with `service`, `method` and `mockresponse`.
- `/api/rest/mq/project/...`: message queue projects, with `channel` and `mockresponse`.

## REST API examples {#rest-api-examples}
keywords: curl, example, script, ci, pipeline, list projects, export, count requests, fault api, rule api, template try

These examples use HTTP Basic. Replace `tester:secret`, the host and the ids with your own. The ids are in the address of the page of each object.

List all projects:

```
curl -s -u tester:secret "http://castlemock.example.com/castlemock/api/rest/core/project"
```

Read one REST project, and export it to a file:

```
curl -s -u tester:secret "http://castlemock.example.com/castlemock/api/rest/rest/project/<projectId>"
curl -s -u tester:secret -o project.xml "http://castlemock.example.com/castlemock/api/rest/rest/project/<projectId>/export"
```

Before a test, forget the received requests of a method; after it, count the requests whose body has a certain value:

```
curl -s -u tester:secret -X DELETE "http://castlemock.example.com/castlemock/api/rest/rest/project/<projectId>/event?methodId=<methodId>"
curl -s -u tester:secret "http://castlemock.example.com/castlemock/api/rest/rest/project/<projectId>/event?methodId=<methodId>&jsonPath=$.order.id&value=42"
```

Try an advanced template without saving it:

```
curl -s -u tester:secret -X POST -H "Content-Type: application/json" -d '{"template": "Hello {{upper(body())}}", "body": "ana"}' "http://castlemock.example.com/castlemock/api/rest/core/template/try"
```

Set the check against the WSDL of a SOAP project:

```
curl -s -u tester:secret -X PUT -H "Content-Type: application/json" -d '{"mode": "WARN"}' "http://castlemock.example.com/castlemock/api/rest/soap/project/<projectId>/definition"
```

Other requests that the sections of this help describe:

- A rule by test data: `POST .../operation/<operationId>/rule` (SOAP) or `POST .../method/<methodId>/rule` (REST), and `DELETE .../rule/<ruleId>`.
- Faults: `GET`, `PUT` and `DELETE /api/rest/core/mock/fault`.
- Temporary responses for a test: `GET` and `POST /api/rest/core/mock/temporary`, `DELETE /api/rest/core/mock/temporary/<id>`, and the callers with `GET /api/rest/core/mock/callers`.
- The events kept by a project: `GET` and `PUT /api/rest/core/event/retention/<kind>/<projectId>`.
- The history: `GET /api/rest/core/history/project/<kind>/<projectId>` and `POST /api/rest/core/history/change/<id>/restore`.
- A mock response has the fields `usingExpressions`, `usingAdvancedTemplate` and `callbacks`. A client that does not send `usingAdvancedTemplate` or `callbacks` leaves them as they are.

The API reference has the exact parameters and bodies of each request, see [REST API](help:rest-api).

# Administration

## Users {#users}
keywords: user, new user, create user, role, password, lock, inactive, delete user, admin, account

The page **Users** of the menu is for administrators. It lists the users with their role, status and, with domain accounts, the column *Account* (local or connected to a domain account).

### Create a local user

1. Press **New user**.
2. Fill in **Username**, **Name**, **Email** and **Password**.
3. Choose the **Role**: READER, MODIFIER or ADMIN, and the **Status**.
4. Press **Create**.

Open a user to change it with **Update user** or remove it with **Delete user**. A user that is not active cannot sign in; this also ends a running session.

A new installation has the user `admin` with the password `admin`:

```
Username: admin
Password: admin
```

The first login asks for a new password, at least 8 characters. Until it is chosen, the login opens nothing else: the REST API answers 403 with `"passwordChangeRequired": true`. The mocks answer as always. The team that runs Castle Mock can give the first administrator a password of its own with `CASTLEMOCK_ADMIN_PASSWORD`; then no change is asked for.

### With domain accounts (LDAP)

- No local user can be created. A new user appears at the first login with the domain account, with the role that its groups give.
- Afterwards the role is managed here, on the page of the user.
- Nobody changes the own password in Castle Mock. The password of a local user that is not connected is set by an administrator here; the password of a domain account is changed in the domain.
- See [Login with LDAP or Active Directory](help:ldap-login).

## The page System {#the-page-system}
keywords: system, administration, unused projects, csv, contact, note, owner teams, statistics, memory, java version

The page **System** of the menu is for administrators. At the top it shows the facts of the server: operating system, Java version, memory and the home directory of the data.

- **History of the changes**: *Open the latest changes of all projects* lists all changes with a filter by user, project and date. A deleted project is restored from there with *Restore* on the line that deleted it. See [History of the changes](help:history-of-the-changes).
- **Backup and restore**: *Open backup and restore*, see [Backup and restore](help:backup-and-restore).
- **Projects in git**: *Open projects in git*, see [The copy in git](help:the-copy-in-git).
- **Owner teams of the projects**: *Open the projects without an owner team* lists the projects and sets the owner team on the line of each project with **Save**. Tick *Only the projects without an owner team* to see only those.
- **Response for one test**: how often each way of choosing a response for a test was used (the header, temporary responses, rules by test data), and how often mock responses were still switched off.
- **Unused projects**: the projects with no call for *30 days*, *90 days*, *180 days* or *one year*, with the last call and the last change. **Download as CSV** gives the list as a file. Nothing is deleted here.
- **Contact**: the **Team** and **E-mail** that users ask for an account, a role or help. Press **Save the contact**. It is shown at the bottom of every page and on the login page, so use the address of a team, not of a person.
- **Note in "What's new"**: a text of up to 2000 characters that is shown under the notes of the versions. Press **Save the note**.

Example of a contact and a note:

```
Team:    DevOps
E-mail:  devops@example.com
Note:    To allow a host for callbacks, write to the DevOps team.
```

## Backup and restore {#backup-and-restore}
keywords: backup, restore, download a backup, scheduled backup, zip, disaster, recover, CASTLEMOCK_BACKUP_FOLDER

An administrator makes a backup of everything and restores from it on the page **Backup and restore**, opened from *System*, without access to the server.

### Backup

**Download a backup** gives one zip file: every project in the format of an exported project (the same files that *Import project* reads), the users (their passwords as the hashes they are kept as, never in clear text) and the settings. The received requests, the history of the changes, the login sessions and the passwords of message brokers are not in it.

A part that cannot be read does not stop a backup. It is left out, and the page lists what the last backup left out.

A backup with the users holds their password hashes. Keep such a file where only the administrators can read it. Untick **Include the users** before the download to leave them out of a file that is passed on; a restore from such a file leaves the users as they are.

### Scheduled backup

A scheduled backup is switched on with the environment variable `CASTLEMOCK_BACKUP_FOLDER`, a folder that Castle Mock can write to. `CASTLEMOCK_BACKUP_USERS=false` leaves the users out of these files. The page shows the last one with its time and size, and says when the last one failed. **Write one to the folder now** writes one at once.

```
CASTLEMOCK_BACKUP_FOLDER=/backup
CASTLEMOCK_BACKUP_HOURS=24
CASTLEMOCK_BACKUP_KEEP=7
```

`CASTLEMOCK_BACKUP_HOURS` is the interval (24 by default) and `CASTLEMOCK_BACKUP_KEEP` the number of files kept (7 by default).

### Restore

1. Under *Restore* choose a backup file. The page lists what a restore would do to every project, user and setting of the file: *Will be added*, *Will be replaced* or *The same, left as it is*. Nothing is changed yet.
2. Either tick projects and press **Restore the ... chosen projects**, or press **Restore everything**.
3. Confirm with **Yes, restore**.

- A project that is replaced is replaced with everything in it.
- Nothing that is not in the file is deleted: a project or user that was made after the backup stays.
- *Restore everything* first writes a backup of the current state into the backup folder and says where. Restoring everything from that file undoes the restore.
- A file that is not a backup of Castle Mock, or a backup of a newer format, is refused with the reason.
- Every restored project is in the history of the changes.
- The counters of the usage and the faults that are on are not put back by the page.

## The copy in git {#the-copy-in-git}
keywords: git settings, CASTLEMOCK_GIT_URL, token, branch, push, write every project now, managed in git, repository settings

Castle Mock can write a copy of every project to a git repository. What the users see of it is described in [Projects in git](help:projects-in-git). It is switched on with environment variables:

```
CASTLEMOCK_GIT_URL=https://git.example.com/team/castlemock-projects.git
CASTLEMOCK_GIT_BRANCH=castlemock
CASTLEMOCK_GIT_TOKEN=<access token>
```

- `CASTLEMOCK_GIT_URL`: the address of the repository. Empty (the default): nothing is written.
- `CASTLEMOCK_GIT_BRANCH`: the branch that Castle Mock writes to, `main` by default. It is made when the repository does not have it. Give Castle Mock a branch of its own.
- `CASTLEMOCK_GIT_TOKEN`: an access token with the right to push to the branch. It is never shown, logged or written to the repository.
- `CASTLEMOCK_GIT_USERNAME`: the user name sent with the token, `castlemock` by default.
- `CASTLEMOCK_GIT_DELAY`: the seconds a change waits before it is written, 10 by default.
- `CASTLEMOCK_GIT_POLL`: the seconds between two reads of the branch for the projects that are managed in git, 60 by default.

Only addresses with a token are supported, not SSH keys. A repository with a certificate of an own certificate authority needs that authority in the trust store of Java.

### The page Projects in git

*Open projects in git* on the page *System* shows the repository, the branch, the last commit, the last push, what is waiting and the last error. **Write every project now** writes everything at once.

- A repository that cannot be reached never stops a change. The commits are kept and pushed again every five minutes.
- At every start the projects are compared with the branch, and what differs is written as one commit.
- No secret is written: the user and password inside a forwarding address are replaced with `***`.

### Mark a project as managed in git

In the table *Projects managed in git*, tick **Managed in git** on the line of the project. Castle Mock writes the project once more as it has it, and from then on loads what is merged into its folder on the branch. The pages of the project refuse changes. The table shows the folder, the last change that was loaded, and the reason when a change was refused. Taking the mark away makes it a project as every other one again.

## Login with LDAP or Active Directory {#ldap-login}
keywords: ldap, active directory, domain, sso, directory, groups, CASTLEMOCK_LDAP_URL, team attribute, photo, local users

By default the users are local. The login can be handed over to an LDAP server or Active Directory by setting `CASTLEMOCK_LDAP_URL`. Without it, or with an empty value, nothing changes.

```
CASTLEMOCK_LDAP_URL=ldaps://dc1.example.com:636 ldaps://dc2.example.com:636
CASTLEMOCK_LDAP_BASE=dc=example,dc=com
CASTLEMOCK_LDAP_BIND_DN=cn=castlemock,ou=service,dc=example,dc=com
CASTLEMOCK_LDAP_BIND_PASSWORD=change-me
CASTLEMOCK_LDAP_USER_FILTER=(sAMAccountName={0})
CASTLEMOCK_LDAP_GROUP_FILTER=(member={0})
CASTLEMOCK_LDAP_ROLE_ADMIN=castlemock-admins
CASTLEMOCK_LDAP_ROLE_MODIFIER=castlemock-editors
CASTLEMOCK_LDAP_ROLE_READER=castlemock-readers
```

- `CASTLEMOCK_LDAP_URL`: the address of the server. Several addresses, separated by a space or a comma, are tried in the given order; the next one is used only when the one before it cannot be reached.
- `CASTLEMOCK_LDAP_BASE`: the base DN that all searches start from.
- `CASTLEMOCK_LDAP_BIND_DN` and `CASTLEMOCK_LDAP_BIND_PASSWORD`: the account used to search for users and groups. Without them the searches are anonymous.
- `CASTLEMOCK_LDAP_USER_BASE` and `CASTLEMOCK_LDAP_USER_FILTER`: where and how to find a user. `{0}` is the username; the default filter is `(uid={0})`.
- `CASTLEMOCK_LDAP_GROUP_BASE` and `CASTLEMOCK_LDAP_GROUP_FILTER`: where and how to find the groups of a user. `{0}` is the DN of the user, `{1}` the username; the default filter is `(member={0})`.
- `CASTLEMOCK_LDAP_ROLE_ADMIN`, `CASTLEMOCK_LDAP_ROLE_MODIFIER`, `CASTLEMOCK_LDAP_ROLE_READER`: the names of the groups that give each role, separated by commas.
- `CASTLEMOCK_LDAP_DEFAULT_ROLE`: the role of a user that is in no group that gives a role. Empty: such a user is refused.
- `CASTLEMOCK_LDAP_TEAM_ATTRIBUTE`: the attribute with the team of a user, for example `department`. It is needed for [Owner team of a project](help:owner-team).
- `CASTLEMOCK_LDAP_PHOTO_ATTRIBUTE`: the attribute with the photo of a user, for example `thumbnailPhoto`.
- `CASTLEMOCK_LDAP_LOCAL_USERS`: local users that always log in with their local password, `admin` by default. Use them for scripts and as the way in when the LDAP server cannot be reached, and give them strong passwords.

### How it works

- The password of a domain account is never stored.
- A user that only exists in LDAP gets a Castle Mock user on the first login. The name, e-mail, team and photo follow LDAP at every login.
- The groups give the role at every login. A user that is moved to another group, or taken out of the group of the administrators, has the new role at the next login. A user that is in no group that gives a role any more gets the default role, or is refused when there is none. A role set by hand on the page *Users* stays only as long as no group gives the user a role. The last administrator keeps the role.
- The local users that existed before keep signing in with their local password until they are connected to a domain account. A user with the same username is connected at the first login with the domain account, when the e-mail of the local user and of the domain account have the same name before the `@`. Otherwise the login page offers the connection after a login with the local account.
- After a user is connected, it signs in with the domain account only.
- When no LDAP server can be reached, the local users sign in as always; the connected ones cannot sign in until a server is back. The mocks do not depend on LDAP.
- To switch LDAP off, remove `CASTLEMOCK_LDAP_URL` and start again. A connected user then needs a new password from an administrator.

## Settings of the installation {#settings-of-the-installation}
keywords: environment variable, settings, configuration, CASTLEMOCK_RUN_AS_ROOT, root, user of the container, uid 10001, CASTLEMOCK_CALLBACK_HOSTS, CASTLEMOCK_FORWARD_HOSTS, forward hosts, allowed hosts, CASTLEMOCK_GRPC_PORT, CASTLEMOCK_MQ_ENABLED, CASTLEMOCK_HISTORY_DAYS, CASTLEMOCK_ACCESS_LOG_DAYS, access log, client address, CASTLEMOCK_LOGIN_HOURS, CASTLEMOCK_ACTUATOR_LOGIN, CASTLEMOCK_ADMIN_PASSWORD, first password, login, session, token, header name, hidden headers, docker

These settings are environment variables of the server or container. Only the team that runs Castle Mock can change them, and a change needs a restart.

### Callbacks

`CASTLEMOCK_CALLBACK_HOSTS` is the list of hosts that [Callbacks](help:callbacks) may call, with commas between the hosts. It is empty by default, and then no callback is sent.

```
CASTLEMOCK_CALLBACK_HOSTS=partner.example.com, test-system.example.com:8443, *.test.example.org
```

A name or an address allows that host on every port, `host:port` only that port, `*.domain` everything under the domain, and `*` alone every host.

### The user of the container

In the container image Castle Mock runs as the user `castlemock` (uid 10001), not as root. At the first start after an update the data folder is handed over to this user by itself; the volume and its path stay as they are. Files that are mounted next to it, such as the key for gRPC with TLS, have to be readable for the uid 10001. `CASTLEMOCK_RUN_AS_ROOT=true` runs Castle Mock as root again, as up to version 2.7. When the data folder cannot be handed over, Castle Mock starts as root and the log says so in lines that start with `WARNING`.

### Forwarding

`CASTLEMOCK_FORWARD_HOSTS` is the list of hosts that a method or operation may [forward](help:status-of-an-operation) to, written like the list for callbacks. **It is empty by default, and then every host is allowed.**

```
CASTLEMOCK_FORWARD_HOSTS=real-service.example.com, test-system.example.com:8443, *.test.example.org
```

- It counts for REST, SOAP and gRPC, and for the statuses *Forwarded*, *Recording* and *Record once* and for *Automatic forward with no match*.
- An address is always saved; the list is asked when the mock is called. A call to a host that is not in the list is not sent, and the caller gets an error that names the host, the allowed hosts and this setting: HTTP 502 for REST, a SOAP fault for SOAP, `FAILED_PRECONDITION` for gRPC. *Mock on failure* does not answer in its place.
- Below every *Forwarded endpoint* field the page lists the allowed hosts and warns while an address that is not allowed is typed.
- While the list is set, a redirect of the real service is returned to the caller and not followed.

### Login

`CASTLEMOCK_LOGIN_HOURS` is the number of hours that a login and a token of the REST API stay valid, 12 by default, from 1 to 720. A role or a status that an administrator changes counts at the next request of the user, also in a login that is already open.

`CASTLEMOCK_ACTUATOR_LOGIN=true` makes the metrics for the monitoring ask for a login and hides the details of the health answer from callers who are not logged in. It is off by default. See [Health check and metrics](help:health-and-metrics).

`CASTLEMOCK_ADMIN_PASSWORD` is the password of the user `admin` that a new installation creates. It is read only at the first start, while there are no users yet. Without it the password is `admin`, and the first login has to choose a new one before anything else is open.

### gRPC

`CASTLEMOCK_GRPC_PORT` is the port of the gRPC mocks, 9090 by default. With `0` no gRPC call is answered. `CASTLEMOCK_GRPC_TLS_CERTIFICATE` and `CASTLEMOCK_GRPC_TLS_KEY`, two PEM files, make the port take the calls with TLS; a client then calls without `-plaintext`. In a container the port must be published next to the port of the pages:

```
docker run -d --name castlemock -p 8080:8080 -p 9090:9090 -v castlemock-data:/root/.castlemock <image>
```

### Message queues

`CASTLEMOCK_MQ_ENABLED=false` makes Castle Mock connect to no broker. The message queue projects stay and can be edited.

### History

`CASTLEMOCK_HISTORY_DAYS` is the number of days that the history of the changes is kept, 90 by default. `0` switches the history off.

`CASTLEMOCK_ACCESS_LOG_DAYS` is the number of days that the access log of Tomcat is kept in the container image, 14 by default. The access log has one line per request with the time, the address of the client, the `X-Forwarded-For` value a proxy sent, the method, the path without the query, the status and the time taken, in `/usr/local/tomcat/logs`. The warnings in the log about calls to mocks name the client in the same way.

### Names of the headers and of the caller mark

- `CASTLEMOCK_MOCK_SCENARIO_HEADER`: another name for the header `X-Mock-Scenario`.
- `CASTLEMOCK_MOCK_FAULT_HEADER`: another name for the header `X-Mock-Fault`.
- `CASTLEMOCK_MOCK_CALLER_PARAMETER`: another name for the parameter `mockCaller`. Choose a name that no mocked service uses as a parameter of its own.
- `CASTLEMOCK_EVENT_HIDDEN_HEADERS`: another list of headers whose values are not kept in events.

### Contact

`CASTLEMOCK_CONTACT_NAME` and `CASTLEMOCK_CONTACT_EMAIL` give the contact when the fields on the page *System* are empty. What an administrator types on the page wins.

### Log

Castle Mock writes its log to the standard output. A request to a mock is not logged; it is stored as an event. The level is changed with an environment variable:

```
LOGGING_LEVEL_COM_CASTLEMOCK=DEBUG
```

## Health check and metrics {#health-and-metrics}
keywords: health, monitoring, prometheus, metrics, actuator, liveness, readiness, up, down, CASTLEMOCK_ACTUATOR_LOGIN

Two addresses for the monitoring answer without a sign-in (shown here as in the container image; an installation that is run as a jar has no `/castlemock` in front):

- `/castlemock/actuator/health` gives `{"status":"UP"}` with the HTTP status 200 while Castle Mock can serve, and `DOWN` with 503 when it cannot.
- `/castlemock/actuator/prometheus` gives metrics in the format of Prometheus.

```
curl -fsS http://localhost:8080/castlemock/actuator/health
```

The health is `DOWN` when the data folder cannot be read and written, when the projects cannot be read, or when the disk of the data folder is full. With the LDAP login on, the answer also says for each LDAP server whether it can be reached; that part is information only.

The container image checks this address by itself: every 30 seconds, after a start period of two minutes, it is healthy only with the HTTP status 200 and `"status":"UP"` in the answer, and three failures in a row make the container `unhealthy`. `docker ps` shows the state. If the health address is closed with `MANAGEMENT_ENDPOINTS_WEB_EXPOSURE_INCLUDE`, switch the check off:

```
docker run --no-healthcheck -p 8080:8080 <the Castle Mock image>
```

The metrics of Castle Mock itself:

- `castlemock_mock_calls_seconds_count`, `_sum` and `_max`: the calls of the mocks and the time it took to answer them, with the labels `kind`, `project` (the id) and `result`.
- `castlemock_logins_total`: the sign-ins, with the labels `kind` (`local`, `ldap`) and `result` (`ok`, `refused`).

A scrape job for Prometheus:

```
scrape_configs:
  - job_name: castlemock
    metrics_path: /castlemock/actuator/prometheus
    static_configs:
      - targets: ["castlemock.example.com:8080"]
```

`MANAGEMENT_ENDPOINTS_WEB_EXPOSURE_INCLUDE` sets which addresses are open (`health,prometheus` by default; `health` alone closes the metrics), and `MANAGEMENT_ENDPOINT_HEALTH_SHOW_DETAILS=never` reduces the health answer to its status. Both addresses are open to everybody who can reach Castle Mock. Close them in the proxy in front of Castle Mock when that is too much. `CASTLEMOCK_ACTUATOR_LOGIN=true` closes them without a proxy: the metrics then ask for a login (HTTP Basic with a user of Castle Mock, or a token of the REST API; a user with the role READER is enough), and the health address still answers everybody with its status but shows the details only to a user who is logged in. The health check of the image keeps working. For Prometheus:

```
    basic_auth:
      username: monitoring
      password_file: /etc/prometheus/castlemock.password
```
