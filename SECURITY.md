# Security policy

## Supported versions

Fixes for security problems go into the newest release of this continuation of Castle Mock
([releases](https://github.com/Khan-Tzar/castlemock/releases), image `ghcr.io/khan-tzar/castlemock`).
Older releases get no fixes: update to the newest one. The versions up to 1.68 of the
[original project](https://github.com/castlemock/castlemock) are not maintained here.

## Reporting a vulnerability

Please do not open a public issue for a security problem.

Report it in private: open the tab **Security** of this repository and press **Report a vulnerability**
([direct link](https://github.com/Khan-Tzar/castlemock/security/advisories/new)). Only the maintainers see the report.

A good report says:

- the version of Castle Mock (the footer of the pages, or `GET /castlemock/api/rest/core/version`) and how it runs (the container image, or the war file on your own Tomcat);
- what an attacker needs: no login, a user with the role READER, MODIFIER or ADMIN, or access to the server;
- the steps or the request that show the problem, and what happens.

You get an answer within a week. A confirmed problem is fixed in the next release; the changelog names it under
*Security*, and the advisory is published after the release is out.

## What to expect from an installation

- A mock address (`/castlemock/mock/...`) needs no login. That is how a mock is used, so everybody who reaches the
  server can call the mocks. Put Castle Mock on a network that only the test systems and the teams reach.
- The pages and the REST API (`/castlemock/api/...`) need a login.
- The settings that matter for security are environment variables; the README describes them: the login with LDAP,
  `CASTLEMOCK_LOGIN_HOURS`, `CASTLEMOCK_CALLBACK_HOSTS`, `CASTLEMOCK_BACKUP_USERS`.

## How the dependencies are kept current

- Dependabot opens pull requests for newer Maven libraries, npm packages, GitHub Actions and the base image
  (`.github/dependabot.yml`).
- Every build of the container image is scanned with Trivy, for the packages of the base image and for the libraries
  inside the war file, and a CycloneDX list of everything in the image (SBOM) is kept with the build. A release has the
  SBOM of the application next to the war file.
