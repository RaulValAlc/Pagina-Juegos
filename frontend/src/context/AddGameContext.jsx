import { createContext, useCallback, useContext, useMemo, useState } from 'react'
import AddGameModal from '../components/games/AddGameModal'

const AddGameContext = createContext(null)

/**
 * Permite abrir el buscador para añadir juegos desde cualquier página.
 * `revision` aumenta tras cada alta para que las páginas recarguen sus datos.
 */
export function AddGameProvider({ children }) {
  const [state, setState] = useState({ open: false, destination: 'library' })
  const [revision, setRevision] = useState(0)

  const openAddGame = useCallback((destination = 'library') => setState({ open: true, destination }), [])
  const close = useCallback(() => setState(s => ({ ...s, open: false })), [])
  const notifyChanged = useCallback(() => setRevision(r => r + 1), [])

  const value = useMemo(() => ({ openAddGame, revision, notifyChanged }), [openAddGame, revision, notifyChanged])
  return (
    <AddGameContext.Provider value={value}>
      {children}
      {state.open && (
        <AddGameModal initialDestination={state.destination} onClose={close} onAdded={notifyChanged} />
      )}
    </AddGameContext.Provider>
  )
}

export function useAddGame() {
  const ctx = useContext(AddGameContext)
  if (!ctx) throw new Error('useAddGame must be used within an AddGameProvider')
  return ctx
}
