# Platform operations

## Local run/test

Requirements: JDK 25, Maven 3.10.0 via wrapper, PostgreSQL (for integration tests/run).

```powershell
.\mvnw.cmd test
```

PostgreSQL-gated integration tests run when `PLATFORM_TEST_JDBC_URL`, `PLATFORM_TEST_DATABASE_USER` and `PLATFORM_TEST_DATABASE_PASSWORD` are set. Locally a disposable container works; CI uses the Postgres service in `.github/workflows/ci.yml` and fails if the integration suite is missing/skipped.

## CI

- `.github/workflows/ci.yml`: Postgres 18 service, `./mvnw -B -ntp test`, integration suite presence/no-skip check.
- Checkstyle runs in the Maven validate phase; Spring Modulith verification runs as a test.

## Configuration

- `DATABASE_URL` (`postgresql://...` without `jdbc:` prefix; default localhost:5432/apps)
- `PLATFORM_DATABASE_USER` / `PLATFORM_DATABASE_PASSWORD`
- Production values come from the infrastructure/vault contract; never commit secrets.

## Release

- Tags use `vMAJOR.MINOR.PATCH` (semantic versioning), not date tags.
- API versions (`/api/v1`) are independent of image tags.
