import React, { useEffect, useState } from 'react'
import { api } from '../api'
import { parseMoney, formatMoney } from '../money'

export default function AdminPage() {
  const [unlocked, setUnlocked] = useState(false)
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [logoutError, setLogoutError] = useState('')
  const [products, setProducts] = useState([])
  const [users, setUsers] = useState([])
  const [adminDirectory, setAdminDirectory] = useState([])
  const [newProduct, setNewProduct] = useState({ name: '', price: '' })
  const [newUser, setNewUser] = useState({ name: '', role: 'USER', password: '' })
  const admins = users.filter(u => u.role === 'ADMIN')
  const [sessions, setSessions] = useState([])
  const [sessionDate, setSessionDate] = useState('')
  const [selectedSession, setSelectedSession] = useState(null)

  async function loadAdminDirectory() {
    const r = await api('/api/admin/directory')
    setAdminDirectory(r.data || [])
  }

  async function loadData() {
    const [p, u] = await Promise.all([api('/api/products'), api('/api/admin/users')])
    setProducts(p.data || [])
    setUsers(u.data || [])
    await loadAdminDirectory()
  }

  useEffect(() => {
    ;(async () => {
      await loadAdminDirectory()
      if (!sessionStorage.getItem('adminToken')) return
      const check = await api('/api/admin/users')
      if (check.status === 200) {
        setUnlocked(true)
        loadData()
      }
    })()
  }, [])

  async function loadSessions() {
    const r = await api('/api/admin/sessions' + (sessionDate ? '?date=' + sessionDate : ''))
    setSessions(r.data || [])
  }

  useEffect(() => {
    if (unlocked) loadSessions()
  }, [unlocked, sessionDate])

  async function selectSession(id) {
    const r = await api('/api/sessions/' + id + '/summary')
    if (r.status === 200) setSelectedSession(r.data)
  }

  async function unlock() {
    const r = await api('/api/admin/unlock', { method: 'POST', body: JSON.stringify({ password }) })
    if (r.status === 200) {
      sessionStorage.setItem('adminToken', r.data.token)
      setError('')
      setUnlocked(true)
      loadData()
    } else {
      setError('Falsches Passwort')
    }
  }

  function clearProtectedState() {
    sessionStorage.removeItem('adminToken')
    setUnlocked(false)
    setProducts([])
    setUsers([])
    setSessions([])
    setSelectedSession(null)
    setSessionDate('')
    setPassword('')
    setNewProduct({ name: '', price: '' })
    setNewUser({ name: '', role: 'USER', password: '' })
    setLogoutError('')
  }

  async function logout() {
    setLogoutError('')
    try {
      const r = await api('/api/admin/logout', { method: 'POST' })
      if (r.status === 200 || r.status === 401) {
        clearProtectedState()
      } else {
        setLogoutError('Abmelden fehlgeschlagen (' + r.status + ')')
      }
    } catch {
      setLogoutError('Abmelden fehlgeschlagen: Netzwerkfehler')
    }
  }

  async function createProduct() {
    const price = parseMoney(newProduct.price)
    if (Number.isNaN(price)) { alert('Ungültiger Preis'); return }
    const r = await api('/api/admin/products', {
      method: 'POST',
      body: JSON.stringify({ name: newProduct.name, price })
    })
    if (r.status === 200) {
      setNewProduct({ name: '', price: '' })
      loadData()
    } else {
      alert('Produkt konnte nicht erstellt werden (' + r.status + ')')
    }
  }

  async function updateProduct(id, changes) {
    await api('/api/admin/products/' + id, { method: 'PUT', body: JSON.stringify(changes) })
    loadData()
  }

  async function createUser() {
    const r = await api('/api/admin/users', {
      method: 'POST',
      body: JSON.stringify({
        name: newUser.name,
        role: newUser.role,
        password: newUser.password || null
      })
    })
    if (r.status === 200) {
      setNewUser({ name: '', role: 'USER', password: '' })
      loadData()
    } else {
      alert('Benutzer konnte nicht erstellt werden (' + r.status + ')')
    }
  }

  function roleLabel(role) {
    return role === 'ADMIN' ? 'Admin' : 'Benutzer'
  }

  return (
    <>
      <section id="adminDirectory">
        <h2>Admin-Kontakte</h2>
        <ul>
          {adminDirectory.map(a => (
            <li key={a.id}>{a.name}</li>
          ))}
        </ul>
      </section>

      <section id="unlock" hidden={unlocked}>
        <h2>Entsperren</h2>
        <input id="password" type="password" placeholder="Admin-Passwort" value={password} onChange={e => setPassword(e.target.value)} />
        <button onClick={unlock}>Entsperren</button>
        <p id="unlockError" className="error">{error}</p>
      </section>

      <div id="adminArea" hidden={!unlocked}>
        <button id="adminLogout" onClick={logout}>Abmelden</button>
        <p id="logoutError" className="error">{logoutError}</p>
        <section>
          <h2>Produkte</h2>
          <input id="newProductName" placeholder="Name" value={newProduct.name} onChange={e => setNewProduct({ ...newProduct, name: e.target.value })} />
          <input id="newProductPrice" type="text" inputMode="decimal" placeholder="Preis € (z. B. 1,50)" value={newProduct.price} onChange={e => setNewProduct({ ...newProduct, price: e.target.value })} />
          <button onClick={createProduct}>Produkt erstellen</button>
          <table id="productTable">
            <tbody>
              <tr><th>Name</th><th>Preis €</th><th>Aktiv</th><th></th></tr>
              {products.map(p => (
                <tr key={p.id}>
                  <td>{p.name}</td>
                  <td><input type="text" inputMode="decimal" id={'price-' + p.id} defaultValue={formatMoney(p.price)} /></td>
                  <td>{p.active ? 'ja' : 'nein'}</td>
                  <td>
                    <button onClick={() => {
                      const price = parseMoney(document.getElementById('price-' + p.id).value)
                      if (Number.isNaN(price)) { alert('Ungültiger Preis'); return }
                      updateProduct(p.id, { price })
                    }}>Speichern</button>{' '}
                    <button onClick={() => updateProduct(p.id, { active: !p.active })}>{p.active ? 'Deaktivieren' : 'Aktivieren'}</button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </section>

        <section>
          <h2>Sitzungen</h2>
          <input id="sessionDate" type="date" value={sessionDate} onChange={e => setSessionDate(e.target.value)} />
          <ul id="sessionList">
            {sessions.map(s => (
              <li key={s.id}>
                <button onClick={() => selectSession(s.id)}>
                  {`${s.userName} — ${new Date(s.startedAt).toLocaleString('de-DE')} — ${s.totalQuantity} Artikel, ${Number(s.net).toFixed(2)} €${s.open ? ' (offen)' : ''}`}
                </button>
              </li>
            ))}
          </ul>
          {selectedSession && (
            <div id="sessionDetail">
              <h3>{`${selectedSession.userName} — ${new Date(selectedSession.startedAt).toLocaleString('de-DE')}`}</h3>
              <table id="sessionDetailLines">
                <tbody>
                  <tr><th>Artikel</th><th>Menge</th><th>Netto €</th></tr>
                  {selectedSession.lines.map(l => (
                    <tr key={l.productId}><td>{l.productName}</td><td>{l.quantity}</td><td>{Number(l.net).toFixed(2)}</td></tr>
                  ))}
                </tbody>
              </table>
              <p>Netto: {Number(selectedSession.net).toFixed(2)} €</p>
            </div>
          )}
        </section>

        <section>
          <h2>Registrierte Admin-Benutzer</h2>
          <ul id="adminUsers">
            {admins.map(a => (
              <li key={a.id}>{a.name}</li>
            ))}
          </ul>
        </section>

        <section>
          <h2>Benutzer</h2>
          <input id="newUserName" placeholder="Name" value={newUser.name} onChange={e => setNewUser({ ...newUser, name: e.target.value })} />
          <select id="newUserRole" value={newUser.role} onChange={e => setNewUser({ ...newUser, role: e.target.value })}>
            <option value="USER">Benutzer</option>
            <option value="ADMIN">Admin</option>
          </select>
          <input id="newUserPassword" type="text" placeholder="Passwort (nur für Admins)" value={newUser.password} onChange={e => setNewUser({ ...newUser, password: e.target.value })} />
          <button onClick={createUser}>Benutzer erstellen</button>
          <table id="userTable">
            <tbody>
              <tr><th>Name</th><th>Rolle</th></tr>
              {users.map(u => (
                <tr key={u.id}><td>{u.name}</td><td>{roleLabel(u.role)}</td></tr>
              ))}
            </tbody>
          </table>
        </section>
      </div>
    </>
  )
}
