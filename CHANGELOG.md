# Changelog

Changes in this continuation of Castle Mock. Versions up to 1.68 are releases of the
[original project](https://github.com/castlemock/castlemock/releases).

## Unreleased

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
