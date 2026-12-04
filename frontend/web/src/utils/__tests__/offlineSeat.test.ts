import { describe, it, expect } from 'vitest'
import { offlineSeat, type OfflineTicketBundle } from '../ticketDeviceCrypto'

const bundle = (payload: object): OfflineTicketBundle => ({
  payload: JSON.stringify(payload), coseSign1: '', keyId: 'k', publicKeySpki: '', expiresAt: ''
})

describe('offlineSeat', () => {
  const signed = bundle({ tickets: [
    { ticketUuid: 't1', seatUuid: 's1', seatLabel: 'Fila C · 12' },
    { ticketUuid: 't2', seatUuid: null, seatLabel: null },
    { ticketUuid: 't3', seatUuid: 's3', seatLabel: null }
  ] })

  it('returns the seat UUID and label carried by the signed bundle', () => {
    expect(offlineSeat(signed, 't1')).toEqual({ uuid: 's1', label: 'Fila C · 12' })
  })

  it('keeps the UUID even when the seat has no label', () => {
    expect(offlineSeat(signed, 't3')).toEqual({ uuid: 's3', label: undefined })
  })

  it('returns undefined for general admission, unknown tickets and missing bundles', () => {
    expect(offlineSeat(signed, 't2')).toBeUndefined()
    expect(offlineSeat(signed, 'otro')).toBeUndefined()
    expect(offlineSeat(null, 't1')).toBeUndefined()
    expect(offlineSeat(bundle({}), 't1')).toBeUndefined()
  })
})
