# Changelog

Changes in this continuation of Castle Mock. Versions up to 1.68 are releases of the
[original project](https://github.com/castlemock/castlemock/releases).

## 1.69

The first release of the continuation.

### Fixed
- The application did not start when built from the code after 1.68: Spring Boot had been raised to 3.5.2 without Spring Framework and Spring Security. They are now 6.2.8 and 6.5.1.
- Duplicating a REST mock response failed with `NullPointerException: id`. The copy now gets its own id.
- Deleting an entity failed with "Unable to delete the following file" when its file was already gone, and the entity could then never be removed. A missing file is now only a warning; a real failure is reported with its cause.

### Changed
- Dependencies raised after 1.68: Spring Boot 3.5.2, embedded Tomcat 11.0.8, Spring Framework 6.2.8, Spring Security 6.5.1.
- Container images are published to `ghcr.io/khan-tzar/castlemock` (the Docker Hub repository of the original project is no longer available). Every pull request and release now checks that the application starts in the image.
