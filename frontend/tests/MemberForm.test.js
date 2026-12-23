import { describe, it, expect } from 'vitest'
import { mount } from '@vue/test-utils'
import MemberForm from '../src/components/MemberForm.vue'

describe('MemberForm', () => {
  it('only lets a super user choose the application role', () => {
    expect(mount(MemberForm, { props: { canChooseRole: false } }).findAll('select')).toHaveLength(1)
    expect(mount(MemberForm, { props: { canChooseRole: true } }).findAll('select')).toHaveLength(2)
  })

  it('fills the form with the member to edit', () => {
    const member = { id: 3, name: 'Nora Benali', appRole: 'AGENT', businessRole: 'ANALYST', canDeleteTickets: true }
    const wrapper = mount(MemberForm, { props: { member } })

    const inputs = wrapper.findAll('input')
    expect(inputs[0].element.value).toBe('Nora')
    expect(inputs[1].element.value).toBe('Benali')
    expect(wrapper.find('select').element.value).toBe('ANALYST')
    expect(wrapper.find('input[type=checkbox]').element.checked).toBe(true)
  })

  it('does not send a new member with empty fields', async () => {
    const wrapper = mount(MemberForm)

    await wrapper.find('form').trigger('submit')

    expect(wrapper.emitted('submit')).toBeUndefined()
    expect(wrapper.find('.error').text()).toBe('Tous les champs sont obligatoires.')
  })
})
