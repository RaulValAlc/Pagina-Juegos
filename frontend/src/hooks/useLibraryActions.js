import { useCallback, useState } from 'react'
import { gamesApi } from '../api/endpoints'
import { useToast } from '../context/ToastContext'
import { getErrorMessage } from '../lib/errors'
import { STATUS_LABELS } from '../lib/constants'

/** Acciones comunes sobre juegos de la biblioteca (cambiar estado, eliminar con confirmación). */
export default function useLibraryActions({ onChanged, onRemoved } = {}) {
  const toast = useToast()
  const [pendingDelete, setPendingDelete] = useState(null)

  const changeStatus = useCallback(async (game, status) => {
    try {
      const updated = await gamesApi.setStatus(game.id, status)
      toast.success(`«${game.name}» marcado como ${STATUS_LABELS[status].toLowerCase()}`)
      onChanged?.(updated)
    } catch (err) {
      toast.error(getErrorMessage(err))
    }
  }, [toast, onChanged])

  const confirmDelete = useCallback(async () => {
    const game = pendingDelete
    try {
      await gamesApi.remove(game.id)
      toast.success(`«${game.name}» eliminado de tu biblioteca`)
      onRemoved?.(game)
    } catch (err) {
      toast.error(getErrorMessage(err))
      throw err
    }
  }, [pendingDelete, toast, onRemoved])

  return { changeStatus, pendingDelete, requestDelete: setPendingDelete, cancelDelete: () => setPendingDelete(null), confirmDelete }
}
