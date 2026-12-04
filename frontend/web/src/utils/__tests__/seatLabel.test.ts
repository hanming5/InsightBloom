import { describe, it, expect } from 'vitest'
import { composeSeatLabel, hasSeatParts, shortSeatLabel } from '../seatLabel'

describe('seatLabel', () => {
  it('derives zone, row and number like the backend', () => {
    expect(composeSeatLabel({ zone: 'VIP', row: 'C', number: '12', label: 'x' })).toBe('Zona VIP · Fila C · Asiento 12')
    expect(composeSeatLabel({ row: 'C', number: 12 })).toBe('Fila C · Asiento 12')
  })

  it('keeps the free label when there are no structured parts', () => {
    expect(hasSeatParts({ zone: ' ', row: null, label: 'Mesa 4' })).toBe(false)
    expect(composeSeatLabel({ zone: ' ', label: ' Mesa 4 ' })).toBe('Mesa 4')
  })

  it('uses a short marker for the map', () => {
    expect(shortSeatLabel({ zone: 'VIP', row: 'C', number: '12', label: 'Zona VIP · Fila C · Asiento 12' })).toBe('C12')
    expect(shortSeatLabel({ label: 'A7' })).toBe('A7')
  })
})
