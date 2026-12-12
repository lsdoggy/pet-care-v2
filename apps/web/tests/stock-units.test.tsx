import { afterEach, expect, it, vi } from 'vitest'
import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import ProductFormModal from '../src/components/ProductFormModal'
import { daysLeft } from '../src/lib/dashboard'
import type { FoodProductDto } from '../src/api/types'

afterEach(cleanup)

const food: FoodProductDto = {
  id: 1, name: 'Food', category: 'DRY', unit: 'KG', stockQuantity: 2,
  dailyPortionGrams: 100, reorderThreshold: 2, packageSizeGrams: 3000, lowStock: true,
  notes: null, brand: null, createdAt: '', updatedAt: '',
}

it('does not use gram portions for pieces or round partial days up', () => {
  expect(daysLeft({ ...food, unit: 'PCS', stockQuantity: 6 })).toBeNull()
  expect(daysLeft({ ...food, unit: 'G', stockQuantity: 1999 })).toBe(19)
  expect(daysLeft({ ...food, dailyPortionGrams: 0 })).toBeNull()
})

it.each([['KG', 2000], ['G', 2]])('requires explicit legacy confirmation in %s', (unit, expected) => {
  const save = vi.fn()
  render(<ProductFormModal initial={food} submitting={false} onSubmit={save} onClose={vi.fn()} />)
  const submit = screen.getByRole('button', { name: 'Сохранить' })
  fireEvent.click(submit)
  expect(save).not.toHaveBeenCalled()
  fireEvent.change(screen.getAllByRole('combobox')[1], { target: { value: unit } })
  fireEvent.click(screen.getByRole('checkbox'))
  fireEvent.click(submit)
  expect(save).toHaveBeenCalledWith(expect.objectContaining({
    unit: 'G', stockQuantity: expected, reorderThreshold: expected, dailyPortionGrams: 100, packageSizeGrams: 3000,
  }))
})

it('round trips gram values through kilogram display and rejects sub-gram input', () => {
  const save = vi.fn()
  render(<ProductFormModal initial={{ ...food, unit: 'G', stockQuantity: 1901, reorderThreshold: 2000 }}
    submitting={false} onSubmit={save} onClose={vi.fn()} />)
  fireEvent.change(screen.getAllByRole('combobox')[1], { target: { value: 'KG' } })
  const input = screen.getByDisplayValue('1.901')
  const submit = screen.getByRole('button', { name: 'Сохранить' })
  fireEvent.change(input, { target: { value: '1.9001' } })
  fireEvent.click(submit)
  expect(save).not.toHaveBeenCalled()
  fireEvent.change(input, { target: { value: '1.9' } })
  fireEvent.click(submit)
  expect(save).toHaveBeenCalledWith(expect.objectContaining({ unit: 'G', stockQuantity: 1900, reorderThreshold: 2000 }))
})
