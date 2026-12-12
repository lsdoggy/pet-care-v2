import StockPage from '../src/pages/StockPage'
import { afterEach, expect, it, vi } from 'vitest'
import { act, cleanup, fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import HomePage from '../src/pages/HomePage'
import { LanguageProvider } from '../src/i18n/LanguageProvider'
import { LanguageSwitcher } from '../src/i18n/LanguageSwitcher'

vi.mock('../src/auth/tokenStore', () => ({ tokenStore: { get: () => 'token' } }))
// Stable identity matters: auth normally provides one user snapshot.
vi.mock('../src/auth/useAuth', () => {
  const user = { email: 'test@example.com' }
  return { useAuth: () => ({ user, loading: false }) }
})
afterEach(() => { cleanup(); vi.useRealTimers(); vi.unstubAllGlobals() })

it('HomePage updates counts and explicit overdue feed at ticks/foreground with no reload', async () => {
  vi.useFakeTimers()
  const now = new Date(2026, 10, 13, 12).getTime()
  vi.setSystemTime(now)
  const fetchMock = vi.fn(async (url: string) => ({ ok: true, status: 200, json: async () => url.endsWith('/tasks/upcoming') ? [
    { id: 1, title: 'Кормление', petId: 1, petName: 'Кот', type: 'OTHER', status: 'PENDING', dueAt: new Date(now + 1).toISOString() },
    { id: 2, title: 'Готово', petId: 1, status: 'DONE', dueAt: new Date(now - 1).toISOString() },
  ] : [] }))
  vi.stubGlobal('fetch', fetchMock)
  await act(async () => { render(<MemoryRouter><HomePage /></MemoryRouter>) })
  expect(screen.getByText('Сегодня · 1')).toBeTruthy()
  expect(screen.queryByText('Готово')).toBeNull()
  act(() => vi.advanceTimersByTime(60000))
  expect(screen.getByText('Просрочено · 1')).toBeTruthy()
  expect(screen.queryByText('Сегодня · 1')).toBeNull()
  expect(screen.getAllByText(/Просрочено · сегодня/)).toHaveLength(2)
  expect(fetchMock).toHaveBeenCalledTimes(4)
  vi.setSystemTime(new Date(2026, 10, 14, 0, 1))
  act(() => window.dispatchEvent(new Event('focus')))
  expect(screen.getAllByText(/Просрочено · вчера/)).toHaveLength(2)
  expect(fetchMock).toHaveBeenCalledTimes(4)
})

it('keeps purchase input focus and selection through clock ticks and foreground updates', async () => {
  vi.useFakeTimers()
  vi.setSystemTime(new Date(2026, 10, 13, 12))
  vi.stubGlobal('fetch', vi.fn(async () => ({ ok: true, status: 200, json: async () => [] })))
  await act(async () => { render(<MemoryRouter><HomePage /></MemoryRouter>) })

  const opener = screen.getByRole('button', { name: 'Добавить покупку' })
  opener.focus()
  fireEvent.click(opener)
  const name = screen.getByLabelText('Название *') as HTMLInputElement
  const quantity = screen.getByLabelText('Количество (шт.)') as HTMLInputElement
  expect(document.activeElement).toBe(name)
  fireEvent.change(name, { target: { value: 'Корм' } })
  fireEvent.change(quantity, { target: { value: '12' } })
  quantity.focus()
  quantity.setSelectionRange(1, 1)

  act(() => vi.advanceTimersByTime(60_000))
  expect(document.activeElement).toBe(quantity)
  expect(quantity.selectionStart).toBe(1)
  expect(quantity.selectionEnd).toBe(1)

  vi.setSystemTime(new Date(2026, 10, 13, 12, 2))
  act(() => window.dispatchEvent(new Event('focus')))
  expect(document.activeElement).toBe(quantity)
  expect(quantity.selectionStart).toBe(1)
  expect(quantity.selectionEnd).toBe(1)
  expect(name.value).toBe('Корм')
  expect(quantity.value).toBe('12')

  fireEvent.keyDown(document, { key: 'Escape' })
  expect(screen.queryByRole('dialog')).toBeNull()
  expect(document.activeElement).toBe(opener)
})

it('successful custom purchase closes even if dashboard refresh fails; no second POST', async () => {
  let requests = 0
  const fetchMock = vi.fn(async (url: string, options: RequestInit) => {
    if (options.method === 'POST') return { ok: true, status: 200, json: async () => ({ id: 1, status: 'OPEN' }) }
    requests++
    if (requests > 4) throw new Error('refresh failed')
    return { ok: true, status: 200, json: async () => [] }
  })
  vi.stubGlobal('fetch', fetchMock)
  await act(async () => { render(<MemoryRouter><HomePage /></MemoryRouter>) })
  fireEvent.click(screen.getByRole('button', { name: 'Добавить покупку' }))
  fireEvent.change(screen.getByLabelText('Название *'), { target: { value: 'Корм' } })
  await act(async () => fireEvent.click(screen.getByRole('button', { name: 'Добавить' })))
  expect(screen.queryByRole('dialog')).toBeNull()
  expect(screen.getByRole('alert').textContent).toContain('Не удалось загрузить питомцев')
  expect(fetchMock.mock.calls.filter(([, opts]) => opts.method === 'POST')).toHaveLength(1)
})

it('translates a partial dashboard failure without fetching again', async () => {
  const fetchMock = vi.fn(async (url: string) => ({
    ok: !url.endsWith('/tasks/upcoming'),
    status: url.endsWith('/tasks/upcoming') ? 503 : 200,
    json: async () => url.endsWith('/tasks/upcoming') ? { message: 'Unavailable' } : [],
  }))
  vi.stubGlobal('fetch', fetchMock)
  localStorage.removeItem('petcare.language')
  try {
    render(<LanguageProvider><MemoryRouter><LanguageSwitcher /><HomePage /></MemoryRouter></LanguageProvider>)
    expect(await screen.findByText(/Не удалось загрузить: задачи/)).toBeTruthy()
    fireEvent.change(screen.getByRole('combobox', { name: 'Язык' }), { target: { value: 'en' } })
    expect(screen.getByText(/Could not load: tasks/)).toBeTruthy()
    expect(screen.getByText('Could not load all events. Reload to try again.')).toBeTruthy()
    expect(fetchMock).toHaveBeenCalledTimes(4)
  } finally {
    cleanup()
    localStorage.removeItem('petcare.language')
  }
})

it.each([['KG', 2], ['G', 2000]])('shows the same days and package fill for %s on Home and Stock', async (unit, stockQuantity) => {
  const product = { id: 1, name: 'Test food', category: 'DRY', unit, stockQuantity,
    dailyPortionGrams: 100, reorderThreshold: stockQuantity, packageSizeGrams: 3000, lowStock: true }
  vi.stubGlobal('fetch', vi.fn(async (url: string) => ({
    ok: true, status: 200, json: async () => url.endsWith('/food-products') ? [product] : [],
  })))
  const home = render(<MemoryRouter><HomePage /></MemoryRouter>)
  expect(await screen.findByText('Хватит ещё на 20 дней')).toBeTruthy()
  home.unmount()
  render(<MemoryRouter><StockPage /></MemoryRouter>)
  expect(await screen.findByText(/Хватит ещё на 20 дней/)).toBeTruthy()
  expect(screen.getByRole('progressbar').getAttribute('aria-valuenow')).toBe('67')
})
