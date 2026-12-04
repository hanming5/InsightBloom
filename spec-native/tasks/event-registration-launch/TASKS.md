+++
artifact_type = "task_file"
initiative = "event-registration-launch"
spec_id = "SPEC-EVENT-REG-0001"
owner = "product owner"
state = "todo"
+++

# Tareas — Registro de eventos

**Spec:** [`spec-native/specs/event-registration-launch/SPEC.md`](../../specs/event-registration-launch/SPEC.md)

Orden sugerido: primero que el asiento llegue al boleto y a la puerta (lo que
el asistente y el staff ven), después facilidad de captura e IA, y al final el
E2E que protege todo el recorrido.

## Tareas

### TASK-REG-0001 — Decidir el boleto único del asistente

```toml
id = "TASK-REG-0001"
title = "Decidir el boleto único del asistente"
state = "done"
owner = ""
dependencies = []
expected_files = ["spec-native/DECISIONS.md", "spec-native/decisions/"]
close_criteria = "Decisión aceptada sobre Reservation vs Ticket: qué ve el asistente, qué escanea el staff y dónde vive el asiento."
validation = ["Decisión registrada con log_decision"]
completion_evidence = ["DEC-0045 registrada (accepted): Ticket es el boleto único; Reservation solo lectura. Basada en revisión de ConferenceHandler, TicketUseCase, ReserveSeatUseCase, GetConferenceSeatMapUseCase, DatabaseManager, TicketPage.vue y CheckInScannerPage.vue. Abre TASK-REG-0009 por doble asignación de asientos."]
```

### TASK-REG-0009 — Cerrar la doble asignación de asientos

```toml
id = "TASK-REG-0009"
title = "Cerrar la doble asignación de asientos"
state = "done"
owner = ""
dependencies = ["TASK-REG-0001"]
expected_files = ["backend/services/insightbloom-users (DatabaseManager, SqliteTicketRepository, TicketUseCase, GetConferenceSeatMapUseCase, ReserveSeatUseCase)"]
close_criteria = "Un asiento tiene a lo más un boleto activo entre tickets y reservas heredadas: índice único parcial en tickets(conference_uuid, seat_uuid); la emisión rechaza asientos que no son del recinto o que ya están tomados; el mapa marca ocupados los asientos con Ticket activo."
validation = ["Test: dos Tickets al mismo asiento, el segundo falla", "Test: Ticket emitido y luego reserva del mismo asiento, la reserva falla", "Test: seatUuid ajeno al recinto rechazado", "Test de migración con duplicados activos previos"]
completion_evidence = ["Rama feat/event-registration-seats, commit 71b8b382. TicketSeatAssignmentTest (10 casos con SQLite real): segundo boleto al mismo asiento rechazado, índice único idx_tickets_active_seat rechaza duplicado directo, revocado libera asiento, asiento ajeno o inexistente rechazado, mapa marca ocupado por Ticket, reserva heredada bloquea emisión, editor de mapa no borra asiento con boleto, base con duplicados previos arranca sin índice. mvn insightbloom-users test: 454 tests, 0 fallas."]
```

Prioridad alta: hoy es un defecto en producción. La tabla `tickets` no tiene
unicidad por asiento, `TicketUseCase.issue` no valida que el asiento exista y
`GetConferenceSeatMapUseCase` solo cuenta reservas, así que un asiento emitido
como Ticket aparece libre.

### TASK-REG-0002 — Zona, fila y número en el asiento

```toml
id = "TASK-REG-0002"
title = "Zona, fila y número en el asiento"
state = "done"
owner = ""
dependencies = []
expected_files = ["backend/services/insightbloom-users (VenueSeat, SqliteVenueSeatRepository, DatabaseManager)", "frontend/web/src/components/VenueMapCanvasEditor.vue"]
close_criteria = "VenueSeat tiene zone, row y number opcionales y un texto visible derivado; los asientos existentes migran conservando su label."
validation = ["Test de migración con asientos existentes", "mvn -pl insightbloom-users test"]
completion_evidence = ["Rama feat/seat-zone-row-number. venue_seats gana zone, row_label y seat_number (TEXT, nullable) vía ColumnMigrationHelper; VenueSeat.composeLabel deriva 'Zona · Fila · Asiento' y conserva el label libre si no hay partes. VenueSeatZoneRowNumberTest (3/3) cubre composición, guardado + mapa y migración de una base existente que conserva 'A7'. GenerateSeatLayoutUseCaseTest 7/7 (IA devuelve zone/row/number), DefineVenueSeats 3/3, TicketSeatAssignment 12/12. Frontend: editor con campos Zona/Fila/Número y UUID visible, diseñador manual y mapa numerado generan fila/número; seatLabel.test.ts; npm test 208/208, typecheck y build OK. Sin prueba en navegador ni staging."]
```

### TASK-REG-0003 — Asiento visible en boleto, correo y QR

> **Update 2026-12-04T18:44:47Z:** Correo del boleto y de activación ya muestran nombre y UUID del asiento (TicketEmailTemplateSeatTest). Queda solo el formato Zona · Fila · Asiento, que depende de TASK-REG-0002.

> **Update 2026-12-04T18:01:05Z:** Hecho: seatLabel en boleto web, en /tickets/me, en emisión y en el manifiesto offline firmado. Falta: texto del asiento en el correo del boleto, y formato Zona · Fila · Asiento (depende de TASK-REG-0002; hoy se muestra el label existente). La carga canónica firmada sigue llevando seatUuid; no se cambió para no romper firmas existentes.

```toml
id = "TASK-REG-0003"
title = "Asiento visible en boleto, correo y QR"
state = "done"
owner = ""
dependencies = ["TASK-REG-0001", "TASK-REG-0002"]
expected_files = ["frontend/web/src/pages/conference/TicketPage.vue", "backend/services/insightbloom-users (GetMyTicketUseCase, OrganizerTicketSignatureUseCase, plantillas de correo)"]
close_criteria = "El boleto muestra 'Zona · Fila · Asiento' cuando el evento es SEATED; la carga firmada incluye el texto del asiento; el UUID del asiento se muestra siempre junto al texto."
validation = ["Test de TicketPage con y sin asiento", "Test de la carga firmada con asiento"]
completion_evidence = ["Con TASK-REG-0002 el label del asiento se deriva como 'Zona · Fila · Asiento' en el backend, así que boleto web, /tickets/me, emisión, correos, check-in y manifiesto offline firmado (seatLabel) muestran ese formato sin cambios adicionales, siempre con el UUID al lado. Pruebas previas: TicketPage.test.ts, TicketEmailTemplateSeatTest, offlineSeat.test.ts; nuevas: VenueSeatZoneRowNumberTest. La carga canónica firmada sigue con seatUuid. Sin prueba en staging."]
```

### TASK-REG-0004 — Check-in que muestra el asiento

```toml
id = "TASK-REG-0004"
title = "Check-in que muestra el asiento"
state = "done"
owner = ""
dependencies = ["TASK-REG-0003"]
expected_files = ["frontend/web/src/pages/dashboard/CheckInScannerPage.vue", "backend/services/insightbloom-users (CheckInTicketUseCase, paquete offline)"]
close_criteria = "Al escanear, en línea u offline, el staff ve nombre y asiento tomados de la carga firmada; el segundo escaneo se rechaza y dice cuándo entró."
validation = ["Test del escáner en línea y offline", "Test de doble escaneo"]
completion_evidence = ["Commit siguiente a 71b8b382 en feat/event-registration-seats. Check-in en línea devuelve seatLabel y el escáner lo muestra en grande; offline lo toma del paquete firmado por el organizador (seatLabel por boleto en el manifiesto). Prueba offlineSeatLabel.test.ts. El doble escaneo ya se rechazaba (already_checked_in). Falta prueba en staging."]
```

### TASK-REG-0005 — Emitir boletos con asiento sin teclear UUIDs

> **Update 2026-12-04T18:01:07Z:** Hecho: selector de asiento libre al emitir (sin teclear UUID); el asistente que elige asiento recibe un Ticket protegido (DEC-0045). Falta: lote con asignación automática en SEATED y elección de asiento en la compra pública (/events/:id/checkout hoy responde seat_required en eventos SEATED).

```toml
id = "TASK-REG-0005"
title = "Emitir boletos con asiento sin teclear UUIDs"
state = "done"
owner = ""
dependencies = ["TASK-REG-0002"]
expected_files = ["frontend/web/src/pages/dashboard/TicketManagementPage.vue", "frontend/web/src/pages/public/PublicTicketCheckoutPage.vue", "backend/services/insightbloom-users (TicketUseCase, ReserveSeatUseCase)"]
close_criteria = "El organizador elige el asiento en el mapa; el lote en SEATED asigna asientos libres por zona u orden; la inscripción pública permite elegir asiento; R1 se cumple bajo concurrencia."
validation = ["Test de dominio: SEATED sin asiento rechazado", "Test de concurrencia: dos boletos al mismo asiento, uno falla"]
completion_evidence = ["Rama feat/event-registration-checkout-seats. Selector de asiento al emitir (PR #181); compra pública con mapa y seatUuid obligatorio en SEATED; lote protegido en SEATED con asientos libres en orden natural, todo o nada. Pruebas: TicketSeatAssignmentTest (lote en orden A2 antes de A10, lote sin asientos suficientes no emite nada), TicketNaturalOrderTest, PublicTicketCheckoutPage.seats.test.ts (3 casos). mvn insightbloom-users: 460 pruebas, 0 fallas. Concurrencia: índice único del PR #181. Falta verificación en staging."]
```

### TASK-REG-0006 — Crear evento en pasos cortos con borrador por IA

```toml
id = "TASK-REG-0006"
title = "Crear evento en pasos cortos con borrador por IA"
state = "todo"
owner = ""
dependencies = []
expected_files = ["frontend/web/src/pages/dashboard/NewConferencePage.vue", "backend/services/insightbloom-users (nuevo caso de uso de borrador vía LlmPort)"]
close_criteria = "El organizador escribe una frase ('Taller de IA, 15 de marzo 10:00, 80 personas, Auditorio Norte, gratis') y recibe un borrador en 3 pasos (qué, cuándo y dónde, boletos y espacio) que revisa antes de crear. Sin IA configurada, el asistente funciona igual con campos vacíos."
validation = ["Test del caso de uso con LLM simulado y salida inválida", "Test del asistente sin IA"]
```

### TASK-REG-0007 — Mapa del recinto con IA, editable y reutilizable

```toml
id = "TASK-REG-0007"
title = "Mapa del recinto con IA, editable y reutilizable"
state = "todo"
owner = ""
dependencies = ["TASK-REG-0002"]
expected_files = ["backend/services/insightbloom-users (GenerateSeatLayoutUseCase, CloneVenueMapUseCase)", "frontend/web/src/pages/dashboard/VenueMapEditorPage.vue"]
close_criteria = "Desde una descripción (y una foto del plano si el proveedor lo permite) la IA propone zonas, filas y asientos; el organizador los ajusta en el editor y puede reutilizar el recinto en otro evento."
validation = ["Test con LLM simulado: salida inválida o excesiva rechazada", "Test de clonación de recinto"]
```

### TASK-REG-0008 — Recorrido E2E de registro con Selenium

```toml
id = "TASK-REG-0008"
title = "Recorrido E2E de registro con Selenium"
state = "todo"
owner = ""
dependencies = ["TASK-REG-0003", "TASK-REG-0004", "TASK-REG-0005", "TASK-REG-0006"]
expected_files = ["../InsightBloom-e2e/source/backend/java/insightbloom-e2e/src/test/java/dev/rafex/insightbloom/e2e/RegistrationIT.java"]
close_criteria = "En staging, escritorio y móvil: crear evento, definir mapa, emitir boleto con asiento, el asistente ve su asiento, el check-in muestra el asiento, el doble escaneo se rechaza, otro organizador no puede emitir ni hacer check-in en el evento ajeno y un asistente no ve el boleto de otro. Los datos se crean con prefijo por corrida y se limpian al final."
validation = ["just env staging 'make e2e' en verde", "Evidencias en .artifacts revisadas sin datos sensibles"]
```
