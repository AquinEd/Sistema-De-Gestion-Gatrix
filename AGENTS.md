# sistemaGatrix - Agent Instructions

## Stack and commands
- Java 21, Spring Boot 4.1.1, JavaFX 21.0.6, PostgreSQL, Spring Data JPA and Lombok (see `pom.xml`).
- Maven wrapper: `./mvnw` on Unix; `./mvnw.cmd` in PowerShell.
- Compile: `./mvnw.cmd compile`
- Run: `./mvnw.cmd spring-boot:run`
- Test: `./mvnw.cmd test`
- Single test: `./mvnw.cmd test '-Dtest=ClassName#methodName'`
- Package without running tests: `./mvnw.cmd package -DskipTests` (not evidence that tests pass).

## Architecture
Sources live in `src/main/java/com/gatrix/sistemaGatrix/`:
- `controller/`: JavaFX FXML controllers; modal controllers implement `DialogController.setDialogStage(Stage)`.
- `model/entity/`: JPA entities, commonly `@Getter`, `@Setter`, `@Builder` and constructors; do not assume all entities use `@Data`.
- `model/repository/`: Spring Data JPA repositories and explicit queries.
- `model/service/`: business rules and transactional writes, constructor injection with `@Service` and `@RequiredArgsConstructor`.
- `config/ValidationConfig`: declares prototype-scoped `FormValidationSession` beans.
- `util/FormValidationSession`: per-form validation state, listeners, debounce timers and cleanup.
- `util/FormValidationSessionFactory`: creates sessions through `ObjectProvider<FormValidationSession>`.
- `util/FormValidator`: reusable predicates, CSS constants, `FieldError` and `ValidationResult`; no global validation registry or static lifecycle API.
- `util/ValidationUtils`: validators, formatters and input masks.
- `util/AlertManager`, `AlertMessages`: validation alerts and message aggregation.
- `util/Navigator`, `DialogManager`, `StyleManager`: navigation, modal loading and styles.
- `security/`: `SesionManager`, `SecurityConfig`.
- `JavaFxApplication`: JavaFX entrypoint; `SistemaGatrixApplication`: Spring Boot configuration.
- FXML lives in `src/main/resources/views/`, with `fx:controller` pointing to the matching controller. `DialogManager` uses Spring's controller factory when an application context is available.
- Controllers use `@Component` and constructor injection where needed. `AtencionFormController` is prototype-scoped; do not assume every controller is a dialog or has this scope.

## Form validation and lifecycle
Follow `AtencionFormController` for session-based forms:
1. Inject `FormValidationSessionFactory`; create a fresh session with `validationFactory.create()` in `initialize()`.
2. Register rules on that session, using predicates from `FormValidator` or custom predicates. Do not call nonexistent static `FormValidator.validateAll()` or `FormValidator.clear()`.
3. Call `validation.validateAll()` in the save handler. Handle blocking errors and optional warnings through `FormValidator.ValidationResult` and `AlertManager`; warnings do not make `isValid()` false.
4. Use `validation.observe(...)` for listeners that the session must remove, and `validateFields(...)` for dependent-field revalidation. The session retains one registration per control; registering again replaces its rule/listeners.
5. Close the session when the dialog is hidden, including cancellation (`WindowEvent.WINDOW_HIDDEN` in `setDialogStage`). `close()` stops timers, removes registered listeners, clears styles and registrations, and is idempotent. Spring does not manage prototype destruction for you.
6. `clearStyles()` resets visual feedback only; it does not unregister rules or reopen a closed session. Create a fresh session for a new form lifecycle.

| Behavior | Session method | Trigger / use |
|----------|----------------|---------------|
| ON_BLUR | `validateOnBlur()` | Focus lost; required simple fields |
| REAL_TIME | `validateOnInput()` | Input changes, default debounce 300 ms; formats |
| ON_SUBMIT | `validateOnSubmit()` | Explicit validation; complex/cross-field rules |
| Optional flag on ON_SUBMIT | `validateOptional()` | Empty is valid and visually neutral; invalid nonempty values produce warnings |

- `neutralWhenValid(...)` can keep valid, unfilled optional combinations visually neutral.
- `FormValidator.documentoSegunTipo(combo)` remains a valid predicate, including for `ComboBox<TipoDocumento>`.
- Use `ValidationUtils.applyPlacaMask(field, validation)` when mask listeners need session cleanup.
- Use `ValidationUtils.HORA_FORMATTER` (`HH:mm`) and `FECHA_HORA_FORMATTER` (`dd/MM/yyyy HH:mm`).
- CSS lives in `src/main/resources/css/`: `general.css`, `forms.css`, `modules.css`, `login.css`, `alerts.css`. Validation uses `.field-error`, `.field-valid`, `.field-warning`; DatePicker styling is in `general.css`.

## OrdenAtencion: four distinct timestamps
All four properties are `LocalDateTime`; do not merge their meanings:

| Property | Database column | Meaning |
|----------|-----------------|---------|
| `fechaHoraIngreso` | `fecha_hora_ingreso` | Required entry/scheduled entry time; defaults to now if absent |
| `fechaHoraEntregaEstimada` | `fecha_hora_entrega_estimada` | Optional estimated delivery time entered on the form |
| `fechaHoraFinalizacion` | `fecha_hora_finalizacion` | Actual service completion time, set by `AtencionService.finalizarOrden()` |
| `fechaHoraEntregaReal` | `fecha_hora_entrega_real` | Actual delivery time; separate from completion and estimate |

- `guardarOrden()` rejects estimates before entry; new orders are `REGISTRADA` for future entry, otherwise `EN_PROCESO`.
- `finalizarOrden()` rejects completion before entry and already finalized/paid/delivered orders, records completion now and sets `FINALIZADA`. It does not record actual delivery.
- The entity declares actual delivery, but do not assume its recording workflow is implemented merely because the property exists.

## Database and normalized product uniqueness
- `scripts/script-inicial-prueba.sql` is a manually applied initial script, not an authoritative up-to-date migration. No Flyway/Liquibase is configured; Hibernate uses `ddl-auto=validate`, not automatic schema updates.
- Known drift: the script still declares `fecha_hora_entrega` and its old check instead of the entity's three separate estimate/completion/actual-delivery columns. Do not copy the old two-date model into new code or claim the initial script matches the entities.
- Product identity for duplicate detection is `LOWER(TRIM(nombre))`: ignore case and leading/trailing spaces. This does not remove accents or collapse internal spaces.
- `ProductoRepository.existeNombreNormalizado()` checks creation; `existeNombreNormalizadoExcluyendo()` excludes the current product on edit. `ProductoService.guardarProducto()` trims the stored name and uses `saveAndFlush()`.
- Database policy: enforce this same expression with a PostgreSQL unique expression index on `producto (LOWER(TRIM(nombre)))`. A plain `UNIQUE(nombre)` does not enforce the normalized rule; application prechecks alone cannot prevent concurrent duplicates.
- Current repository gap: neither that index nor an installation migration is declared in the checked-in SQL; `Producto` only declares `@Table(name = "producto")`. Do not claim the index exists in a deployed database without inspecting it. Future schema work must identify/resolve existing normalized duplicates before installing the index and verify the database constraint, including concurrent writes.
- Changes to entities and constraints must keep Java mappings and explicit SQL installation steps consistent. Run compilation after Lombok/entity changes.

## Testing policy: authentic TDD
For future functional changes and bug fixes:
1. RED: write a focused behavioral test first, run it against the unchanged implementation, and observe the expected failure caused by the missing behavior or bug. A broken environment, dependency download, compilation error or unavailable database is not a behavioral RED.
2. GREEN: implement the smallest production change that makes that test pass, then run the relevant tests.
3. REFACTOR: improve structure while preserving behavior and rerun the affected checks.
- Report the actual commands and observed RED/GREEN results. Never describe tests written after implementation as TDD or invent a failing run.
- Assert observable business behavior and meaningful edge cases; avoid tests that only mirror implementation or mock away the rule under test. SQL uniqueness needs integration verification on PostgreSQL; a repository mock cannot prove an index works.
- Documentation-only changes do not require artificial tests or production edits. Existing behavior can receive characterization tests, explicitly labeled as such.
- Current tests: `AlertMessagesTest` (JUnit Jupiter unit tests) and `SistemaGatrixApplicationTests.contextLoads()` (`@SpringBootTest`). Their presence does not prove earlier work followed TDD.
- No H2 dependency or checked-in test-profile configuration currently exists. Do not assume `spring.profiles.active=test` supplies an in-memory database. Context/integration tests need a correctly configured database; unit tests should remain independent where possible.

## Environment
- `spring.profiles.active=dev` is set in `application.properties`.
- Datasource configuration uses `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`; local overrides can use `application-dev.properties`, with `application-dev.properties.example` as the checked-in template.
- Never commit local credentials or assume a configured database is disposable. Initial scripts must be applied deliberately to the intended database.

