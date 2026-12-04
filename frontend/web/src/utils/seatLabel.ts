/**
 * Texto visible del asiento. Refleja VenueSeat.composeLabel del backend: si hay zona, fila o
 * número se deriva "Zona A · Fila C · Asiento 12"; si no, se usa la etiqueta libre.
 * El UUID del asiento se muestra siempre junto a este texto (antifraude), nunca lo sustituye.
 */
export interface SeatParts {
  label?: string | null
  zone?: string | null
  row?: string | null
  number?: string | number | null
}

function clean(value: string | number | null | undefined): string {
  return value === null || value === undefined ? '' : String(value).trim()
}

export function hasSeatParts(seat: SeatParts): boolean {
  return Boolean(clean(seat.zone) || clean(seat.row) || clean(seat.number))
}

export function composeSeatLabel(seat: SeatParts): string {
  const parts: string[] = []
  if (clean(seat.zone)) parts.push(`Zona ${clean(seat.zone)}`)
  if (clean(seat.row)) parts.push(`Fila ${clean(seat.row)}`)
  if (clean(seat.number)) parts.push(`Asiento ${clean(seat.number)}`)
  return parts.length ? parts.join(' · ') : clean(seat.label)
}

/** Texto corto para el marcador del plano: fila + número ("C12"), o la etiqueta libre. */
export function shortSeatLabel(seat: SeatParts): string {
  const short = `${clean(seat.row)}${clean(seat.number)}`
  return short || clean(seat.label)
}
