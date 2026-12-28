import { describe, it, expect, vi, afterEach } from 'vitest'
import { mount, flushPromises } from '@vue/test-utils'
import TicketForm from '../src/components/TicketForm.vue'
import { api } from '../src/api'

vi.mock('../src/api', () => ({ api: vi.fn() }))

afterEach(() => {
  vi.useRealTimers()
  api.mockReset()
})

async function typeTitle(wrapper, title) {
  await wrapper.find('input').setValue(title)
  vi.advanceTimersByTime(600)
  await flushPromises()
}

describe('TicketForm', () => {
  it('does not send an empty ticket', async () => {
    const wrapper = mount(TicketForm)

    await wrapper.find('form').trigger('submit')

    expect(wrapper.emitted('submit')).toBeUndefined()
    expect(wrapper.find('.error').text()).toBe('Le titre et la description sont obligatoires.')
  })

  it('sends the ticket when the form is filled', async () => {
    const wrapper = mount(TicketForm)

    await wrapper.find('input').setValue('Écran noir')
    await wrapper.find('textarea').setValue("L'écran ne s'allume plus")
    await wrapper.find('select').setValue('HIGH')
    await wrapper.find('form').trigger('submit')

    expect(wrapper.emitted('submit')[0][0]).toEqual({
      title: 'Écran noir',
      description: "L'écran ne s'allume plus",
      priority: 'HIGH',
      teamId: null
    })
  })

  it('asks for a team when teams are given', async () => {
    const wrapper = mount(TicketForm, { props: { teams: [{ id: 4, name: 'Support' }] } })

    await wrapper.find('input').setValue('Test')
    await wrapper.find('textarea').setValue('Test')
    await wrapper.find('form').trigger('submit')

    expect(wrapper.emitted('submit')).toBeUndefined()
    expect(wrapper.find('.error').text()).toBe("Choisissez l'équipe.")
  })

  it('proposes the suggested priority while typing', async () => {
    vi.useFakeTimers()
    api.mockResolvedValue({ priority: 'CRITICAL', confidence: 0.62, topWords: ['panne', 'bloque'], message: null })
    const wrapper = mount(TicketForm)

    await typeTitle(wrapper, 'Serveur en panne')

    expect(api).toHaveBeenCalledWith('POST', '/tickets/suggest', { title: 'Serveur en panne', description: '' })
    expect(wrapper.find('select').element.value).toBe('CRITICAL')
    expect(wrapper.find('.hint').text()).toContain('Priorité suggérée : Critique (62 %)')
  })

  it('keeps the priority chosen by the user', async () => {
    vi.useFakeTimers()
    api.mockResolvedValue({ priority: 'CRITICAL', confidence: 0.62, topWords: ['panne'], message: null })
    const wrapper = mount(TicketForm)

    await wrapper.find('select').setValue('LOW')
    await typeTitle(wrapper, 'Serveur en panne')

    expect(wrapper.find('select').element.value).toBe('LOW')
  })

  it('says when the suggestion is unavailable', async () => {
    vi.useFakeTimers()
    api.mockResolvedValue({ priority: null, topWords: [], message: 'suggestion indisponible' })
    const wrapper = mount(TicketForm)

    await typeTitle(wrapper, 'Serveur en panne')

    expect(wrapper.find('select').element.value).toBe('NORMAL')
    expect(wrapper.find('.hint').text()).toBe('Suggestion indisponible')
  })
})
