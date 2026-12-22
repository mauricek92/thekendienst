import React from 'react'
import { HashRouter, Routes, Route, Navigate, NavLink } from 'react-router-dom'
import LoginPage from './pages/LoginPage'
import SellPage from './pages/SellPage'
import AdminPage from './pages/AdminPage'
import ChartsPage from './pages/ChartsPage'

export default function App() {
  return (
    <HashRouter>
      <h1>Thekendienst</h1>
      <nav>
        <NavLink to="/login">Anmelden</NavLink>
        <NavLink to="/sell">Thekendienst</NavLink>
        <NavLink to="/charts">Diagramme</NavLink>
        <NavLink to="/admin">Admin</NavLink>
      </nav>
      <Routes>
        <Route path="/" element={<Navigate to="/login" />} />
        <Route path="/login" element={<LoginPage />} />
        <Route path="/sell" element={<SellPage />} />
        <Route path="/admin" element={<AdminPage />} />
        <Route path="/charts" element={<ChartsPage />} />
      </Routes>
    </HashRouter>
  )
}
