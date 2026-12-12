import { daysLeft, pluralRu } from '../lib/dashboard'
import { STOCK_UNIT_LABELS } from '../api/types'
import { useLanguage } from '../i18n/language'
import { useCallback, useEffect, useState } from 'react'
import { Navigate } from 'react-router-dom'
import { api } from '../api/client'
import type { CreateFoodProductRequest, FoodProductDto } from '../api/types'
import { FOOD_CATEGORY_LABELS, ENGLISH_FOOD_CATEGORY_LABELS } from '../api/types'
import { useAuth } from '../auth/useAuth'
import { tokenStore } from '../auth/tokenStore'
import ConfirmDialog from '../components/ConfirmDialog'
import NavTabs from '../components/NavTabs'
import ProductFormModal from '../components/ProductFormModal'

const pageStyle: React.CSSProperties = {
  fontFamily: 'inherit',
  maxWidth: 860,
  margin: '4vh auto',
  padding: '0 16px',
}

const cardStyle: React.CSSProperties = {
  border: '1px solid #e2e8f0',
  borderRadius: 12,
  padding: 16,
  marginBottom: 14,
  background: '#fff',
}

const smallBtn: React.CSSProperties = {
  minWidth: 44,
  minHeight: 44,
  padding: '6px 12px',
  borderRadius: 6,
  border: '1px solid #cbd5e1',
  background: '#fff',
  cursor: 'pointer',
  fontSize: 13,
}

const primaryBtn: React.CSSProperties = {
  minHeight: 44,
  padding: '8px 16px',
  borderRadius: 6,
  border: 'none',
  background: '#2c3e50',
  color: '#fff',
  cursor: 'pointer',
  fontSize: 14,
}

function stockPercent(p: FoodProductDto): number {
  const scale = p.unit === 'KG' ? 1000 : 1
  const capacity = p.unit !== 'PCS' && p.packageSizeGrams
    ? p.packageSizeGrams
    : Math.max(p.reorderThreshold * scale * 2, 1)
  return Math.min(100, Math.round((p.stockQuantity * scale * 100) / capacity))
}

/**
 * Sprint 5 "Запасы" page: food products with stock progress bars, +/- stock controls,
 * edit/delete and the "Add to Shopping List" button (linked create — idempotent on backend).
 */
export default function StockPage() {
  const { language } = useLanguage()
  const { user, loading } = useAuth()
  const [products, setProducts] = useState<FoodProductDto[]>([])
  const [error, setError] = useState<string | null>(null)
  const [notice, setNotice] = useState<string | null>(null)
  const [editing, setEditing] = useState<FoodProductDto | 'new' | null>(null)
  const [deleting, setDeleting] = useState<FoodProductDto | null>(null)
  const [submitting, setSubmitting] = useState(false)

  const load = useCallback(() => {
    const token = tokenStore.get()
    if (!token) return
    api
      .listFoodProducts(token)
      .then((list) => {
        setProducts(list)
        setError(null)
      })
      .catch(() => setError(language === 'ru' ? 'Не удалось загрузить товары' : 'Failed to load products'))
  }, [language])

  useEffect(() => {
    if (user) load()
  }, [user, load])

  const flash = (message: string) => {
    setNotice(message)
    window.setTimeout(() => setNotice(null), 3000)
  }

  const saveProduct = async (body: CreateFoodProductRequest) => {
    const token = tokenStore.get() ?? ''
    setSubmitting(true)
    try {
      if (editing && editing !== 'new') {
        await api.updateFoodProduct(editing.id, body, token)
      } else {
        await api.createFoodProduct(body, token)
      }
      setEditing(null)
      load()
    } catch (err: unknown) {
      setError(language === 'ru' ? 'Не удалось сохранить товар' : 'Failed to save product')
    } finally {
      setSubmitting(false)
    }
  }

  const adjustStock = async (p: FoodProductDto, delta: number) => {
    const token = tokenStore.get() ?? ''
    const next = Math.max(0, p.stockQuantity + delta)
    if (next === p.stockQuantity) return
    try {
      const updated = await api.updateFoodProduct(p.id, { stockQuantity: next, unit: p.unit }, token)
      setProducts((prev) => prev.map((x) => (x.id === p.id ? updated : x)))
      // Backend suggestion logic: dropping stock to/below the reorder threshold means it's time to buy.
      if (updated.lowStock) flash(language === 'ru' ? `«${updated.name}» заканчивается. Добавьте товар в список покупок.` : `"${updated.name}" is low on stock — add it to the shopping list.`)
    } catch (err: unknown) {
      setError(language === 'ru' ? 'Не удалось обновить остаток' : 'Failed to update stock')
    }
  }

  const addToShoppingList = async (p: FoodProductDto) => {
    const token = tokenStore.get() ?? ''
    try {
      await api.createShoppingItem({ productId: p.id }, token)
      flash(language === 'ru' ? `Товар «${p.name}» добавлен в список покупок.` : `"${p.name}" added to the shopping list.`)
    } catch (err: unknown) {
      setError(language === 'ru' ? 'Не удалось добавить в список покупок' : 'Failed to add to shopping list')
    }
  }

  const removeProduct = async (p: FoodProductDto) => {
    const token = tokenStore.get() ?? ''
    try {
      await api.deleteFoodProduct(p.id, token)
      setProducts((prev) => prev.filter((x) => x.id !== p.id))
    } catch (err: unknown) {
      setError(language === 'ru' ? 'Не удалось удалить товар' : 'Failed to delete product')
    } finally {
      setDeleting(null)
    }
  }

  if (loading) return <main style={pageStyle}>{language === 'ru' ? 'Загрузка…' : 'Loading…'}</main>
  if (!user) return <Navigate to="/login" replace />

  return (
    <main style={pageStyle}>
      <NavTabs />
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
        <h1 style={{ fontSize: 26, margin: 0 }}>{language === 'ru' ? 'Запасы' : 'Stock'}</h1>
        <button style={primaryBtn} onClick={() => setEditing('new')}>
          {language === 'ru' ? '+ Новый товар' : '+ New product'}
        </button>
      </div>

      {error && <p style={{ color: '#c0392b' }}>{error}</p>}
      {notice && <p style={{ color: '#27ae60' }}>{notice}</p>}

      {products.length === 0 && !error && (
        <p style={{ color: '#6b7280', marginTop: 16 }}>{language === 'ru' ? 'Товаров пока нет. Добавьте корм или наполнитель.' : 'No products yet. Add your first food/litter product.'}</p>
      )}

      <div style={{ marginTop: 20 }}>
        {products.map((p) => {
          const pct = stockPercent(p)
          const days = daysLeft(p)
          return (
            <div key={p.id} style={cardStyle}>
              <div style={{ display: 'flex', justifyContent: 'space-between', gap: 8, flexWrap: 'wrap' }}>
                <div>
                  <strong style={{ fontSize: 16 }}>{p.name}</strong>
                  <span style={{ color: '#6b7280', marginLeft: 8, fontSize: 13 }}>
                    {(language === 'ru' ? FOOD_CATEGORY_LABELS : ENGLISH_FOOD_CATEGORY_LABELS)[p.category]}
                    {p.brand ? ` · ${p.brand}` : ''}
                  </span>
                  <span
                    style={{
                      marginLeft: 8,
                      fontSize: 12,
                      color: p.lowStock ? '#a1271b' : '#166534',
                      background: p.lowStock ? '#fdecea' : '#dcfce7',
                      borderRadius: 10,
                      padding: '2px 8px',
                    }}
                  >
                    {p.stockQuantity === 0 ? (language === 'ru' ? 'Нет в наличии' : 'Out of stock') : p.lowStock ? (language === 'ru' ? 'Заканчивается' : 'Low stock') : (language === 'ru' ? 'В наличии' : 'In stock')}
                  </span>
                </div>
                <div style={{ display: 'flex', gap: 6, alignItems: 'center' }}>
                  <button style={smallBtn} onClick={() => adjustStock(p, -1)} aria-label={language === 'ru' ? 'Уменьшить запас' : 'Decrease stock'}>
                    −
                  </button>
                  <span style={{ minWidth: 70, textAlign: 'center', fontSize: 14 }}>
                    {p.stockQuantity} {STOCK_UNIT_LABELS[language][p.unit]}
                  </span>
                  <button style={smallBtn} onClick={() => adjustStock(p, 1)} aria-label={language === 'ru' ? 'Увеличить запас' : 'Increase stock'}>
                    +
                  </button>
                </div>
              </div>

              {/* Stock progress bar: red when at/below reorder threshold. */}
              <div
                style={{ height: 8, background: '#edf2f7', borderRadius: 4, marginTop: 10, overflow: 'hidden' }}
                role="progressbar"
                aria-label={language === 'ru' ? `Уровень запаса «${p.name}»` : `Stock level for ${p.name}`}
                aria-valuenow={pct}
                aria-valuemin={0}
                aria-valuemax={100}
              >
                <div
                  style={{
                    width: `${pct}%`,
                    height: '100%',
                    background: p.lowStock ? '#c0392b' : pct < 50 ? '#f39c12' : '#27ae60',
                    borderRadius: 4,
                    transition: 'width .3s ease',
                  }}
                />
              </div>
              <div style={{ display: 'flex', justifyContent: 'space-between', marginTop: 6, fontSize: 12, color: '#6b7280' }}>
                <span>
                  {language === 'ru' ? 'Порог пополнения' : 'Reorder at'} ≤ {p.reorderThreshold} {STOCK_UNIT_LABELS[language][p.unit]}
                  {days != null && (language === 'ru'
                    ? ` · Хватит ещё на ${pluralRu(days, ['день', 'дня', 'дней'])}`
                    : ` · ${days} ${days === 1 ? 'day' : 'days'} left`)}
                </span>
                <span>{pct}%</span>
              </div>

              {p.unit === 'KG' && <p>{language === 'ru'
                ? 'Подтвердите единицы в редакторе. До этого автоматическое списание приостановлено.'
                : 'Confirm units in the editor to enable automatic consumption.'}</p>}
              {p.notes && <p style={{ fontSize: 13, color: '#4a5568', margin: '8px 0 0' }}>{p.notes}</p>}

              <div style={{ display: 'flex', flexWrap: 'wrap', gap: 8, marginTop: 12 }}>
                <button style={smallBtn} onClick={() => addToShoppingList(p)}>
                  {language === 'ru' ? '🛒 В список покупок' : '🛒 Add to Shopping List'}
                </button>
                <button style={smallBtn} onClick={() => setEditing(p)}>
                  {language === 'ru' ? 'Изменить' : 'Edit'}
                </button>
                <button
                  style={{ ...smallBtn, borderColor: '#c0392b', color: '#c0392b' }}
                  onClick={() => setDeleting(p)}
                >
                  {language === 'ru' ? 'Удалить' : 'Delete'}
                </button>
              </div>
            </div>
          )
        })}
      </div>

      {deleting && (
        <ConfirmDialog
          titleId="delete-product-title"
          title={language === 'ru' ? `Удалить «${deleting.name}»?` : `Delete "${deleting.name}"?`}
          description={language === 'ru'
            ? 'История покупок сохранится, но связь с товаром будет удалена.'
            : 'Its shopping-list history will be kept but unlinked.'}
          onCancel={() => setDeleting(null)}
          onConfirm={() => removeProduct(deleting)}
        />
      )}

      {editing && (
        <ProductFormModal
          initial={editing === 'new' ? null : editing}
          submitting={submitting}
          onSubmit={saveProduct}
          onClose={() => setEditing(null)}
        />
      )}
    </main>
  )
}
