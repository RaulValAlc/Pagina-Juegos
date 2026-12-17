import { describe, expect, it } from 'vitest'
import { formatPrice, formatSignedPrice, yearOf } from '../lib/format'
import { getErrorMessage, getFieldErrors } from '../lib/errors'
import { buildRows } from '../components/prices/PriceHistoryChart'
import { validateRegistration, passwordStrength } from '../pages/Register'
import { normalizeQuery } from '../hooks/useCatalogSearch'

const nbsp = s => s.replace(/\s/g, ' ')

describe('format', () => {
  it('formats euros in Spanish locale', () => {
    expect(nbsp(formatPrice(19.99))).toBe('19,99 €')
    expect(formatPrice(null)).toBe('—')
    expect(nbsp(formatSignedPrice(-2.5))).toBe('−2,50 €')
    expect(nbsp(formatSignedPrice(3))).toBe('+3,00 €')
  })
  it('extracts year', () => {
    expect(yearOf('2017-03-03')).toBe(2017)
    expect(yearOf(null)).toBeNull()
  })
})

describe('errors', () => {
  it('uses backend message when present', () => {
    expect(getErrorMessage({ response: { status: 401, data: { message: 'Usuario o contraseña incorrectos' } } }))
      .toBe('Usuario o contraseña incorrectos')
  })
  it('handles network errors and cancellations', () => {
    expect(getErrorMessage({ code: 'ERR_NETWORK' })).toMatch(/conectar/)
    expect(getErrorMessage({ code: 'ERR_CANCELED' })).toBeNull()
    expect(getErrorMessage({ response: { status: 429, data: {} } })).toMatch(/Demasiadas/)
  })
  it('returns field errors', () => {
    expect(getFieldErrors({ response: { data: { errors: { email: 'x' } } } })).toEqual({ email: 'x' })
    expect(getFieldErrors(undefined)).toEqual({})
  })
})

describe('registration validation', () => {
  it('accepts valid data', () => {
    expect(validateRegistration({ username: 'raul_1', email: 'a@b.es', password: 'Secreta123', confirm: 'Secreta123' })).toEqual({})
  })
  it('rejects invalid data', () => {
    const e = validateRegistration({ username: 'a', email: 'no', password: 'solotexto', confirm: 'x' })
    expect(Object.keys(e).sort()).toEqual(['confirm', 'email', 'password', 'username'])
  })
  it('scores password strength', () => {
    expect(passwordStrength('abc')).toBe(0)
    expect(passwordStrength('Abcdefgh1234!')).toBe(4)
  })
})

describe('search query normalization', () => {
  it('trims, collapses spaces and lowercases', () => {
    expect(normalizeQuery('  Elden   RING ')).toBe('elden ring')
  })
})

describe('price history rows', () => {
  const data = {
    stores: [
      { storeKey: 'steam', storeName: 'Steam', points: [
        { t: '2026-01-01T00:00:00Z', price: 20, discountPercent: 0 },
        { t: '2026-01-05T00:00:00Z', price: 10, discountPercent: 50 }
      ] },
      { storeKey: 'itad:6', storeName: 'Fanatical', points: [{ t: '2026-01-03T00:00:00Z', price: 12, discountPercent: 40 }] }
    ]
  }
  it('merges series by time and extends to now', () => {
    const { rows } = buildRows(data)
    expect(rows).toHaveLength(4)
    expect(rows[0].steam).toBe(20)
    expect(rows[1]['itad:6']).toBe(12)
    expect(rows[3].steam).toBe(10)
    expect(rows[3]['itad:6']).toBe(12)
  })
  it('detects price changes, newest first', () => {
    const { changes } = buildRows(data)
    expect(changes).toEqual([{ store: 'Steam', t: '2026-01-05T00:00:00Z', from: 20, to: 10, diff: -10 }])
  })
  it('hides stores', () => {
    const { rows } = buildRows(data, new Set(['steam']))
    expect(rows.every(r => r.steam === undefined)).toBe(true)
  })
  it('handles empty data', () => {
    expect(buildRows(null)).toEqual({ rows: [], changes: [] })
  })
})

describe('arranque del servidor gratuito', () => {
  it('detecta cuándo el servidor se está despertando', async () => {
    const { isServerWaking } = await import('../api/client')
    expect(isServerWaking({ response: { status: 504 } })).toBe(true)
    expect(isServerWaking({ response: { status: 502 } })).toBe(true)
    expect(isServerWaking({ code: 'ERR_NETWORK' })).toBe(true)
    expect(isServerWaking({ response: { status: 401 } })).toBe(false)
    expect(isServerWaking({ code: 'ERR_CANCELED' })).toBe(false)
  })

  it('muestra un mensaje claro si el proxy agota el tiempo', async () => {
    const { getErrorMessage } = await import('../lib/errors')
    expect(getErrorMessage({ response: { status: 504, data: '' } })).toMatch(/despertando/)
  })
})
