import { describe, it, expect, vi } from 'vitest'
import { createTicketPresentation } from '@/utils/ticketDeviceCrypto'
import { shallowMount, flushPromises } from '@vue/test-utils'
import TicketEnrollmentPage from '../TicketEnrollmentPage.vue'
import TicketQr from '@/components/TicketQr.vue'

vi.mock('vue-router', () => ({
  useRoute: () => ({ query: { event: 'c1' }, hash: '#token=link-1' })
}))
vi.mock('@/features/auth/authStore', () => ({
  useAuthStore: () => ({ state: { token: null }, setSession: vi.fn() })
}))
vi.mock('@/utils/ticketDeviceCrypto', () => ({
  createTicketDeviceKeyPair: vi.fn(() => Promise.resolve({ publicKeyJwk: { kty: 'EC' }, privateKey: {} })),
  storeTicketDeviceKey: vi.fn(() => Promise.resolve()),
  createTicketPresentation: vi.fn(() => Promise.resolve('presentation-1'))
}))
vi.mock('@/services/api/usersApi', () => ({
  startTicketEnrollmentOtp: vi.fn(),
  completeTicketEnrollment: vi.fn(() => Promise.resolve({
    ticket: { uuid: 't1', seatUuid: 'seat-uuid-1', seatLabel: 'Zona VIP · Fila A · Asiento 2',
      signedQrCode: JSON.stringify({ v: 2, coseSign1: 'cose-1' }) },
    credentialUuid: 'cred-1'
  }))
}))

describe('TicketEnrollmentPage after activation', () => {
  it('renders the QR component and the seat with its UUID', async () => {
    history.replaceState(null, '', '/ticket-enroll?event=c1')
    const wrapper = shallowMount(TicketEnrollmentPage)
    await (wrapper.vm as unknown as { activate: () => Promise<void> }).activate()
    await flushPromises()

    const qr = wrapper.findComponent(TicketQr)
    expect(qr.exists()).toBe(true)
    expect(qr.props('ticketCode')).toBe('presentation-1')
    expect(createTicketPresentation).toHaveBeenCalledWith('t1', 'cred-1', {}, 'cose-1')
    expect(wrapper.text()).not.toContain('TicketQr(')
    expect(wrapper.find('.seat').text()).toContain('Zona VIP · Fila A · Asiento 2')
    expect(wrapper.find('.seat-uuid').text()).toBe('seat-uuid-1')
  })
})
