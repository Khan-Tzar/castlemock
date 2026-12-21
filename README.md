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
- [Log](#log)
- [Login with LDAP or Active Directory](#login-with-ldap-or-active-directory)
- [Documentation](#documentation)
- [License](#license)

## About

**Castle Mock** can create mocked services based on WSDL, WADL, Swagger and RAML definition files, and on the `.proto` files of gRPC services, and it can answer on the queues and topics of a JMS or Kafka broker. The web-services defined within the files will be mocked automatically by **Castle Mock**. Once the mocks for the web-services are created, they can be configured to mock the service or forward the request to the original endpoint. The response from the forwarded requests can be recorded automatically and used to create new mocked responses.

**Castle Mock** is completely free and open source (Apache License). It is built with Java and the application itself is deployed to an Apache Tomcat server.

## What to Use Castle Mock for and When to Use It

Use **Castle Mock** to mock out RESTful APIs, SOAP web services, gRPC services and message queues (JMS, Kafka) for testing purposes for when either performing system or integration tests. It is recommended to only use **Castle Mock** on an internal network and never be used publically. **Castle Mock** is **NOT** developed or meant for anything else other than for testing purposes.

## Installation

The container image is published on the GitHub Container Registry:

    docker run -d --name castlemock -p 8080:8080 -v castlemock-data:/root/.castlemock ghcr.io/khan-tzar/castlemock:2.8

The volume keeps the projects, users and settings when the container is replaced. The war file can also be built from source (`mvn clean install`, Java 21) and deployed to Apache Tomcat 11.

Upon successful installation and deployment, **Castle Mock** can be accessed from the web browser:

    http://localhost:8080/castlemock
    
This will prompt you the login screen. When logging for the first time use the following credentials: 

    Username: admin 
    Password: admin 

The first login asks for a new password, at least 8 characters, and nothing else is open until it is chosen: the REST API answers 403 with `"passwordChangeRequired": true` to a login that still has the password `admin`. The mocks themselves answer as always. An installation that already has users is not touched.

An installation that is set up by a script has two ways. `CASTLEMOCK_ADMIN_PASSWORD` gives the first administrator its password at the first start, and no change is asked for; it is read only while there are no users yet. Or the script changes the password itself:

```
B=http://localhost:8080/castlemock
T=$(curl -s -H "Content-Type: application/json" -d '{"username":"admin","password":"admin"}' $B/api/rest/core/login | sed 's/.*"token":"\([^"]*\)".*/\1/')
curl -s -X PUT -H "Authorization: Bearer $T" -H "Content-Type: application/json" -d '{"password":"a password of your own"}' $B/api/rest/core/profile/password
```

Upon successful login, you will be able to create SOAP, REST, gRPC and message queue projects. SOAP and REST resources can either be created manually or created by importing resource descriptions, such as WSDL and WADL. All created resources can be mocked multiple times. Each resource can also be configured to have different response strategies, such as random and sequence

### The user of the container

In the container Castle Mock runs as the user `castlemock` (uid 10001), not as root. Whoever gets into Castle Mock gets the rights of this user: the data folder and the unpacked application, and nothing else of the image.

**An update needs nothing from you.** The container still starts as root for one step: the data folder `/root/.castlemock` of an installation that ran as root belongs to root, and only root can hand it over. At the first start after the update the log says:

```
castlemock-entrypoint: the data folder /root/.castlemock is handed over to the user castlemock (uid 10001). This is done once and can take a while for a large folder.
castlemock-entrypoint: done.
castlemock-entrypoint: Castle Mock runs as the user castlemock (uid 10001), not as root.
```

After that root is given up for good, before Tomcat starts. The volume, its path and the `docker run` command stay as they are. The later starts print only the last line.

What to know:

- **A folder of the host** that is mounted as the data folder gets the owner 10001 on the host too. Root on the host reads it as before; a backup script that runs as another user needs the right to read it.
- **Other files that you mount** (the certificate and the key for gRPC with TLS, a truststore) have to be readable for the uid 10001. A key that only root can read is not read any more; the log names the file.
- **Going back** to an older image works: root reads the files of the user. Going forward again hands the new files over once more.
- **If the folder cannot be handed over** (a read-only volume, a network share that does not let root change owners), Castle Mock starts as root as before and the log says so in lines that start with `WARNING`. An update never stops Castle Mock for this.
- **`CASTLEMOCK_RUN_AS_ROOT=true`** runs Castle Mock as root, as the images up to 2.7 did. It is the way back when something cannot be read otherwise; the folder is then not changed.
- **`docker run --user 12345`** (or `runAsUser` in Kubernetes) starts the container without root from the first moment. Nothing is handed over then: the data folder has to be writable for that user already.
- `docker exec` still opens a shell as root, for the administrator of the host. `docker exec -u castlemock` opens one as the user.

## Log

**Castle Mock** writes its log to the standard output, so in a container it is read with `docker logs`. The messages of the application itself (`com.castlemock`) are written from the level INFO: errors, warnings, logins and refused logins, users created from LDAP or connected to an LDAP account. A request to a mock is not logged, it is stored as an event. The warnings about calls to mocks (not a SOAP request, GET on a SOAP mock, no response, a failed call) name the client: the address the call came from and, behind a proxy, the `X-Forwarded-For` value it sent, for example `client: 10.0.0.7 (X-Forwarded-For: 192.0.2.10)`.

Every request, to the mocks and to the application, is also written to the **access log** of Tomcat in the container, one file per day in `/usr/local/tomcat/logs` (`localhost_access_log.YYYY-MM-DD.txt`):

```
2026-12-21 10:17:03.412 +0000 10.0.0.7 "192.0.2.10" POST "/castlemock/mock/soap/project/abc/port" 400 112 3ms
```

The fields are the time, the address of the client, the `X-Forwarded-For` value (`"-"` without one), the method, the path (the query is left out, it can carry keys), the status, the bytes sent and the time taken. Files older than `CASTLEMOCK_ACCESS_LOG_DAYS` days (14 by default) are deleted. Read it with `docker exec <container> tail -f /usr/local/tomcat/logs/localhost_access_log.$(date +%F).txt`, or mount a volume on `/usr/local/tomcat/logs` to keep it outside the container.

The level can be changed with an environment variable, for example `LOGGING_LEVEL_COM_CASTLEMOCK=DEBUG` to see every service call (many lines, for a short investigation only) or `LOGGING_LEVEL_COM_CASTLEMOCK=WARN` for errors and warnings only.

## Login with LDAP or Active Directory

By default the users are local: they are created in **Castle Mock** and log in with a local password. The login can be handed over to an LDAP server or Active Directory. It is switched on by setting `CASTLEMOCK_LDAP_URL`; without it, or with an empty value, nothing changes. One line of the log at the start says which of the two it is: `The LDAP login is on, the server is ...` or `The LDAP login is off`.

| Environment variable | Meaning | Default |
|---|---|---|
| `CASTLEMOCK_LDAP_URL` | Address of the server, for example `ldaps://ldap.example.com:636`. Switches the LDAP login on. An empty value is the same as no value. Several addresses, separated by a space or a comma, are tried in the given order, see *Several LDAP servers*. | not set |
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
| `CASTLEMOCK_LDAP_DEFAULT_ROLE` | The role of a user that is in no group that gives a role: `READER`, `MODIFIER` or `ADMIN`. Empty: such a user is refused. | empty |
| `CASTLEMOCK_LDAP_PHOTO_ATTRIBUTE` | Attribute with the photo of a user, for example `thumbnailPhoto` (Active Directory) or `jpegPhoto`. Empty: no photos. | empty |
| `CASTLEMOCK_LDAP_TEAM_ATTRIBUTE` | Attribute with the team of a user, for example `department`. Empty: no teams. | empty |
| `CASTLEMOCK_ADMIN_PASSWORD` | The password of the user `admin` that a new installation creates. Read only at the first start, while there are no users. Without it the password is `admin` and the first login has to choose a new one | not set |
| `CASTLEMOCK_FORWARD_HOSTS` | The hosts that a forwarded method or operation may call, with commas between them. See "Hosts that a mock may forward to" | not set: every host |
| `CASTLEMOCK_ACCESS_LOG_DAYS` | How many days the access log of Tomcat is kept. See "Log" | `14` |
| `CASTLEMOCK_RUN_AS_ROOT` | `true` runs Castle Mock in the container as root, as up to version 2.7. See "The user of the container" | not set: the user `castlemock` |
| `CASTLEMOCK_LDAP_LOCAL_USERS` | Local users that always log in with their local password, also when LDAP has an account with the same name or cannot be reached | `admin` |

How it works:

- The user is searched with the bind account and then bound with the name and password from the login page. The password is never stored.
- A user that only exists in LDAP gets a local user on the first login. The groups give its role, at the first login and at every later one: a user that is moved to another group gets the role of that group at the next login, and a user that is taken out of the group of the administrators is no administrator any more. A user in no group that gives a role gets the role of `CASTLEMOCK_LDAP_DEFAULT_ROLE`, and is refused when that setting is empty. A role set by hand in the user page of **Castle Mock** stays only as long as no group gives the user a role; as soon as one does, the group decides. The last administrator keeps the role whatever the groups say. Without any group in `CASTLEMOCK_LDAP_ROLE_*` the roles are managed in the user page only. The name and e-mail follow LDAP on every login. Locking the user in the user page keeps the user out.
- A local user keeps working: it signs in with its local password, on the login page and with HTTP Basic on the REST API, whether or not LDAP has an account with the same name. The local password is tried first and is not sent to the LDAP server when it is right. This ends when the user is connected to a domain account, see [below](#moving-the-existing-local-users-to-ldap).
- The users in `CASTLEMOCK_LDAP_LOCAL_USERS` are never connected to a domain account and LDAP is never asked about them. Use them for scripts and as the way in when the LDAP server cannot be reached, and give them strong passwords.
- The login of the REST API, `POST /api/rest/core/login`, takes the optional field `accountType` next to `username` and `password`. `LOCAL` means the local account: LDAP is never asked and the password is not sent to it, also when the name is not a local user. `DOMAIN` means the domain account. The value is read without regard to upper and lower case; any other value is refused with 400. Without the field the login works as described above. The login page sends the choice of the user in this field.
- While LDAP is on, no local user can be created, neither in the user page nor with the REST API (`POST /api/rest/core/user` answers 403). A new user appears at the first login with the domain account. The existing users can still be edited and deleted, and the user page shows for each of them whether it is local or connected to a domain account (column *Account*).
- While LDAP is on, nobody changes the own password: the profile page has no password field and `PUT /api/rest/core/profile` with a password answers 403 with the reason, nothing is saved. Without a password the name and the e-mail are saved as before. The password of a domain account is changed in the domain. The password of a local user that is not connected is set by an administrator in the user page; for a connected user nobody can set one (`PUT /api/rest/core/user/{id}` with a password answers 403).
- The profile page and the page of a user say what kind of account it is: *Local* or *Domain (LDAP)* with the date since when it is connected.
- With `CASTLEMOCK_LDAP_PHOTO_ATTRIBUTE` set, the photo of a user is read from LDAP at every login. It is shown on the profile page, on the page of the user and in the header instead of the user icon. The picture is scaled down to at most 128 pixels and stored as a small JPEG file in `user-photo` of the data directory, so a large photo in LDAP costs nothing later. The pages get it with `GET /api/rest/core/profile/photo` (the own photo) and `GET /api/rest/core/user/{id}/photo` (administrators); both answer 204 when there is no photo.
- With `CASTLEMOCK_LDAP_TEAM_ATTRIBUTE` set, the team of a user is read from LDAP at every login and shown on the profile page, on the page of the user and as a column of the user page. In the REST API it is the field `team` of a user.
- A user without a photo or without a team gets the neutral picture and an empty team, never an error. When the photo or the team is removed in LDAP, it is removed here at the next login of the user. Local users have neither: there is no upload and no field to fill in.
- When the LDAP server cannot be reached, the local users sign in as always; the connected ones cannot sign in until the server is back.
- A login stays valid for 12 hours, or for the number of hours in `CASTLEMOCK_LOGIN_HOURS` (1 to 720). The same goes for a token of the REST API: a script that keeps a token logs in again when it gets 401. A user who is removed from LDAP is refused at the next login, so at the latest after that time. A role or status changed in the user page counts at the next request of the user, also in a login that is already open; to end a running login at once, lock or delete the user in the user page.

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

### Moving the existing local users to LDAP

The local users that existed before LDAP was switched on are not shut out, and nobody has to move on the day LDAP is switched on. A local user keeps signing in with its local password until it is connected to an LDAP account. Connecting is done once and by the user; the user stays the same: the id, the role and the status are kept. The LDAP groups are not needed for this, LDAP only confirms who the user is. A connected user that is in no group that gives a role keeps its role: the groups only count for a user that LDAP creates.

While LDAP is on, the login page offers the choice between *Domain account* (the default) and *Local account*.

**With the domain account.** A user signs in with the username and password of the LDAP account. When a local user with the same username exists, it is connected at once, on one condition: the e-mail of the local user and the e-mail of the LDAP account (`mail`) have the same name before the `@`. The domain of the address is not compared, and capitals do not matter. This keeps an LDAP account that only happens to have the same name away from the user of somebody else. When the condition is not met the login is refused and the log says why; the user then signs in with the local account, or an administrator corrects the e-mail in the user page.

**With the local account, as an offer.** When a local user signs in with the local password and LDAP has an account with the same username, the login page asks whether to connect the two:

1. *Continue with the local account* goes on to the application. Nothing changes, and the question comes again at the next sign in.
2. Or the user gives the username and password of the LDAP account (it may have another name than the local user). When LDAP accepts them, the local user is renamed to the LDAP username and marked as connected.

The same name does not prove the same person, and a shared or technical account has nobody to be connected to. That is why this is never forced. The REST API answers such a login with the token as always, with `"ldapLinkOffered": true` added.

After a user is connected it signs in with the LDAP account, and the local password does not work any more. The user page shows for every user whether it is local or connected, and since when (column *Account*), so the local users are easy to review and to remove over time. The users in `CASTLEMOCK_LDAP_LOCAL_USERS` are never connected and are not asked.

When Active Directory refuses a login because the domain account is locked, its password has expired or must be changed, or the account is disabled or has expired, the login page says so in place of the general message, and the log names the reason. The same holds when a local user is connected to a domain account. Active Directory gives this reason in the text of its answer (error 49 with `data 775`, `532`, `773`, `533` or `701`); another directory does not, and there every refused login stays a wrong name or password. Note that Active Directory answers this way whatever password was typed, so the message also tells somebody who only knows the name that the account is locked.

A refused login is written to the log as a warning with its reason: the user was not found in LDAP, LDAP did not accept the password, the local user is not connected and the e-mail does not match, the user is in no group that gives a role and no default role is set, or the local password of a user with a local login is wrong. With *Local account* the password is not sent to the LDAP server.

An LDAP account can be connected to one user only. When its name is already the name of another user, the request is refused and an administrator has to rename or delete one of the two.

### Switching LDAP off again

Remove `CASTLEMOCK_LDAP_URL` or leave it empty and start again. The users that are not connected sign in with their local password as before, and users can be created again. A connected user has no local password that anybody knows: it was replaced when the user was connected, and the users that LDAP created never had one. Such a user cannot sign in while LDAP is off until an administrator sets a new password for it in the user page. The mark that a user is connected stays, so the user signs in with the domain account again when LDAP is switched back on. A password that was set for a connected user meanwhile stops working then: with LDAP on a connected user signs in with the domain account only.

### History of the changes

**Castle Mock** records every change of a project, port or application, resource, operation or method and mock response: who made it, when, what kind of change it was (created, changed, switched on or off, deleted, imported, restored) and the object as it was stored before and after. It does not matter how the change was made: on the pages, with the REST API or with an import. The user is the **Castle Mock** user that was logged in; what a mock call stores by itself is recorded as `(mock call)`.

- The page of each of these objects has the panel **History** at the bottom. *Show the history* lists the changes, the newest first. *View* opens one change with every field before and after it; the fields that differ are marked. Select two lines and *Compare the two selected versions* shows the two versions next to each other.
- *Restore this version* puts the object back as it was after that change. A user with the role MODIFIER or ADMIN can do it, and the restore is a change in the history like any other. Only that object is put back, not what is inside it: restoring an operation does not touch its mock responses.
- On the page of a project the box *With everything in the project, also what was deleted* shows the changes of the whole project. *Restore* on a line that deleted an object brings it back, together with what was deleted with it: a deleted port comes back with its operations and their mock responses. An object cannot come back while the one that it belongs to is missing; restore that one first.
- Administrators find *Open the latest changes of all projects* on the page *System*: all changes with a filter by user, project and date. A deleted project is restored from there.
- The history is kept for 90 days. `CASTLEMOCK_HISTORY_DAYS` sets another number, and `0` switches the history off. It is in the folder `history` of the data folder, one file per day; the files of older days are deleted at the start and every six hours.
- A save that changes nothing is not recorded, and neither is the counter that the response strategy *Sequence* moves at each call.

The REST API gives the same, for a signed in user:

| Request | Answer |
|---|---|
| `GET /api/rest/core/history/object/{rest\|soap}/{level}/{id}` | The changes of one object. The level is `project`, `application`, `resource`, `method` or `mockresponse` for REST and `project`, `port`, `resource`, `operation` or `mockresponse` for SOAP |
| `GET /api/rest/core/history/project/{rest\|soap}/{projectId}` | The changes of a project and of everything in it |
| `GET /api/rest/core/history/latest?user=&project=&from=&to=&limit=` | The latest changes of all projects, for administrators. `from` and `to` are in milliseconds |
| `GET /api/rest/core/history/change/{id}` | One change with the fields before and after |
| `GET /api/rest/core/history/compare?first={id}&second={id}` | Two versions of one object, field by field |
| `POST /api/rest/core/history/change/{id}/restore` | Restores that version; role MODIFIER or ADMIN |
| `GET /api/rest/core/history/settings` | The number of days and the time of the oldest change |

The history starts with the version that brings it: what was changed before is not in it. The history holds the full objects, so the bodies of the mock responses are in its files like they are in the data folder.

### Owner team of a project

A project can have an owner team, and the owner team can decide that only it changes the project. Nothing changes for a project until its owner team decides so: a project without an owner team, and a project whose owner team did not switch the setting on, is changed by every user with the role MODIFIER or ADMIN, as before. Every existing project starts without an owner team.

- **The team of a user** is read from LDAP at the login (see `CASTLEMOCK_LDAP_TEAM_ATTRIBUTE` above). A local user has no team.
- **A new project** gets the team of the user who creates it. The dialog *New project* shows it in the field *Owner team*, where it can be changed or emptied. A project that is imported keeps the owner team of its file, and gets the team of the user who imports it when the file names none.
- **The owner of an existing project** is set in the dialog *Update project* by a user of the owner team or by an administrator. A project without an owner team gets one from an administrator: the page *Owner teams of the projects*, opened from *System*, lists the projects without an owner team and sets the owner on the line of the project.
- **Only the owner team changes this project** is a checkbox in the dialog *Update project*, off by default, and switched on and off by the owner team or an administrator. While it is on, the other users still see the project, export it and call its mocks, set *a response only for their test* and forget the received requests of a method; they cannot change the project or anything in it, switch a fault on, change the events it keeps or restore a version from its history. An administrator always can.
- **The page of the project** shows the owner team and, while the setting is on, who changes the project and the users of the owner team to ask. A user who tries a change anyway gets the same message, on every page: the REST API answers `403` with `{"code": "PROJECT_OWNER", "message": "...", "ownerTeam": "..."}`.
- **Giving a project away**: the owner team sets another team as the owner, with the setting off. The new owner team switches it on itself.

The names of the teams are compared without regard to upper and lower case.

In the REST API a project has the fields `ownerTeam` and `ownerOnly`. They are given by `GET /api/rest/{rest|soap}/project/<id>` and by the list `GET /api/rest/core/project`, left out when the project has no owner team and the setting is off. `POST /api/rest/{rest|soap}/project` takes `ownerTeam`: without the field the project gets the team of the user, with an empty text it gets none. `PUT /api/rest/{rest|soap}/project/<id>` takes `ownerTeam` and `ownerOnly`: a field that is not sent stays as it is, so a client that sends only the name and the description changes nothing of the owner; an empty `ownerTeam` takes the owner away and the setting with it. `GET /api/rest/core/project/{rest|soap}/<id>/access` tells whether the current user may change the project and set its owner, and `GET /api/rest/core/project/teams` lists the teams.

The owner team and the setting are fields of the project, so every change of them is in the history of the project with the user and the time, and they are part of an exported project. The setting of an imported project comes with the file only when an administrator or a user of the owner team imports it.

### Backup and restore

An administrator makes a backup of everything and restores from it on the page *Backup and restore*, opened from *System*, without access to the server.

- **Download a backup** gives one zip file: every project in the format of an exported project (`projects/rest/<id>.xml`, `projects/soap/<id>.xml`, the same files that *Import project* reads), the users (`users/`, with the passwords as the hashes they are kept as, never in clear text; untick *Include the users* to leave them out, or call `POST /api/rest/core/backup/download?users=false`), the settings (`configuration/`, `settings/`), the other files of the data folder such as the counters of the usage (`files/`), and `backup.json` that lists the content. The received requests, the history of the changes and the login sessions are not in it.
- A part that cannot be read does not stop a backup: a resource of a SOAP project whose WSDL or schema file is missing from the data folder, a project that cannot be exported, a file that is replaced while it is read. It is left out, named in `backup.json` under `leftOut` and in the log as one WARN line, and the page lists what the last backup left out; a restore from such a file shows the list too. The stored objects of projects that no longer exist are not in a backup.
- **A scheduled backup** is switched on with `CASTLEMOCK_BACKUP_FOLDER`, a folder that Castle Mock can write to (in Docker a volume of its own). `CASTLEMOCK_BACKUP_HOURS` is the interval (default 24) and `CASTLEMOCK_BACKUP_KEEP` the number of files kept (default 7). `CASTLEMOCK_BACKUP_USERS=false` leaves the users out of these files. The page shows the last one with its time and size, says when the last one failed, and writes one at once with *Write one to the folder now*.
- **Restore**: choose a backup file. The page lists what a restore would do to every project, user and setting of the file (added, replaced, or the same and left as it is) and changes nothing yet. Then either tick projects and *Restore the chosen projects*, or *Restore everything*; both ask for a confirmation first.
- A backup with the users holds their password hashes: keep the file and the backup folder where only the administrators can read them, and leave the users out of a file that is passed on. A restore from a file without the users leaves the users as they are. The backup that *Restore everything* writes first always has the users.
- A project that is replaced is replaced with everything in it. Nothing that is not in the file is deleted: a project or user that was made after the backup stays.
- *Restore everything* first writes a backup of the current state, `castlemock-before-restore-<time>.zip`, into the backup folder (the folder `backup` of the data folder when none is set), and says where. Restoring everything from that file undoes the restore.
- A file that is not a backup of Castle Mock, or a backup of a newer format, is refused with the reason. A project of the file that cannot be loaded stops the restore with the reason and leaves the project that is here as it was.
- Every restored project is in the history of the changes (deleted and imported, with the user), and the log names the user, the project and the date of the backup.
- The counters of the usage, the faults that are on and the other files under `files/` are for a restore by hand; the page does not put them back.

The data folder is not changed by a backup, and an outside backup that copies the data folder works as before.

The REST API, for an administrator:

| Request | Answer |
|---|---|
| `POST /api/rest/core/backup/download` | Makes a backup and gives the zip file; the header `X-Castlemock-Left-Out` has the number of parts that were left out |
| `POST /api/rest/core/backup/run` | Writes a backup into the backup folder now |
| `GET /api/rest/core/backup` | The schedule and the last backup with its time and size |
| `POST /api/rest/core/backup/plan` (the file as `file`) | What a restore would do, and a `token` that names the uploaded file for one hour |
| `POST /api/rest/core/backup/restore` | `{"token": "...", "everything": true}` or `{"token": "...", "projects": ["rest/<id>", "soap/<id>"]}` |


### Projects in git

Castle Mock can write a copy of every project to a git repository, so that the mocks can be read, compared and reviewed outside Castle Mock. The copy is only written: nothing is loaded from the repository, and the pages, the editing, the export and the import work as before. Only a project that an administrator marks as *managed in git* is loaded from the repository (see below).

It is switched on with the address of the repository:

| Setting | Meaning |
|---|---|
| `CASTLEMOCK_GIT_URL` | The `https://` address of the repository. Empty (the default): nothing is written |
| `CASTLEMOCK_GIT_BRANCH` | The branch that Castle Mock writes to, default `main`. It is made when the repository does not have it. Give Castle Mock a branch of its own |
| `CASTLEMOCK_GIT_TOKEN` | An access token with the right to push to the branch. It is used only for the connection and is never shown, logged or written to the repository |
| `CASTLEMOCK_GIT_USERNAME` | The user name sent with the token, default `castlemock`. GitLab and GitHub accept any name with a token |
| `CASTLEMOCK_GIT_DELAY` | The seconds a change waits before it is written, default 10 |
| `CASTLEMOCK_GIT_POLL` | The seconds between two reads of the branch for the projects that are managed in git, default 60 |

- **One folder per project**, under `rest/` or `soap/`, with the structure of the project inside: `soap/<project>/<port>/<operation>/operation.xml` and `rest/<project>/<application>/<resource>/<method>/method.xml` hold the settings of an operation or a method, and the folder `responses` next to them holds every mock response as two files: `<name>.settings.xml` with its settings and `<name>.xml`, `<name>.json` or `<name>.txt` with the body exactly as it is. A WSDL or a schema file of a SOAP project is in `soap/<project>/resources/`. A difference in git is then the real change of a body or of one setting.
- **One commit per change**, with the Castle Mock user as the author (with the e-mail address of the user when there is one) and a message that names the project and the object, for example `Changed the SOAP mock response "Shop / OrderPort / GetOrder / Found"`. What one step changes in several objects, an import or the deletion of a project, is one commit. What a mock call itself counts (the position in a sequence of responses) is not written.
- **Names**: the folders and files have the names of the objects, with the characters that a file system does not take replaced by `_`. Two objects with the same name in one place are told apart by the id of the second one at the end of its name. A new name moves the folder.
- **No secret is written**: a project has no passwords or tokens of its own, and the user and password inside a forwarding address (`https://user:password@host/...`) are replaced with `***`.
- **A repository that cannot be reached never stops a change.** The commits are kept in the folder `git` of the data folder and pushed again every five minutes. The page says how many are waiting and the last error.
- **At every start** the projects are compared with the branch and what differs is written as one commit of Castle Mock, so that the copy is complete also after a restore or a change of the settings.
- **The branch belongs to Castle Mock.** What somebody else pushes to it stays in the history of the branch, and the files of the projects that are not managed in git are written again as Castle Mock has them. Review and discuss the changes there; change those mocks in Castle Mock.
- The page *Projects in git*, opened from *System* by an administrator, shows the repository, the branch, the last commit, the last push, what is waiting and the last error, and writes everything at once with *Write every project now*. REST API: `GET /api/rest/core/git` and `POST /api/rest/core/git/write`.
- **A project managed in git** is changed in the repository instead of on its pages. An administrator marks it on the page *Projects in git*; Castle Mock then writes it once more as it has it, and from then on reads the branch every `CASTLEMOCK_GIT_POLL` seconds: what was merged into the folder of the project is loaded into Castle Mock, with the author of the commit as the user in the history of the project. Castle Mock does not write that folder any more, and the pages of the project say that it is managed in git and refuse a change (answer 403 with the code `PROJECT_IN_GIT`), also for an administrator; the mocks answer as always. The structure of the folder decides where an object belongs: a mock response copied into another `responses` folder belongs to that operation or method, it only needs an id of its own (letters, digits, `-` and `_`). An address with `***` in place of the user and password keeps the user and password that Castle Mock has. A change that cannot be loaded is refused and the project stays as it was: a file that is not XML or has a value that does not fit its setting, a folder without its `port.xml`, `operation.xml` and the like, a file in a `responses` folder without its settings, an id that is used twice or by another project. The page shows the reason with the file and the commit, until a later commit can be loaded. Taking the mark away makes it a project as every other one again. REST API: `PUT /api/rest/core/git/managed` with `{"kind": "soap", "projectId": "...", "managed": true}`. The marks are kept in the file `git-managed.txt` of the data folder.
- The connection is made by Java: a repository with a certificate of an own certificate authority needs that authority in the trust store of Java. Only `https://` (and `http://`) addresses with a token are supported, not SSH keys.

### Checking against the WSDL or the OpenAPI file

A mock answers whatever it is sent, so a test can pass against the mock and fail against the real
service. A SOAP project can be checked against the WSDL that it was created from. The setting is on the
page of the project, *Check against the WSDL*:

| Setting | A request that does not match the WSDL |
|---|---|
| Off (the default) | Is answered as always. Nothing is checked. |
| Warn | Is answered as always. Its event under *Received requests* says what did not match. |
| Refuse | Gets a SOAP fault (`Client`, in SOAP 1.2 `Sender`) with what did not match. The event is kept too. |

What is checked is the element in the SOAP body, against the schemas of the WSDL: that the element is
known, that the elements inside it are the expected ones in the expected order, and that the values have
the right type and are allowed (numbers, dates, patterns, lists of values, lengths). SOAP headers and
attachments are not checked. A project keeps answering during a check that fails for a reason of its
own: the check never takes an answer away.

A **mock response** is checked every time it is saved, whatever the setting of the project. When it does
not match, the page stays open and lists the problems; the response is saved and answered as it is,
because a test sometimes needs a wrong answer on purpose. A SOAP fault is never a problem, and a value
that is an expression (`${RANDOM_INTEGER()}`) is not checked.

The WSDL has to be usable for the check, and the page says whether it is. Two cases are not:

- The WSDL uses schema files (`<xs:import schemaLocation="types.xsd"/>`) that were not uploaded. Upload
  the WSDL together with its `.xsd` files as **one zip archive** (*Upload* on the page of the project);
  the folders inside the archive are kept, and nothing has to be merged by hand. A zip archive can have
  up to 300 files and 30 MB.
- A binding of the WSDL has the style `rpc`. Only the style `document` is checked.

With *Refuse* and a WSDL that cannot be used, requests are answered and the event says that they were
not checked. A new upload of the WSDL replaces the old one, and the check uses the new files at once.

#### REST projects

A REST project has the same setting, *Check against the definition*, and is checked against its OpenAPI
or Swagger file:

| Setting | A request that does not match the definition |
|---|---|
| Off (the default) | Is answered as always. Nothing is checked. |
| Warn | Is answered as always. Its event under *Received requests* says what did not match. |
| Refuse | Gets the status 400 and `{"message": "...", "problems": ["..."]}`. The event is kept too. |

Checked are: that the path and the method are in the definition; the required query parameters and
headers; the type and the allowed values of the query, header and path parameters; the content type of
the body; and a JSON body against its schema (types, required fields, fields that the schema does not
allow, lists of values, lengths, ranges, patterns, and the formats `date`, `date-time` and `uuid`).
Bodies in other formats than JSON are not checked. The path is the one inside the application of the
mock; the path of a server of the definition (`/v1`) in front of it is accepted too.

A mock response is checked when it is saved: that its status is defined for the method, and its JSON
body against the schema of that status. A value that is an expression is not checked.

The file that a project was created from is **kept with the project** when it is uploaded or linked.
The page of the project lists the kept files with who uploaded them and when; a file can be downloaded
and deleted there. An upload of a file with the same name replaces the kept one, so a newer version of
the definition is used at once. Deleting a kept file changes nothing in the project; its requests are
then no longer checked. WADL and RAML files are kept too, but nothing is checked against them. A project
from before this version has no kept file: upload its OpenAPI or Swagger file again (without *Generate
responses*) and the check can be switched on. A project keeps up to 20 files of up to 10 MB each, in the
folder `rest-definition` of the data folder.

REST API: `GET` and `PUT /api/rest/rest/project/{projectId}/definition`, `GET` and `DELETE
.../definition/file/{fileId}`, and `GET .../method/{methodId}/mockresponse/{responseId}/definition`.

#### A newer WSDL or definition file

Before a newer file is uploaded, it can be compared with the project: choose the file in the *Upload*
dialog of the project and click **Compare with the project**. Nothing is changed by the comparison. It
lists:

- the operations (SOAP) or methods (REST) that the file **adds**; the upload creates them;
- the ones of the project that the file **does not have any more**; they stay in the project, with their
  mock responses, until you delete them;
- the ones that are **described differently**, with what changed: for SOAP the SOAP version, the element
  of the request or the response, and every type, element or group that they are built from (with the
  names that were added and removed); for REST the parameters, the request body and the responses (with
  the properties that were added and removed). Documentation, prefixes and the order of the properties
  are not a change;
- the **mock responses that would not match** the file, each with a link to it and with what does not
  match; the ones that do not match the present definition either are listed apart.

The upload itself is the choice: it adds what is new, replaces the kept WSDL or definition file, and
changes or deletes no operation, method or mock response. For a REST project this is new: an upload for
an application that the project has already now adds the resources and methods that the application
does not have yet (a resource is recognised by its address, a method by its HTTP method); before, such
an upload added nothing. A WSDL is compared alone or as a zip archive with its schema files, as for the
upload. Only OpenAPI and Swagger files are compared. Operations that the kept definition does not
describe, for example in a REST project from before this version, are counted as not compared.

REST API: `POST /api/rest/soap/project/{projectId}/definition/compare` (form field `file`) and `POST
/api/rest/rest/project/{projectId}/definition/compare` (form fields `file` and `definitionType`), by a
Modifier or an Admin.

#### SOAP projects, REST API

REST API: `GET` and `PUT /api/rest/soap/project/{projectId}/definition` (`{"mode": "OFF" | "WARN" | "REFUSE"}`,
set by a Modifier or an Admin), and `GET .../operation/{operationId}/mockresponse/{responseId}/definition`
for the check of a saved mock response. The settings are kept in `definition-checks.json` in the data
folder.

### Simulating faults

A mock can play the faults of a real partner, to test how the calling system behaves when the partner is slow, does not answer, cuts the connection or fails now and then.

| Fault | What the caller gets |
|---|---|
| Delay | The answer after a fixed time, or after a random time between two values |
| No answer | Nothing. The connection stays open for a time (up to 300 seconds) and is closed then. Choose more than the timeout of the caller |
| Dropped connection | The connection is closed at once, without an answer |
| Broken answer, empty | The status and the headers of the answer, with an empty body |
| Broken answer, cut | Half of the body under the length of the whole body, then the connection is closed |
| Share of errors | A percentage of the calls gets a chosen mock response, for example the one with the status 500. The rest is answered as usual |

**On an operation or method**: *Simulate a fault...* on its page. The fault is then played for everybody who calls it, until it is switched off or its time is over (15 minutes up to one day, or no end). While a fault is on, the page says so in red, with who set it and until when.

**For one request only**: nothing is set, the request carries a header, and nobody else is affected:

    X-Mock-Fault: delay=500
    X-Mock-Fault: delay=200-800
    X-Mock-Fault: no-answer=30
    X-Mock-Fault: drop
    X-Mock-Fault: empty
    X-Mock-Fault: cut

- A value that is not one of these is answered with the list of what is possible, a REST 404 or a SOAP fault.
- The share of errors has no header: a request that wants the error response names it with `X-Mock-Scenario`.
- The header and the temporary response of a test come before the share of errors, so a test gets the response that it asked for.
- The page of an event shows which fault was played.
- The fixed delay in the settings of an operation or method (*Simulate network delay*) keeps working as before and is added to every answer; the page shows it next to the fault.
- A delayed or unanswered call holds a thread of the server while it waits. No delay and no silence is longer than 300 seconds, and at most 20 calls wait at the same time; the next ones are not held, so that the other mocks keep answering.
- The faults are kept in `faults.json` of the data folder: a fault with no end is still on after a restart.
- A dropped connection is cut the way of Tomcat. On another server the caller gets an answer that ends too early instead.

`CASTLEMOCK_MOCK_FAULT_HEADER` sets another name for the header. REST API: `GET`, `PUT` and `DELETE /api/rest/core/mock/fault`.

### Checking the requests that a mock received

A mock answers, but a test also has to know the other direction: whether the system under test sent the request at all, how often, and with the right content. Castle Mock keeps the received requests as events, and a test can ask for them.

On the page of a project, **Received requests** opens the search: by operation or method, time, HTTP status, caller, a text in the body, or an XPath or JSON path with its value.

A test asks the same through the REST API, after its action:

    # how often did the operation get a request with this number in the last minute?
    curl -s -u tester:secret "http://castlemock.example.com/castlemock/api/rest/soap/project/<projectId>/event?operationId=<operationId>&from=$(date -d '1 minute ago' +%s%3N)&xpath=//ksvnumber&value=12345"

    {"count": 1, "events": [ ... ]}

The test checks `count`: 0 means the request was not sent, 2 means it was sent twice. `events` holds the requests with their bodies, for a check of the content.

- REST projects: `/api/rest/rest/project/<projectId>/event` with `applicationId`, `resourceId`, `methodId`. SOAP projects: `/api/rest/soap/project/<projectId>/event` with `portId`, `operationId`.
- Conditions: `from` and `to` (milliseconds, or a date and time like `2026-12-03T10:15:00Z`), `status`, `text` (contained in the body), `jsonPath` or `xpath` with an optional `value`, `header` (`Name` or `Name:value`), `caller`, and `limit` (100 by default, at most 1000). `count` is always the whole number of matching requests.
- An XPath is written with the plain names of the elements, without namespace prefixes: `//ksvnumber`.
- To start a test from zero: `DELETE` on the same address with `operationId` or `methodId` forgets the requests of that one operation or method. The others are not touched.

By default all projects of a kind share one store of the latest 100 events, as before. A project whose tests check the received requests needs more: on the page *Received requests* it gets a number of events (up to 10000) and a number of days of its own. Its events are then kept apart and no longer push out, or get pushed out by, the events of other projects. REST API: `GET` and `PUT /api/rest/core/event/retention/{rest|soap}/<projectId>`.

The values of the headers `Authorization`, `Proxy-Authorization`, `Cookie` and `Set-Cookie` are not kept in an event; the event shows `(hidden)` in their place. `CASTLEMOCK_EVENT_HIDDEN_HEADERS` sets another list. Events that were stored before this version keep what they had.

### Usage of the mocks

Castle Mock counts the calls of the mocks, so that projects that nobody calls any more can be found. A mock that nobody edits can still be called every day by tests; the counters tell the difference.

- For every project, port or application, resource, operation or method and mock response it keeps the number of calls, the calls of each of the last 31 days and the time of the last call.
- The project list and the tables of the project pages have two more columns, *Calls, 30 days* and *Last called*. They sort like the other columns: sort by *Last called* to see the unused ones first. A mock response that was never given shows 0 and *never*.
- The counting starts with this version. The pages say since when it counts (the title of the column, and a line above the project list), so that *never* is not read wrongly in the first weeks.
- An administrator finds on the page *System* the projects with no call for 30 days, 90 days, half a year or a year, with the last change, and can download the list as a CSV file.
- The counters are kept in `usage/usage.json` of the data folder. A call only adds to counters in memory; they are written once a minute and when Castle Mock stops, so counting does not slow down the answers. A stop without warning (a killed container) loses at most the last minute.
- Nothing is deleted automatically.

REST API: `GET /api/rest/core/usage/projects`, `GET /api/rest/core/usage/project/{rest|soap}/{projectId}` and, for an administrator, `GET /api/rest/core/usage/unused?days=90` (`&format=csv` for the file).

### A response only for your test

When you need one mock response for a test, you do not have to switch the other responses off. Switching off changes the answer for everybody who calls the mock, and a response that is left switched off stays that way. Two ways give a response to your test only:

**Your test is run by a system that calls the mock** (the usual case):

1. Open the operation (SOAP) or the method (REST) and press **Use for my test** on the row of the response.
2. Choose the caller, the system that runs your test, and for how long: 15 minutes up to one day.
3. Run the test. Only the calls of that caller get the response. It ends by itself, and *Stop* on the page ends it earlier.

The page shows the active ones to everybody: "ivan uses *Inactive company* for test-env-3 until 15:00". Nothing is switched on or off; a disabled response can be used as well.

Castle Mock tells the callers apart by a mark that the calling system puts into the address of the mock, once, in its configuration:

    http://castlemock.example.com/castlemock/mock/soap/project/<id>/<port>?mockCaller=test-env-3

- The mark is optional. A call without it is answered exactly as before.
- The mark is taken out of the request before a response is chosen. Query matching, parameter queries and a forwarded request do not see it.
- The dialog lists the callers that were seen on the operation or method since the start of Castle Mock. A caller without a mark is listed by its address, the one that the proxy in front passes on in `X-Forwarded-For`. An address stands for every system on that host, so use the mark where several systems share a host.
- A temporary response applies only to the calls with that mark, or, when it is set for an address, to the calls from that address that have no mark.
- The temporary responses are kept in memory: a restart of Castle Mock ends them. At most 500 are active at a time.
- `CASTLEMOCK_MOCK_CALLER_PARAMETER` sets another name for the parameter. Choose a name that no mocked service uses as a parameter of its own.

**You send the request yourself**: add one header to it, see the next section. The dialog of *Use for my test* shows the header line as well.

The page of an event shows the caller and what chose the response. An administrator sees on the page *System* how often each way was used, and how often responses were still switched off. REST API: `GET`, `POST` and `DELETE /api/rest/core/mock/temporary`, `GET /api/rest/core/mock/callers`, `GET /api/rest/core/mock/usage`.

### A response for one request only

A request can name the mock response that it wants with the header `X-Mock-Scenario`:

    curl -H "X-Mock-Scenario: Inactive company" http://localhost:8080/castlemock/mock/rest/project/<id>/application/<id>/company/42

- The request is answered with the response of that name of the called method (REST) or operation (SOAP). Nothing is switched on or off, so everybody else who calls the same mock is answered as before.
- A disabled response can be named too. Enabled and disabled stays the choice for the requests without the header.
- Without the header nothing changes: the response strategy of the method or operation decides, as before. A named response does not move a sequence on.
- A name that the method or operation does not have is answered with the reason, a REST 404 or a SOAP fault, and never with another response.
- The name is compared without regard to upper and lower case. A header holds plain characters only, so a name with other letters is sent percent-encoded (`%D0%9D%D0%B5...`). The page of a mock response shows the header line ready to copy.
- The page of an event shows which response the request asked for and which one was given.
- It works for a method or operation with the status *Mocked*. The other statuses (forwarded, recording, echo) do not choose among mock responses.

`CASTLEMOCK_MOCK_SCENARIO_HEADER` sets another name for the header.

### A response by test data

When the requests of a test carry their own test data (a customer number, an order type), a rule answers them with a mock response by that value, for everybody and without switching anything off:

1. Send the request of the test once, or let the system under test send it.
2. Open the operation (SOAP) or the method (REST); under *Responses by test data* press **New rule from a received request**.
3. Choose the request, click the field whose value tells the test data apart (for example `Envelope/Body/getCustomer/ksvnumber = 4711`) and choose the mock response. Castle Mock writes the rule itself; no XPath or JSON path is typed.

- A request whose field has that value gets that response, also when the response is switched off. Every other request is answered as before.
- An operation or method can have many rules, one per field and value (at most 200). A rule for a field and value that has one already replaces it.
- The fields offered are the elements and attributes of an XML body, the values of a JSON body and the query parameters. The XPath ignores the prefixes of the namespaces.
- The page lists the rules with the field, the value, the response and who made them, and *Remove* takes one away. The rules are kept with the operation or method: they are in the history of the changes, in an export, in a backup and in the copy in git.
- The order: a request that names its response with the header (next section) comes first, then a temporary response of its caller, then the rules, then the response strategy.
- The page of an event shows the rule that chose the response. An administrator sees on the page *System* how often rules were made and used.

REST API: `POST .../operation/{operationId}/rule` (SOAP) or `POST .../method/{methodId}/rule` (REST) with `{"source": "XPATH" | "JSON_PATH" | "QUERY_PARAMETER", "path", "label", "value", "mockResponseId"}`, and `DELETE .../rule/{ruleId}`.

### Advanced templates

A mock response can give a different body for different requests without a mock response of its own for every case. Switch on **Advanced template** on the page of the response; the body is then read as a template with tags between `{{` and `}}`. The switch is off for every existing response, and a response without it is answered exactly as before, also when its body contains `{{`.

A condition gives a part of the body only when it is met:

```
<status>{{if xpath('/Envelope/Body/getCustomer/ksvnumber') == '4711'}}BLOCKED{{else if number(xpath('//amount')) > 1000}}CHECK{{else}}OK{{end}}</status>
```

A loop repeats a part for every element of a list in the request, with the values of that element:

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

- **Tags.** `{{if condition}}`, `{{else if condition}}`, `{{else}}`, `{{for item in list}}` or `{{for item, number in list}}` (the number counts from 1), `{{end}}`, `{{expression}}` and the comment `{{! text}}`. A tag of a condition, loop or comment that stands alone on its line leaves no empty line. To write `{{` itself: `{{'{{'}}`.
- **Values of the request.** `xpath('path')`, `jsonPath('path')`, `query('name')`, `pathParameter('name')`, `header('name')`, `url()`, `body()`. A list for a loop: `xpathList('path')`, `jsonPathList('path')`. Inside a loop a value of the element: `xpath(item, 'path')`, `jsonPath(item, '$.path')`, or `{{item}}` when the element is a value itself. An XPath is written without namespaces and prefixes: `/Envelope/Body/order`. A value that the request does not have is empty.
- **Conditions.** `==`, `!=`, `>`, `<`, `>=`, `<=`, `and`, `or`, `not`, brackets, and `empty(value)`, `matches(value, 'pattern')` (a regular expression for the whole value), `contains`, `startsWith`, `endsWith`. Two values are compared as numbers when both are written as numbers, otherwise as texts; dates in the form `2026-12-31` compare by time. With `==` and `!=` a text is only a number when the other side is one: `xpath('//id') == '0042'` is not met by `42`, `xpath('//id') == 42` is.
- **Numbers.** `+`, `-`, `*`, `/`, `number(value)`, `round(value, digits)`, `formatNumber(value, '#,##0.00')` with an optional language as third value (`'de'` gives `1.234,50`).
- **Dates.** `today()`, `now()`, `date(text, 'dd/MM/yyyy')` for a date that is not in the ISO form, `addDays`, `addMonths`, `addYears`, `addHours`, `addMinutes` (a negative number goes back), `formatDate(date, 'dd.MM.yyyy')` with an optional language.
- **Text.** `concat(a, b, ...)`, `upper`, `lower`, `trim`, `length`, `substring(value, start, length)` (the first character is 1), `default(value, other)`, `count(list)`, `escapeXml(value)`, `escapeJson(value)`. A value of the request is written as it is: use `escapeXml` or `escapeJson` when it can contain `<`, `&` or `"`.
- **The expressions `${...}`** keep working when *Use Expression* is on as well: in the text outside the tags, also inside a condition or a loop, where they are answered again in every round.
- **A template that cannot be read** is not saved: the page says the line and the reason, for example `line 4: the if of this line has no {{end}}`. Every function, every name of a loop and every path that is written out is checked then.
- **A request that the template cannot answer** (its body is not XML, a value is not a number or a date) gets the status 500 with the line and the reason as text, for a SOAP mock as a SOAP fault, and the log gets one WARN line.
- **Try the template** on the page of the response shows the answer of the body as it is in the page for a request that you paste, without a save and without a call of the mock.
- **Limits.** The loops of one answer make at most 10 000 rounds together, and one answer is at most 10 MB.

REST API: the field `usingAdvancedTemplate` of a mock response; a client that does not send it leaves the switch as it is. `POST /api/rest/core/template/try` with `{"template", "usingExpressions", "body", "queryParameters", "pathParameters", "headers", "url"}` gives `{"answer"}`, or 400 with the reason.

### Callbacks

Some services answer a request at once with "accepted" and send the result later, with a request of their own to the caller. A mock response can play that second step: it has **callbacks**, calls that the mock makes by itself after its answer. They are on the tab *Callbacks* of the page of a response (SOAP and REST). A response has none until somebody adds one, and is answered exactly as before.

A callback has a method (`POST`, `PUT`, `PATCH`, `DELETE` or `GET`), a URL, headers, a body and a delay after the answer in milliseconds (up to one hour). A response has up to ten of them. The URL, the headers and the body are filled in from the request in the same way as the body of the response: with the expressions `${...}` when *Use Expression* is on, and as a template when *Advanced template* is on. So the callback can carry the id of the request that it belongs to:

```
URL      http://partner:8080/orders/{{jsonPath('$.orderId')}}/result
Headers  Content-Type: application/json
Body     {"orderId": "{{jsonPath('$.orderId')}}", "status": "DONE", "at": "{{now()}}"}
```

Callbacks go only to the hosts that the administrator of the server allows, so that a mock cannot be used to call anything on the network. `CASTLEMOCK_CALLBACK_HOSTS` is the list, with commas between the hosts:

```
CASTLEMOCK_CALLBACK_HOSTS=partner, test-system:8443, *.test.example.org
```

A name or an address allows that host on every port, `host:port` only that port, `*.domain` everything under the domain, and `*` alone every host. The list is empty by default, and then no callback is sent; the tab says so. A redirect in the answer to a callback is not followed.

A callback is sent in the background and does not delay the answer of the mock. The delay counts from the moment the answer is ready, so with a delay of 0 the callback can reach the other side at the same time as the answer. A callback that still waits when the server stops is not sent.

The result of each callback is shown in the event of the request, in the line *Callbacks*, and written to the log as one line: the status and the time, the error when the other side cannot be reached, or the reason why it was not sent. The event and the log show the URL without a user and password and without its query, and never the headers or the body.

```
POST http://partner:8080/orders/4711/result: status 200 in 35 ms
POST http://other/result: not sent: the host other is not in the list of the hosts that callbacks may call (CASTLEMOCK_CALLBACK_HOSTS)
```

A callback that cannot be called (no URL, a URL that is not http or https, a delay out of range, a template that cannot be read) is refused when the response is saved, with its number and the reason. REST API: the field `callbacks` of a mock response, a list of `{"method", "url", "headers": [{"name", "value"}], "body", "delay"}`; a client that does not send the field leaves the callbacks as they are. `GET /api/rest/core/mock/settings` gives the allowed hosts as `callbackHosts`.

### gRPC projects

Besides SOAP and REST projects there are **gRPC projects**. The mocks are made from the `.proto` files of the service: on the page of a new gRPC project, *Upload .proto files* takes one or several `.proto` files, or a zip archive that keeps their folders. Files that import each other must come together; the well-known types of Google (`google/protobuf/...`) are already there. Files that are uploaded without their folders are put where the imports of the other files look for them. An upload that cannot be read is refused with the file, the line and the reason, and the project stays as it was. Before the upload, *Compare* shows which services and methods a newer set of files adds, removes or changes.

Each `service` of the files becomes a service of the project, each `rpc` a method, and each method can have several mock responses, as an operation of a SOAP project has.

The gRPC mocks are served on a port of their own, in plain text or, with a certificate, with TLS. The page of a project, a service and a method shows the address and whether it is TLS, and the page of a method a ready `grpcurl` command:

| Setting | Meaning |
|---|---|
| `CASTLEMOCK_GRPC_PORT` | The port of the gRPC mocks, default 9090. With `0` no gRPC call is answered |
| `CASTLEMOCK_GRPC_TLS_CERTIFICATE` | A PEM file with the certificate of the server, followed by its chain. Together with the key it makes the gRPC port take the calls with TLS. Empty: plain text |
| `CASTLEMOCK_GRPC_TLS_KEY` | A PEM file with the private key of the certificate, in the PKCS#8 form (`-----BEGIN PRIVATE KEY-----`), without a password |

    docker run -d --name castlemock -p 8080:8080 -p 9090:9090 -v castlemock-data:/root/.castlemock ghcr.io/khan-tzar/castlemock:2.8

A call is answered by the method with its full name, `package.Service/Method`. When several projects have a service with the same name, the oldest project answers; a caller chooses another one with the metadata entry `x-mock-project`, whose value is the name or the id of the project.

A mock response has:

- a **body** in JSON, in the form that protobuf defines for JSON (`{"orderId": "A-7", "total": {"currency": "EUR", "units": "42"}}`). The page of the response says whether the saved body matches the type of the answer and what does not fit; a call that would get a body that does not fit is answered `INTERNAL` with the reason. For a method that answers with a stream the body is a JSON list, and each element is sent as one message;
- a **status**: `OK`, or one of the other gRPC status codes (`NOT_FOUND`, `PERMISSION_DENIED`, ...) with a text. With a status other than `OK` no body is sent;
- **metadata** that are sent with the answer.

The body, the text of the status and the metadata can use the expressions and the advanced templates; the request is given to them as JSON, so `${BODY_JSON_PATH(expression="$.orderId")}` and `{{jsonPath('$.orderId')}}` read a field of the request, and `header('name')` reads a metadata entry of the call.

The response strategies of a method are *Random*, *Sequence*, *JSON path* (the first response with a JSON path that matches the request) and *Metadata* (the first response with a metadata query that the call matches: a name and a value, compared exactly, without regard to case or as a regular expression). With the last two, a call that matches nothing gets the default response of the method.

A method is *Mocked*, *Disabled*, *Forwarded* to a real server, *Recording* (forwarded, and each answer is kept as a new mock response), *Record once* or *Echo*. The address of the real server is `host:port`, or `grpcs://host:port` for TLS. *Mock on failure* answers from the mock when the real server cannot be reached.

What works for the other kinds of project works for a gRPC project in the same way: the events with the request and the answer as JSON, the response named by the metadata entry `X-Mock-Scenario`, a response only for your test (the mark of the caller is the metadata entry `mockCaller`), a response for one request, the rules by test data (by a JSON path), simulated faults (`X-Mock-Fault` as metadata; a dropped connection is seen by the client as `UNAVAILABLE`), callbacks, the history of the changes, the owner team, backup and restore, the copy in git, the usage, export and import.

With the two TLS settings the port takes only TLS calls; a client then calls without `-plaintext`. Mount the two files into the container read-only. When only one of the two is set, or a file cannot be read, the gRPC mocks stay off and the log says why: the port does not fall back to plain text. The clients are not asked for a certificate (no mutual TLS).

Not there yet: a method that takes a stream of requests is answered `UNIMPLEMENTED`; server reflection is not offered, so a client needs the `.proto` files.

REST API: `/api/rest/grpc/project/...`, with `service`, `method` and `mockresponse` below a project. `POST /api/rest/grpc/project/{id}/proto/file` (multipart, `file` once or several times, `generateResponse`) uploads the files, `GET .../definition` lists them, `POST .../definition/compare` compares a newer set, and `GET /api/rest/grpc/server` gives the port.

### Message queue projects

A fourth kind of project mocks what talks through a **message queue**: Castle Mock connects to a broker as a client, reads a queue or a topic, and answers on another one with a mock response. The brokers are the JMS brokers **Apache ActiveMQ Artemis** and **Apache ActiveMQ Classic**, and **Apache Kafka**.

The **broker** is a setting of the project (*Broker* on its page): the kind, the address, and a user with a password when the broker asks for them.

| Kind | Address |
|---|---|
| ActiveMQ Artemis, ActiveMQ Classic | The URL of the broker, `tcp://broker.example.com:61616` |
| Kafka | The bootstrap servers, `broker1:9092,broker2:9092`. With `ssl://` in front the connection is encrypted. With a user the login is SASL `PLAIN`; another mechanism is named at the end, `?mechanism=SCRAM-SHA-512` |

The password is kept on the server in a file of its own (`mq/secret` in the data folder, readable by the owner only) and not in the project. It is never shown again on a page or returned by the REST API, it is not part of an export, of the copy in git, of the history or of a backup file, and it is not written to the log. An imported or restored project is therefore connected only after its password is entered again. The page of the project shows whether the broker is connected, and the reason when it is not; a broker that cannot be reached is tried again every half a minute.

A project has **channels**. A channel has a destination that it *reads*, a destination that it *sends to*, or both; for JMS the two are queues or topics, for Kafka they are topics. A new channel is switched off. Its statuses are *Mocked* (a message that is read is answered with a mock response), *Echo* (answered with itself) and *Disabled* (nothing is read, the messages stay with the broker).

An answer goes to the destination the channel sends to. A request that names its own destination for the answer is answered there: `JMSReplyTo` of a JMS message, the header `kafka_replyTopic` of a Kafka record. The answer carries what ties it to its request: for JMS the correlation id of the request (its message id when it has none), for Kafka the header `kafka_correlationId` and, when the mock response has no key of its own, the key of the request. A channel that sends nowhere and gets a request without such a destination only reads.

A **mock response** has a body, which is any text (XML, JSON, ...), and headers: the properties of a JMS message (their names are words without dashes; `JMSType` sets the type of the message) or the headers of a Kafka record; for Kafka also a key. The body can use the expressions and the advanced templates, with the message that was read as the request: `${BODY_XPATH(expression="//order/id/text()")}`, `${BODY_JSON_PATH(expression="$.amount")}`, `header('name')`.

The response strategies of a channel are *Random*, *Sequence*, *XPath* and *JSON path* (the first response with an expression that matches the message) and *Header* (the first response with a query that a property or header of the message matches). With the last three, the default response of the channel is given when nothing matches. A mocked channel without an enabled response reads its messages and answers none.

A mock response can also be **sent without a request**: *Send now* on its page sends it to the destination its channel sends to, and *Send every ... seconds* sends it by itself for as long as it is enabled and its channel is mocked. A channel with only a destination to send to is a channel that only publishes.

Every message that is read, with its answer, and every message that is sent without a request is an **event**: *Messages* on the page of the project lists them and searches them by channel, time, text and XPath or JSON path, and the retention of the events works as for the other kinds. An owner team, the history with its restore, the copy in git and the backup work for a message queue project in the same way.

Castle Mock reads text messages; a JMS bytes message is read as UTF-8 text, and the other kinds of JMS message as an empty text. A Kafka channel answers the records that arrive while it reads (consumer group `castlemock-<project id>`), not the ones sent before it was first switched on. Not there: the responses for one test or one caller, the simulated faults and the rules by test data of the HTTP kinds, other brokers (RabbitMQ, IBM MQ), and Avro or protobuf payloads.

| Setting | Meaning |
|---|---|
| `CASTLEMOCK_MQ_ENABLED` | `false`: Castle Mock connects to no broker; the projects stay and can be edited |

REST API: `/api/rest/mq/project/...`, with `channel` and `mockresponse` below a project. `PUT /api/rest/mq/project/{id}/broker` sets the broker (`brokerType` `ARTEMIS`, `ACTIVEMQ` or `KAFKA`, `brokerUrl`, `brokerUser`, `brokerPassword`; without `brokerPassword` the kept password stays, an empty one takes it away), `GET .../broker/status` tells the state of the connection, `POST .../channel/{channelId}/mockresponse/{responseId}/publish` sends a mock response now, and `GET /api/rest/mq/project/{id}/event` searches the messages.

### Hosts that a mock may forward to

A method or operation with the status *Forwarded*, *Recording* or *Record once*, or with *Automatic forward with no match*, sends the calls it gets on to the **Forwarded endpoint**. Whoever may change a project names that address, so a mock can be made to call anything that the server reaches, an internal system included. `CASTLEMOCK_FORWARD_HOSTS` limits it to a list of hosts, with commas between them:

```
CASTLEMOCK_FORWARD_HOSTS=real-service.example.com, test-system:8443, *.test.example.org
```

| In the list | What it allows |
|---|---|
| `real-service.example.com` | that host on every port |
| `test-system:8443` | that host on the port 8443 only |
| `*.test.example.org` | every host under `test.example.org` (not `test.example.org` itself) |
| `10.20.30.40` | that address |
| `*` | every host; the pages then say so |

- **Empty or not set, which is the default: every host is allowed, as before.** Nothing changes for an installation until somebody sets the list.
- It counts for REST, SOAP and gRPC projects alike. For gRPC the address is `host:port`.
- The list is asked at the moment of the call, not when the address is saved. An address is always saved as it was written, also by an import or a restore, and a change of the list counts at once for every project.
- A call to a host that is not in the list is not sent. The caller of the mock gets an error with the reason (HTTP 502 with the reason as text for REST, a SOAP fault with the reason for SOAP, `FAILED_PRECONDITION` with the reason for gRPC), and the same line is in the log:

  ```
  Castle Mock does not forward to the host internal.local: it is not in the list of the hosts that mocks may forward to. Allowed: real-service.example.com, test-system:8443, *.test.example.org. The team that runs Castle Mock adds a host to the setting CASTLEMOCK_FORWARD_HOSTS.
  ```

  *Mock on failure* does not answer in its place: the address has to be put right or the host allowed.
- While the list is set, a redirect of the real service is given back to the caller as it is and not followed, because it could lead to a host that is not allowed.
- The pages help: below every *Forwarded endpoint* field stands the list of the allowed hosts, and a warning appears while you type an address that is not allowed. The page of a method or operation shows the same warning next to an address that is already saved.
- `GET /api/rest/core/mock/forward/check?endpoint=http://host/path` answers `{"allowed": false, "limited": true, "hosts": [...], "message": "..."}` for a script that wants to ask before it saves.
- The log says at every start which hosts are allowed.

The list is for forwarding only. Callbacks have their own list, `CASTLEMOCK_CALLBACK_HOSTS`, which is empty until it is set.

### Health check and metrics

Two addresses for the monitoring answer without a sign-in:

| Address | What it gives |
|---|---|
| `/castlemock/actuator/health` | `{"status":"UP"}` with the HTTP status 200 while Castle Mock can serve, `DOWN` with 503 when it cannot |
| `/castlemock/actuator/prometheus` | Metrics in the format of Prometheus |

The health is `DOWN` when the data folder cannot be read and written (`dataFolder`), when the projects cannot be read (`mocks`), or when the disk of the data folder is full (`diskSpace`). With the LDAP login on, `ldapServers` says for each server whether it can be reached. That part is information only and is always `UP`: the mocks and the local users work without LDAP, and a restart of Castle Mock does not bring an LDAP server back.

The image has this health check built in (`HEALTHCHECK` in the `Dockerfile`): every 30 seconds after a start period of two minutes it asks the health address and is healthy only with the HTTP status 200 and `"status":"UP"` in the answer; three failures in a row make the container `unhealthy`. `docker ps` shows `(healthy)` and `docker inspect` the last answers. When `MANAGEMENT_ENDPOINTS_WEB_EXPOSURE_INCLUDE` leaves `health` out, the check fails: switch it off then with `--no-healthcheck` or `healthcheck: disable: true`.

Docker compose can set other times:

    services:
      castlemock:
        image: ghcr.io/khan-tzar/castlemock:2.8
        healthcheck:
          test: ["CMD", "curl", "-fsS", "http://localhost:8080/castlemock/actuator/health"]
          interval: 30s
          timeout: 5s
          retries: 3
          start_period: 2m

The metrics of Castle Mock itself:

| Metric | Labels | Meaning |
|---|---|---|
| `castlemock_mock_calls_seconds_count`, `_sum`, `_max` | `kind` (`REST`, `SOAP`), `project` (the id), `result` | The calls of the mocks and the time it took to answer them |
| `castlemock_logins_total` | `kind` (`local`, `ldap`), `result` (`ok`, `refused`) | The sign-ins |

`result` of a call is the status of the method or operation that answered (`mocked`, `forwarded`, `recording`, `record_once`, `echo`, `disabled`), `no_response` when the mock has no response for the request, or `fault` when the call ended with an error. The label `project` holds the id of a project, and only for a call that reached a method or an operation of it; a call for an id or a path that does not exist is counted under `unknown`, so that made-up addresses do not create new series. No name, path or value of a request is a label. Next to these come the usual values of the Java runtime, Tomcat and the HTTP requests (`jvm_*`, `tomcat_*`, `process_*`, `http_server_requests_*`).

A scrape job for Prometheus:

    scrape_configs:
      - job_name: castlemock
        metrics_path: /castlemock/actuator/prometheus
        static_configs:
          - targets: ["castlemock.example.com:8080"]

Nothing else of the actuator is opened. `MANAGEMENT_ENDPOINTS_WEB_EXPOSURE_INCLUDE` sets which addresses are (`health,prometheus` by default; `health` alone closes the metrics), and `MANAGEMENT_ENDPOINT_HEALTH_SHOW_DETAILS=never` reduces the health answer to its status. Both addresses are open to everybody who can reach Castle Mock: the health answer names the data folder and the LDAP servers, the metrics name the ids of the projects. Close them in the proxy in front of Castle Mock when that is too much. `CASTLEMOCK_ACTUATOR_LOGIN=true` closes them without a proxy: the metrics then ask for a login (HTTP Basic with a user of Castle Mock, or a token of the REST API; a user with the role READER is enough), and the health address still answers everybody with its status but shows the details only to a user who is logged in. The health check of the image keeps working. For Prometheus:

```
    basic_auth:
      username: monitoring
      password_file: /etc/prometheus/castlemock.password
```

### Contact of the team that runs Castle Mock

An administrator sets the name of the team and an e-mail address on the page *System*, under *Contact*. Both are optional. When one of them is set, every page shows `Contact: <team>, <address>` at the bottom, and so does the login page. A user with the role READER also reads there whom to ask for more rights.

The contact is kept in the file `contact.properties` of the data folder and survives a restart and a new version. `CASTLEMOCK_CONTACT_NAME` and `CASTLEMOCK_CONTACT_EMAIL` give the value of a field that is empty on the page; what an administrator types on the page wins. The address is read by everybody who can open the login page, so use the address of a team, not of a person.

### What's new after login

After login every user sees once a short notice with what the new versions bring: a few lines per feature and a link *See an example* that opens the section of the [Help page](#help-inside-castle-mock) in a new tab. *Got it* closes it until a newer version runs; the cross closes it until the next login. It is shown once per login, not again in other tabs or after a reload, and never on the Help page, so the tab that *See an example* opens shows the help alone. A user who logs in after several versions sees the notes of all the versions they missed, newest first, and a user who has never closed it sees all the notes there are. The menu entry *What's new* (the gift) shows the notes again at any time. The notice is only on the pages: the REST API and the mocks never show it.

The text of each version comes with the image (`web/web-core/src/main/resources/castlemock/whats-new.json`, one entry per version, added in its release; the link of an item is the id of a section of `help.md`). An administrator can add a local note on the page *System*, under *Note in "What's new"*, for example who to ask to allow a host for callbacks; it is shown as plain text under the notes, up to 2000 characters. The note and the version that each user closed last are kept in the file `whats-new.properties` of the data folder, which is part of the backup.

### Help inside Castle Mock

The menu entry *Help* (the question mark) opens the help of the running version: a section for every feature with what it does, how to set it up and an example to copy, a table of contents and a search field that keeps the sections with all the typed words. Every section has an address of its own (`/castlemock/#/web/help/callbacks`), so a link to it can be sent to a colleague. The help comes with the image and needs no internet; it is read by every user who is logged in.

The pages that users see have no links to outside sites: *See an example* in *What's new*, *How it works* of *Use for my test* and the hints of the pages open the Help. Only the page *System*, for administrators, names where the source code is.

The text is one file, `web/web-core/src/main/resources/castlemock/help.md`. A line `# Group` starts a group of the table of contents and a line `## Title {#id}` a section; a line `keywords: ...` right after it adds words for the search. The page shows a small part of markdown: paragraphs, `###` headings, lists, fenced code blocks, `code`, **bold**, *italic* and links to other sections written as `[text](help:id)`. A feature that is added or changed gets its section there in the same change; a unit test checks that the ids are unique, that every link leads to a section and that the file names no outside address.

### Several LDAP servers

`CASTLEMOCK_LDAP_URL` takes a list of addresses, separated by a space or a comma. `CASTLEMOCK_LDAP_BASE` is added to each of them:

    CASTLEMOCK_LDAP_URL: ldaps://dc1.example.com:636 ldaps://dc2.example.com:636
    CASTLEMOCK_LDAP_BASE: dc=example,dc=com

- The servers are tried in the given order. The first one serves every login while it answers; the next one is used only when the one before it cannot be reached. One address works as before.
- A server that cannot be reached is left out for 60 seconds, so only the first login after it went down waits for the timeout of 5 seconds. A server that takes the connection and then stays silent counts as not answering too. After the 60 seconds it is tried first again.
- The log names the servers at the start. When a server does not answer, the log gets a warning with its address and one with the server that took over, and a line when it answers again.
- Only a server that cannot be reached moves the login on. An answer of a server is final: a wrong password is not sent to the next server, so it counts once against the lock-out of the domain.
- When no server can be reached, the logins of the domain users are refused. The local users and the mocks do not depend on LDAP.

The searches open a new connection for each login and do not keep a pool of connections, so that a server that stopped answering is noticed at once.

The servers must hold the same directory. The base DN can also be written inside each address (`ldap://dc1.example.com/dc=example,dc=com`) with `CASTLEMOCK_LDAP_BASE` empty; it must be the same in all of them.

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
