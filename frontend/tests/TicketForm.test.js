import { describe, it, expect } from 'vitest'
import { mount } from '@vue/test-utils'
import TicketForm from '../src/components/TicketForm.vue'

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
})
