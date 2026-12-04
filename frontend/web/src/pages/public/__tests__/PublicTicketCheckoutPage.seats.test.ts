import { describe, it, expect, vi, beforeEach } from 'vitest'
import { shallowMount, flushPromises, RouterLinkStub } from '@vue/test-utils'
import PublicTicketCheckoutPage from '../PublicTicketCheckoutPage.vue'
import { getConferenceSeatMap, requestPublicTicket } from '@/services/api/usersApi'

const push = vi.fn()
vi.mock('vue-router', async (original) => ({
  ...(await original<object>()),
  useRoute: () => ({ params: { friendlyId: 'concierto' }, path: '/events/concierto/checkout', hash: '', query: {} }),
  useRouter: () => ({ push, replace: vi.fn() })
}))
vi.mock('@/features/auth/authStore', () => ({
  useAuthStore: () => ({ state: { token: 'tok', role: 'attendee', userUuid: 'ana' }, isAuthenticated: () => true, setSession: vi.fn() })
}))
vi.mock('@/services/api/authApi', () => ({ sendOtp: vi.fn(), verifyOtp: vi.fn() }))
vi.mock('@/services/api/usersApi', () => ({
  getPublicConference: vi.fn(() => Promise.resolve({
    friendlyId: 'concierto', name: 'Concierto', uuid: 'c1', seatingMode: 'SEATED', visibility: 'PUBLIC',
    ticketPrice: '0', ticketPurchaseEnabled: true, ticketSoldOut: false, ticketSalesClosed: false
  })),
  getUserProfile: vi.fn(),
  getVenueMapConfig: vi.fn(() => Promise.resolve(null)),
  getVenueMapImage: vi.fn(() => Promise.resolve('')),
  getConferenceSeatMap: vi.fn(),
  requestPublicTicket: vi.fn()
}))

type Vm = { selectedSeatUuid: string, selectedSeat: { uuid: string } | null, actionError: string, confirmFreeTicket: () => Promise<void> }

function mountPage() {
  return shallowMount(PublicTicketCheckoutPage, { global: { stubs: { RouterLink: RouterLinkStub } } })
}

describe('PublicTicketCheckoutPage with assigned seats', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    vi.mocked(getConferenceSeatMap).mockResolvedValue([
      { uuid: 's1', label: 'Fila A · 1', x: 0.1, y: 0.1, occupied: false },
      { uuid: 's2', label: 'Fila A · 2', x: 0.2, y: 0.1, occupied: true }
    ])
  })

  it('loads the seat map with the event uuid and asks for a seat before confirming', async () => {
    const wrapper = mountPage()
    await flushPromises()

    expect(getConferenceSeatMap).toHaveBeenCalledWith('c1', 'tok')
    await (wrapper.vm as unknown as Vm).confirmFreeTicket()

    expect(requestPublicTicket).not.toHaveBeenCalled()
    expect((wrapper.vm as unknown as Vm).actionError).toContain('Elige un asiento')
  })

  it('sends the chosen seat and shows its name and UUID', async () => {
    vi.mocked(requestPublicTicket).mockResolvedValue({ status: 'ISSUED', deviceMaxDevices: 1, conferenceUuid: 'c1', ticketCode: 'code-1' } as never)
    const wrapper = mountPage()
    await flushPromises()
    const vm = wrapper.vm as unknown as Vm

    vm.selectedSeatUuid = 's1'
    await flushPromises()
    expect(wrapper.find('.seat-chosen').text()).toContain('Fila A · 1')
    expect(wrapper.find('.seat-chosen').text()).toContain('s1')
    await vm.confirmFreeTicket()

    expect(requestPublicTicket).toHaveBeenCalledWith('concierto', 'tok', expect.objectContaining({ seatUuid: 's1' }))
    expect(push).toHaveBeenCalledWith({ path: '/ticket-enroll', query: { event: 'c1', ticketCode: 'code-1' } })
  })

  it('refreshes the map and clears the choice when the seat was just taken', async () => {
    vi.mocked(requestPublicTicket).mockRejectedValue({ response: { data: { error: { code: 'seat_already_taken' } } } })
    const wrapper = mountPage()
    await flushPromises()
    const vm = wrapper.vm as unknown as Vm

    vm.selectedSeatUuid = 's1'
    await vm.confirmFreeTicket()

    expect(vm.actionError).toContain('acaba de ocuparse')
    expect(vm.selectedSeatUuid).toBe('')
    expect(getConferenceSeatMap).toHaveBeenCalledTimes(2)
  })
})
