import { describe, expect, it, vi, beforeEach } from 'vitest'
import { render, screen, fireEvent, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import Stars from '../components/ui/Stars'
import DealBadge from '../components/prices/DealBadge'

vi.mock('../api/endpoints', () => ({
  authApi: {
    me: vi.fn(() => Promise.reject({ response: { status: 401 } })),
    login: vi.fn(),
    register: vi.fn(),
    logout: vi.fn()
  }
}))

import { authApi } from '../api/endpoints'
import { AuthProvider } from '../context/AuthContext'
import Login from '../pages/Login'

describe('Stars', () => {
  it('is read-only without onChange', () => {
    render(<Stars value={3} />)
    expect(screen.getByRole('img', { name: '3 de 5 estrellas' })).toBeInTheDocument()
  })
  it('lets the user pick and clear a rating', () => {
    const onChange = vi.fn()
    render(<Stars value={2} onChange={onChange} />)
    fireEvent.click(screen.getByRole('radio', { name: '4 estrellas' }))
    expect(onChange).toHaveBeenCalledWith(4)
    fireEvent.click(screen.getByRole('radio', { name: '2 estrellas' }))
    expect(onChange).toHaveBeenCalledWith(null)
  })
})

describe('DealBadge', () => {
  it('shows a text label, not only a color', () => {
    render(<DealBadge status="NEW_LOW" />)
    expect(screen.getByText('Nuevo mínimo')).toHaveClass('badge-blue')
  })
  it('renders nothing for unknown status', () => {
    const { container } = render(<DealBadge status={undefined} />)
    expect(container).toBeEmptyDOMElement()
  })
})

describe('Login', () => {
  beforeEach(() => vi.clearAllMocks())

  const renderLogin = () => render(<MemoryRouter><AuthProvider><Login /></AuthProvider></MemoryRouter>)

  it('validates empty fields', async () => {
    renderLogin()
    fireEvent.click(screen.getByRole('button', { name: /entrar/i }))
    expect(await screen.findByRole('alert')).toHaveTextContent('Introduce tu usuario')
    expect(authApi.login).not.toHaveBeenCalled()
  })

  it('shows the server error message on wrong credentials', async () => {
    authApi.login.mockRejectedValueOnce({ response: { status: 401, data: { message: 'Usuario o contraseña incorrectos' } } })
    renderLogin()
    fireEvent.change(screen.getByLabelText('Usuario o email'), { target: { value: 'raul' } })
    fireEvent.change(screen.getByLabelText('Contraseña'), { target: { value: 'mala' } })
    fireEvent.click(screen.getByRole('button', { name: /entrar/i }))
    await waitFor(() => expect(screen.getByRole('alert')).toHaveTextContent('Usuario o contraseña incorrectos'))
    expect(authApi.login).toHaveBeenCalledWith('raul', 'mala')
  })
})
