+++
doctype = "decision"
id = "DEC-0045"
title = "Ticket es el boleto único del asistente; Reservation queda como legado"
status = "accepted"
created_at = "2026-12-04"
owners = []
related_specs = ["SPEC-EVENT-REG-0001"]
related_tasks = ["TASK-REG-0001", "TASK-REG-0003", "TASK-REG-0005"]
related_architecture = []
supersedes = []
tags = ["tickets", "seating", "registration"]
+++

# DEC-0045 - Ticket es el boleto único del asistente; Reservation queda como legado

## Contexto

Conviven dos modelos con asiento y código: Reservation (autoservicio, comentado en el código como flujo legacy) y Ticket (emisión del organizador, inscripción pública, firma, dispositivos, paquete offline). En eventos SEATED el asistente que elige asiento en TicketPage crea una Reservation, mientras que el organizador emite un Ticket. Revisión del 2026-12-04: (1) la tabla tickets no tiene unicidad por (conference_uuid, seat_uuid), así que se pueden emitir dos boletos al mismo asiento; (2) TicketUseCase.issue no verifica que el asiento exista en el recinto del evento; (3) GetConferenceSeatMapUseCase calcula ocupación solo con reservations, así que un asiento ya emitido como Ticket aparece libre y un asistente puede reservarlo. Esto rompe la regla de un asiento por boleto de SPEC-EVENT-REG-0001.

## Decisión

Ticket es el único boleto del asistente y lo único que escanea el staff. Toda emisión nueva (organizador, lote, inscripción pública y elección de asiento por el asistente) crea un Ticket mediante TicketUseCase. Reservation deja de aceptar altas nuevas y se conserva solo como lectura y check-in de compatibilidad para reservas ya existentes. El asiento vive en Ticket.seatUuid, debe pertenecer al recinto del evento y tiene a lo más un boleto activo, garantizado por un índice único parcial en tickets(conference_uuid, seat_uuid) para estados no revocados ni expirados. La ocupación del mapa se calcula con los Tickets activos más las Reservations heredadas activas hasta que estas se migren.

## Consecuencias

Beneficios: un solo flujo con firma, dispositivos y check-in offline también para el autoservicio; la regla de un asiento por boleto se cumple en base de datos. Costos: hay que cambiar la reserva de asiento de TicketPage para que emita un Ticket reclamado por el usuario, migrar o convivir con las reservas existentes, y crear el índice depurando antes duplicados activos si los hubiera. La exención de staff (isExemptFromTickets) se conserva en el flujo de Ticket como boletos operativos. Los endpoints /reservations (POST) responden error de deprecación una vez que el frontend deje de usarlos; GET y check-in se mantienen mientras existan reservas activas. Trabajo futuro sobre asientos parte de Ticket, no de Reservation.
