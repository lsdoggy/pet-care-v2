import { afterEach, expect, it, vi } from 'vitest'
import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import ShoppingListPage from '../src/pages/ShoppingListPage'

vi.mock('../src/auth/tokenStore', () => ({ tokenStore: { get: () => 'token' } }))
vi.mock('../src/auth/useAuth', () => {
  const user = { email: 'test@example.com' }
  return { useAuth: () => ({ user, loading: false }) }
})
afterEach(() => { cleanup(); vi.unstubAllGlobals() })

it('loads only items and suggestions, then restocks in the order unit', async () => {
  const food = { id: 1, productId: 7, customName: 'Корм', quantity: 1, unit: 'KG', isPurchased: false }
  const custom = { id: 2, productId: null, customName: 'Миска', quantity: 1, unit: 'PCS', isPurchased: false }
  const fetchMock = vi.fn(async (url: string, init: RequestInit) => {
    if (url.endsWith('/purchase')) food.isPurchased = true
    return { ok: true, status: 200, json: async () => init.method === 'POST' ? food
      : url.endsWith('/items') ? [{ ...food }, custom] : [] }
  })
  vi.stubGlobal('fetch', fetchMock)
  render(<MemoryRouter><ShoppingListPage /></MemoryRouter>)
  const checkbox = await screen.findByLabelText('Отметить «Корм» купленным')
  expect(screen.getAllByText(/из каталога/)).toHaveLength(1)
  expect(fetchMock).toHaveBeenCalledTimes(2)
  fireEvent.click(checkbox)
  expect(await screen.findByLabelText('Куплено: Корм')).toBeTruthy()
  expect(screen.queryByText(/из каталога/)).toBeNull()
  expect(JSON.parse(String(fetchMock.mock.calls[2][1].body))).toEqual({ addStockQuantity: 1, addStockUnit: 'KG' })
  expect(fetchMock.mock.calls.map(([url]) => url.split('/shopping-list/')[1])).toEqual([
    'items', 'suggestions', 'items/1/purchase', 'items', 'suggestions',
  ])
})
