import { describe, it, expect } from 'vitest'
import { offlineSeatLabel, type OfflineTicketBundle } from '../ticketDeviceCrypto'

const bundle = (payload: object): OfflineTicketBundle => ({
  payload: JSON.stringify(payload), coseSign1: '', keyId: 'k', publicKeySpki: '', expiresAt: ''
})

describe('offlineSeatLabel', () => {
  const signed = bundle({ tickets: [
    { ticketUuid: 't1', seatUuid: 's1', seatLabel: 'Fila C · 12' },
    { ticketUuid: 't2', seatUuid: null, seatLabel: null }
  ] })

  it('returns the seat label carried by the signed bundle', () => {
    expect(offlineSeatLabel(signed, 't1')).toBe('Fila C · 12')
  })

  it('returns undefined for general admission, unknown tickets and missing bundles', () => {
    expect(offlineSeatLabel(signed, 't2')).toBeUndefined()
    expect(offlineSeatLabel(signed, 'otro')).toBeUndefined()
    expect(offlineSeatLabel(null, 't1')).toBeUndefined()
    expect(offlineSeatLabel(bundle({}), 't1')).toBeUndefined()
  })
})
