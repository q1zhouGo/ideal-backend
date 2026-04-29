# Repository Guidelines

## Project Structure & Module Organization

This is a Spring Boot backend using Maven and Java 21. Application code lives under `src/main/java/com/fanlong/ideal`, with `IdealBackendApplication` as the entry point. Configuration belongs in `src/main/resources/application.properties`. Database migrations should be placed in `src/main/resources/db/migration` using Flyway naming such as `V1__create_users.sql`. Static files and server-rendered templates, if added, belong in `src/main/resources/static` and `src/main/resources/templates`.

Tests mirror the main package under `src/test/java/com/fanlong/ideal`. Build output goes in `target/` and should not be edited or committed.

## Build, Test, and Development Commands

Use the Maven wrapper so contributors run the same Maven version:

- `./mvnw spring-boot:run` starts the API locally.
- `./mvnw test` runs the JUnit/Spring Boot test suite.
- `./mvnw package` compiles, tests, and builds the application artifact in `target/`.
- `docker compose up -d` starts the local PostgreSQL service defined in `compose.yaml`.
- `docker compose down` stops local infrastructure.

The project includes Spring Boot Docker Compose support, but explicit `docker compose` commands help when debugging database startup.

## Coding Style & Naming Conventions

Follow standard Java conventions with 4-space indentation. Keep packages under `com.fanlong.ideal`, grouped by feature or layer as the codebase grows: `controller`, `service`, `repository`, `entity`, and `config`. Use `PascalCase` for classes, `camelCase` for methods and fields, and `UPPER_SNAKE_CASE` for constants.

Use Spring stereotypes consistently (`@RestController`, `@Service`, `@Repository`, `@Configuration`) and prefer constructor injection. Lombok is available, but avoid using it where explicit code improves clarity.

## Testing Guidelines

Tests use JUnit 5 with Spring Boot test support. Name test classes after the unit or integration surface they cover, such as `UserServiceTests` or `UserControllerTests`. Keep fast unit tests focused, and use `@SpringBootTest` only when loading the full application context is necessary. Run `./mvnw test` before opening a pull request.

## Commit & Pull Request Guidelines

The current history uses a short conventional prefix, for example `init: 初始化仓库`. Continue with concise messages in the form `type: summary`, such as `feat: add user registration` or `fix: handle missing profile`.

Pull requests should include a brief description, verification commands, linked issues when applicable, and notes for schema or configuration changes. Include screenshots only for changes that affect rendered pages or static assets.

## Security & Configuration Tips

Do not commit secrets. Keep environment-specific database URLs, credentials, and ports outside source control or in local-only overrides. If adding Flyway migrations, make them forward-only and review them carefully because they will run automatically against configured databases.
