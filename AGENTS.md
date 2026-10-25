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
- `config/ClockConfig`: provides `Clock.systemDefaultZone()` for delivery, order creation and the attention form; pure calculators receive explicit dates instead.
- `util/FormValidationSession`: per-form validation state, listeners, debounce timers and cleanup.
- `util/FormValidationSessionFactory`: creates sessions through `ObjectProvider<FormValidationSession>`.
- `util/FormValidator`: reusable predicates, CSS constants, `FieldError` and `ValidationResult`; no global validation registry or static lifecycle API.
- `util/ValidationUtils`: validators, formatters and input masks.
- `util/EstimacionAtencionCalculator`, `ModoEstimacion`: pure duration-based estimate calculation and explicit automatic/manual/preserve modes.
- `util/EntregaUrgenciaCalculator`, `EntregaUrgencia`: pure delivery urgency calculation used by the attention table.
- `util/AlertManager`, `AlertMessages`: validation alerts and message aggregation.
- `util/Navigator`, `DialogManager`, `StyleManager`: navigation, modal loading and styles.
- `security/`: `SesionManager`, `SecurityConfig`.
- `JavaFxApplication`: JavaFX entrypoint; `SistemaGatrixApplication`: Spring Boot configuration.
- FXML lives in `src/main/resources/views/`, with `fx:controller` pointing to the matching controller. `DialogManager` uses Spring's controller factory when an application context is available.
- Controllers use `@Component` and constructor injection where needed. `AtencionFormController` and `AtencionController` are prototype-scoped; do not assume every controller is a dialog or has this scope. The attention table updates urgency through an observable clock and stops its Timeline when detached or its window is hidden; preserve that lifecycle.

## Form validation and lifecycle
Follow `AtencionFormController` for session-based forms:
1. Inject `FormValidationSessionFactory`; create a fresh session with `validationFactory.create()` in `initialize()`.
2. Register rules on that session, using predicates from `FormValidator` or custom predicates. Do not call nonexistent static `FormValidator.validateAll()` or `FormValidator.clear()`.
3. Call `validation.validateAll()` in the save handler. Handle blocking errors and optional warnings through `FormValidator.ValidationResult` and `AlertManager`; warnings do not make `isValid()` false.
4. Use `validation.observe(...)` for property listeners, `observeList(...)` for list listeners, and `validateFields(...)` for dependent-field revalidation. The session removes both listener types on close. It retains one registration per control; registering again replaces its rule/listeners.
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
- The plate mask uses `TextFormatter`. `ValidationUtils.applyPlacaMask(field, validation)` currently delegates to the one-argument overload; it does not use the session or install listeners requiring session cleanup.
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
- `entregarOrden()` records actual delivery using the injected Clock, only for a persisted PAGADA order with no previous delivery and a non-null completion time. Actual delivery may equal completion but cannot precede it. Other timestamps remain unchanged.
- `PagoService.validarPagoCompleto()` checks that the confirmed payment belongs to the order and its amount equals the persisted total using `BigDecimal.compareTo()`. Finance records one full confirmed payment and transitions FINALIZADA to PAGADA; no partial-payment workflow exists.
- Delivery declares `@Transactional` and uses `findByIdParaEntrega()` with `PESSIMISTIC_WRITE`. Unit mocks do not verify PostgreSQL rollback or concurrent blocking; these remain integration checks, not established results.

## Service duration and automatic estimates (V4.5)
- `Servicio.duracionEstimadaMinutos` maps to `duracion_estimada_minutos INTEGER NOT NULL`. Selected services must have a positive duration; `guardarOrden()` validates durations from reloaded catalog entities before any writes.
- `EstimacionAtencionCalculator.calcular(ingreso, duraciones)` receives explicit `LocalDateTime` and `List<Integer>`, sums with a long and adds minutes. It rejects null/missing inputs, nonpositive durations and date overflow. No Spring, JavaFX or current-time lookup belongs in this calculator.
- Attention currently stores quantity 1 for each selected service; sum each selected duration once. Do not infer a quantity editor or parallel scheduling.
- `guardarOrden()` requires an explicit `ModoEstimacion`: AUTOMATICA recomputes using persisted catalog durations; MANUAL requires a complete estimate at/after entry; CONSERVAR is only for existing orders and uses the persisted estimate, including null. A preserved non-null estimate must still not precede the supplied entry.
- Only REGISTRADA and EN_PROCESO orders may be edited. Check the reloaded state and validate estimate/durations before saving client, vehicle or order. Do not recalculate completion/actual-delivery timestamps.
- New forms start automatic; service selection and entry changes update the preview. The manual checkbox enables estimate editing and suspends automatic replacement; switching it off explicitly restores automatic calculation. This choice is form state, not a new persisted column.
- Existing forms initially preserve the estimate. Initialization suppresses recalculation; untouched displayed dates retain the original seconds/nanoseconds when saved. A manual edit or an explicit switch to automatic opts into replacement. Entry is editable for open orders and required in the form; closed-order save/recalculation is disabled and rejected by the service.
- Durations are administered through controlled SQL, with no service-maintenance UI. The supplied migration is actually at `scripts/V4_5_duracion_servicios.sql`, not `scripts/migraciones/`. The user reports it was applied in pgAdmin with `ck_servicio_duracion_positiva CHECK (duracion_estimada_minutos > 0)` and initial durations 30/60/45/40 minutes for IDs 1/2/3/4. This was not independently verified against PostgreSQL by the agent. Do not rerun or change the migration without authorization.
- The initial SQL script still lacks this column. Do not change `ddl-auto=validate`, remove `fecha_hora_entrega` or assume the initial script alone provisions the current schema.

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
- Current tests include `AlertMessagesTest`, `EntregaUrgenciaCalculatorTest`, `EntregarOrdenTest`, `ClockConfigTest`, `EstimacionAtencionCalculatorTest`, `EstimacionAtencionServiceTest`, `FormValidationSessionListTest` and `EstimacionAtencionFormTest`, plus `SistemaGatrixApplicationTests.contextLoads()` (`@SpringBootTest`). Their presence does not prove earlier work followed TDD.
- Calculator/session tests are unit tests. Service tests mock persistence. ClockConfigTest checks isolated Spring wiring. EstimacionAtencionFormTest loads the actual FXML on the JavaFX thread with mocked services and hidden stages; it needs a local graphical runtime and does not connect to PostgreSQL. Do not describe these as database integration tests.
- Real phase logs, snapshots and diffs are under `docs/tdd/entrega-urgencia/`, `docs/tdd/entregar-orden/` and `docs/tdd/estimacion-atencion/`. Preserve historical outputs; log reruns separately and never expose connection credentials.
- No H2 dependency or checked-in test-profile configuration currently exists. Do not assume `spring.profiles.active=test` supplies an in-memory database. Context/integration tests need a correctly configured database; unit tests should remain independent where possible.

## Environment
- `spring.profiles.active=dev` is set in `application.properties`.
- Datasource configuration uses `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`; local overrides can use `application-dev.properties`, with `application-dev.properties.example` as the checked-in template.
- Never commit local credentials or assume a configured database is disposable. Initial scripts must be applied deliberately to the intended database.

## Deferred UI error-handling debt
- `mostrarError()` remains in AtencionFormController, PagoFormController, ProductoFormController and MovimientoInventarioController. Attention combines an inline label/animation with AlertManager; the other three use inline labels/animation. AtencionController also uses AlertManager for actual delivery. Standardizing these paths is future work, outside V4.5; do not claim all forms use alerts.

