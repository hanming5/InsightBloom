+++
artifact_type = "spec"
id = "SPEC-EVENT-REG-0001"
state = "draft"
owner = "product owner"
created_at = "2026-12-04"
updated_at = "2026-12-04"
replaces = "none"
related_tasks = ["TASK-REG-0001", "TASK-REG-0002", "TASK-REG-0003", "TASK-REG-0004", "TASK-REG-0005", "TASK-REG-0006", "TASK-REG-0007", "TASK-REG-0008", "TASK-REG-0009"]
related_decisions = ["DEC-0043", "DEC-0045"]
artifacts = ["backend/services/insightbloom-users", "frontend/web", "../InsightBloom-e2e"]
validation = ["mvn -f backend/services/pom.xml -pl insightbloom-users test", "npm --prefix frontend/web run typecheck", "npm --prefix frontend/web run test", "Recorrido Selenium de registro en staging (InsightBloom-e2e)"]
+++

# Registro de eventos: crear, emitir, ubicar y recibir

## Resumen

El registro de eventos es lo primero que se va a promocionar de InsightBloom.
Un organizador debe poder crear un evento, definir su espacio, emitir boletos y
recibir a la gente en la puerta sin leer documentación. La IA reduce la captura
a una descripción en lenguaje natural. Cuando el evento tiene lugares
asignados, el lugar forma parte del boleto de principio a fin: se ve en el
boleto, viaja firmado en el QR y aparece al hacer check-in.

## Problema

Las piezas existen, pero el recorrido no es fácil ni coherente:

- **Crear el evento** es un formulario único y largo (`NewConferencePage.vue`,
  ~430 líneas). Coordenadas, zona horaria y tema se capturan a mano. No hay
  asistencia de IA para crear el evento.
- **El lugar no se ve en el boleto.** `Ticket` y `Reservation` guardan
  `seatUuid` y el QR firmado lo incluye
  (`OrganizerTicketSignatureUseCase`), pero `TicketPage.vue` muestra
  "Lugar" = recinto, no el asiento. El asistente no sabe dónde sentarse.
- **El check-in no muestra el lugar.** `CheckInScannerPage.vue` confirma o
  rechaza el código, pero no dice qué asiento corresponde.
- **Emitir con asiento es manual.** `TicketManagementPage.vue` pide el UUID
  del asiento en un campo de texto. La emisión por lote está deshabilitada en
  modo `SEATED`.
- **El modelo de asiento es mínimo.** `VenueSeat` solo tiene `label` y una
  posición relativa (x, y). No hay zona, fila ni número para leer o ordenar.
- **La IA del recinto** (`GenerateSeatLayoutUseCase`) parte solo de texto. No
  hay edición guiada del resultado ni reutilización evidente de recintos.
- **Dos modelos paralelos.** `Reservation` (autoservicio, modo GENERAL o
  SEATED) y `Ticket` (emitido por el organizador) guardan ambos asiento y
  código. Hay que confirmar qué representa el "boleto" para el asistente.

## Objetivo

Un organizador nuevo, sin ayuda, puede en menos de 5 minutos:

1. Describir su evento en una frase y obtener un borrador editable.
2. Definir el espacio: aforo general o lugares asignados con zona, fila y
   número, a partir de una descripción o una foto del plano.
3. Emitir boletos (uno, un lote o por inscripción pública), con asiento
   asignado cuando el evento lo requiere.
4. Recibir a la gente: escanear, ver nombre y asiento, y registrar la entrada,
   también sin conexión.

## Reglas de negocio

- **R1.** Un evento con lugares asignados (`SEATED`) no emite un boleto sin
  asiento. Un asiento tiene a lo más un boleto activo.
- **R2.** El asiento se muestra legible ("Zona A · Fila C · Asiento 12") en el
  boleto web, en el correo y en el paquete offline, y **siempre acompañado de su
  UUID**. El nombre solo no basta contra el fraude: dos asientos pueden llamarse
  igual o un boleto puede alterarse a mano; el UUID permite al staff comparar el
  asiento del boleto con el firmado por el organizador.
- **R3.** El asiento viaja dentro de la carga firmada del QR. El check-in
  muestra el asiento que dice la firma, no uno consultado aparte.
- **R4.** Cambiar el asiento de un boleto emitido es una reasignación
  explícita del organizador, queda auditada y reemite la firma.
- **R5.** La IA solo propone. Nada se publica ni se emite sin que el
  organizador revise y confirme el borrador.
- **R6.** Un evento de aforo general (`GENERAL`) respeta el aforo y no
  muestra asientos.

## Alcance

- Asistente de creación de evento en pasos cortos con borrador por IA.
- Modelo de asiento con zona, fila y número; migración de los asientos
  existentes (el `label` actual pasa a ser el texto visible).
- Generación del mapa con IA desde texto o imagen, con previsualización
  editable y recintos reutilizables.
- Selector visual de asiento al emitir; emisión por lote con asignación
  automática en `SEATED`; elección de asiento en la inscripción pública.
- Asiento visible en boleto, correo, QR firmado, paquete offline y escáner.
- Recorrido E2E con Selenium en `InsightBloom-e2e` que cubre todo lo anterior.

## Fuera de alcance

- Cobro o pagos (sigue en "No hacer por ahora" del roadmap).
- Precios por zona.
- Herramientas en vivo del evento (nubes, encuestas, IDE, presentaciones).

## Decisiones abiertas

1. ~~Boleto único para el asistente~~ — resuelta en DEC-0045: `Ticket` es el
   único boleto; `Reservation` queda como legado de solo lectura. La revisión
   encontró que hoy se puede asignar dos veces un mismo asiento (TASK-REG-0009).
2. **Imagen del plano:** ¿el proveedor de IA configurado acepta imágenes? Si
   no, la entrada por foto queda detrás de una capacidad opcional.
3. **Correo del boleto:** confirmar si hoy se envía y con qué plantilla.

## Criterios de éxito

- Tiempo de "crear cuenta" a "primer boleto con asiento emitido" menor a 5
  minutos, medido en una prueba con una persona que no conoce el producto.
- El recorrido E2E de registro pasa en staging en escritorio y móvil.
- Ningún boleto de un evento `SEATED` queda sin asiento (verificado por test
  de dominio y por E2E).
