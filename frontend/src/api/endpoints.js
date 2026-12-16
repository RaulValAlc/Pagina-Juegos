import api from './client'

const data = promise => promise.then(r => r.data)

export const authApi = {
  me: () => data(api.get('/auth/me')),
  login: (username, password) => data(api.post('/auth/login', { username, password })),
  register: payload => data(api.post('/auth/register', payload)),
  logout: () => api.post('/auth/logout')
}

export const catalogApi = {
  search: (q, signal) => data(api.get('/catalog/search', { params: { q }, signal })),
  status: () => data(api.get('/catalog/status')),
  detail: id => data(api.get(`/catalog/${id}`)),
  prices: id => data(api.get(`/catalog/${id}/prices`)),
  refreshPrices: id => data(api.post(`/catalog/${id}/prices/refresh`)),
  history: (id, range) => data(api.get(`/catalog/${id}/price-history`, { params: { range } }))
}

export const gamesApi = {
  list: params => data(api.get('/games', { params })),
  filters: () => data(api.get('/games/filters')),
  get: id => data(api.get(`/games/${id}`)),
  add: payload => data(api.post('/games', payload)),
  update: (id, payload) => data(api.put(`/games/${id}`, payload)),
  setStatus: (id, status) => data(api.patch(`/games/${id}/status`, null, { params: { status } })),
  remove: id => api.delete(`/games/${id}`),
  saveReview: (id, payload) => data(api.put(`/games/${id}/reviews`, payload)),
  deleteReview: id => api.delete(`/games/${id}/reviews`)
}

export const wishlistApi = {
  list: sort => data(api.get('/wishlist', { params: { sort } })),
  add: payload => data(api.post('/wishlist', payload)),
  update: (id, payload) => data(api.patch(`/wishlist/${id}`, payload)),
  remove: id => api.delete(`/wishlist/${id}`),
  purchase: id => data(api.post(`/wishlist/${id}/purchase`))
}

export const rankingsApi = {
  list: listName => data(api.get('/rankings', { params: { listName } })),
  lists: () => data(api.get('/rankings/lists')),
  add: payload => data(api.post('/rankings', payload)),
  remove: id => api.delete(`/rankings/${id}`),
  reorder: (id, position) => data(api.patch(`/rankings/${id}/reorder`, null, { params: { position } }))
}

export const dashboardApi = {
  get: () => data(api.get('/dashboard'))
}

export const notificationsApi = {
  list: (page = 0) => data(api.get('/notifications', { params: { page, size: 15 } })),
  unreadCount: () => data(api.get('/notifications/unread-count')),
  markRead: id => api.post(`/notifications/${id}/read`),
  markAllRead: () => data(api.post('/notifications/read-all'))
}
