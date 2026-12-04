import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest'
import { shallowMount, flushPromises, RouterLinkStub } from '@vue/test-utils'
import TicketPage from '../TicketPage.vue'
import { getMyIssuedTicket, reserveSeat } from '@/services/api/usersApi'

vi.mock('qr-scanner', () => ({ default: class {} }))
vi.mock('vue-router', async (original) => ({
  ...(await original<object>()),
  useRoute: () => ({ params: { friendlyId: 'concierto' }, path: '/c/concierto/ticket', fullPath: '/c/concierto/ticket' })
}))
vi.mock('@/features/auth/authStore', () => ({
  useAuthStore: () => ({ state: { token: 'tok', role: 'attendee', userUuid: 'ana' } })
}))
vi.mock('@/utils/ticketDeviceCrypto', () => ({
  createTicketPresentation: vi.fn(),
  loadTicketDeviceKey: vi.fn(() => Promise.resolve(null))
}))
vi.mock('@/services/api/usersApi', () => ({
  getConferenceByFriendlyId: vi.fn(() => Promise.resolve({ name: 'Concierto', seatingMode: 'SEATED', visibility: 'PUBLIC' })),
  getMyIssuedTicket: vi.fn(),
  getMyTicket: vi.fn(() => Promise.resolve(null)),
  claimTicket: vi.fn(),
  claimTicketAsGuest: vi.fn(),
  getVenueMapConfig: vi.fn(() => Promise.resolve(null)),
  getVenueMapImage: vi.fn(() => Promise.resolve('')),
  getConferenceSeatMap: vi.fn(() => Promise.resolve([{ uuid: 's1', label: 'Fila A · 1', x: 0.1, y: 0.1, occupied: false }])),
  reserveSeat: vi.fn(),
  getTicketDevices: vi.fn(() => Promise.resolve({ devices: [] })),
  revokeTicketDevice: vi.fn(),
  createTicketEnrollmentLink: vi.fn()
}))

const ticket = (overrides: object = {}) => ({
  uuid: 't1', conferenceUuid: 'c1', ticketCode: 'code-1', issuedByUserUuid: 'ana', status: 'CLAIMED',
  claimedByUserUuid: 'ana', issuedAt: '2026-12-04T00:00:00Z', deviceMaxDevices: 1, deviceEnrollmentMethod: 'EMAIL_OTP',
  seatUuid: 's1', seatLabel: 'Fila A · 1', ...overrides
})

function mountPage() {
  return shallowMount(TicketPage, {
    props: { conferenceId: 'c1', seatingMode: 'SEATED', ticketed: true },
    global: {
      stubs: { RouterLink: RouterLinkStub },
      mocks: { $route: { fullPath: '/c/concierto/ticket' } }
    }
  })
}

describe('TicketPage', () => {
  const assign = vi.fn()
  beforeEach(() => {
    vi.clearAllMocks()
    vi.stubGlobal('location', { ...window.location, search: '', origin: 'https://example.test', assign })
  })
  afterEach(() => vi.unstubAllGlobals())

  it('always shows the seat UUID next to its label so staff can check it', async () => {
    vi.mocked(getMyIssuedTicket).mockResolvedValue(ticket() as never)

    const wrapper = mountPage()
    await flushPromises()

    expect(wrapper.find('.t-seat').text()).toContain('Fila A · 1')
    expect(wrapper.find('.t-seat-uuid').text()).toBe('s1')
  })

  it('shows the seat UUID even when the seat has no label', async () => {
    vi.mocked(getMyIssuedTicket).mockResolvedValue(ticket({ seatLabel: null }) as never)

    const wrapper = mountPage()
    await flushPromises()

    expect(wrapper.find('.t-seat-uuid').text()).toBe('s1')
  })

  it('sends a newly issued seat ticket to device activation', async () => {
    vi.mocked(getMyIssuedTicket).mockResolvedValue(null as never)
    vi.mocked(reserveSeat).mockResolvedValue(ticket({ status: 'ISSUED', claimedByUserUuid: null }) as never)

    const wrapper = mountPage()
    await flushPromises()
    ;(wrapper.vm as unknown as { selectedSeatUuid: string }).selectedSeatUuid = 's1'
    await (wrapper.vm as unknown as { reserveSelectedSeat: () => Promise<void> }).reserveSelectedSeat()

    expect(reserveSeat).toHaveBeenCalledWith('c1', 's1', 'tok')
    expect(assign).toHaveBeenCalledWith('/ticket-enroll?event=c1&ticketCode=code-1')
  })

  it('explains that the seat was taken and refreshes the map', async () => {
    vi.mocked(getMyIssuedTicket).mockResolvedValue(null as never)
    vi.mocked(reserveSeat).mockRejectedValue({ response: { data: { error: { code: 'seat_already_taken' } } } })

    const wrapper = mountPage()
    await flushPromises()
    ;(wrapper.vm as unknown as { selectedSeatUuid: string }).selectedSeatUuid = 's1'
    await (wrapper.vm as unknown as { reserveSelectedSeat: () => Promise<void> }).reserveSelectedSeat()

    expect((wrapper.vm as unknown as { error: string }).error).toContain('acaba de ocuparse')
    expect(assign).not.toHaveBeenCalled()
  })
})
