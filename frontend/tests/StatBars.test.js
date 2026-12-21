import { describe, it, expect } from 'vitest'
import { mount } from '@vue/test-utils'
import StatBars from '../src/components/StatBars.vue'

describe('StatBars', () => {
  it('shows one row per item with its value', () => {
    const wrapper = mount(StatBars, {
      props: {
        title: 'Tickets par statut',
        items: [{ label: 'Ouvert', value: 10 }, { label: 'Terminé', value: 5 }]
      }
    })

    expect(wrapper.find('h2').text()).toBe('Tickets par statut')
    expect(wrapper.findAll('.bar-row')).toHaveLength(2)
    expect(wrapper.findAll('.bar-value').map((v) => v.text())).toEqual(['10', '5'])
  })

  it('gives the biggest value a full bar', () => {
    const wrapper = mount(StatBars, {
      props: { title: 'Test', items: [{ label: 'A', value: 10 }, { label: 'B', value: 5 }] }
    })

    const widths = wrapper.findAll('.bar-fill').map((bar) => bar.attributes('style'))
    expect(widths[0]).toContain('width: 100%')
    expect(widths[1]).toContain('width: 50%')
  })
})
