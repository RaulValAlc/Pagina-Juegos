import { lazy, Suspense } from 'react'
import { BrowserRouter, Route, Routes } from 'react-router-dom'
import { AuthProvider } from './context/AuthContext'
import { ToastProvider } from './context/ToastContext'
import { ThemeProvider } from './context/ThemeContext'
import { AddGameProvider } from './context/AddGameContext'
import Layout from './components/layout/Layout'
import { FullLoader, ProtectedRoute, PublicOnlyRoute } from './components/layout/ProtectedRoute'
import Login from './pages/Login'
import Register from './pages/Register'
import Dashboard from './pages/Dashboard'
import Library from './pages/Library'
import Wishlist from './pages/Wishlist'
import NotFound from './pages/NotFound'

// La ficha (con Recharts) y los rankings se cargan bajo demanda.
const GameDetail = lazy(() => import('./pages/GameDetail'))
const Ranking = lazy(() => import('./pages/Ranking'))

export default function App() {
  return (
    <BrowserRouter>
      <ThemeProvider>
        <ToastProvider>
          <AuthProvider>
            <Suspense fallback={<FullLoader />}>
              <Routes>
                <Route element={<PublicOnlyRoute />}>
                  <Route path="/login" element={<Login />} />
                  <Route path="/register" element={<Register />} />
                </Route>
                <Route element={<ProtectedRoute />}>
                  <Route element={<AddGameProvider><Layout /></AddGameProvider>}>
                    <Route path="/" element={<Dashboard />} />
                    <Route path="/library" element={<Library />} />
                    <Route path="/wishlist" element={<Wishlist />} />
                    <Route path="/rankings" element={<Ranking />} />
                    <Route path="/games/:catalogId" element={<GameDetail />} />
                    <Route path="*" element={<NotFound />} />
                  </Route>
                </Route>
              </Routes>
            </Suspense>
          </AuthProvider>
        </ToastProvider>
      </ThemeProvider>
    </BrowserRouter>
  )
}
