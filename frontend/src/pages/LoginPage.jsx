import React, { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { api } from '../api'
import { parseMoney } from '../money'

export default function LoginPage() {
  const navigate = useNavigate()
  const [users, setUsers] = useState([])
  const [search, setSearch] = useState('')
  const [selectedUser, setSelectedUser] = useState(null)
  const [startCash, setStartCash] = useState('150.00')
  const [conflict, setConflict] = useState(null)
  const [pendingStart, setPendingStart] = useState(null)

  async function loadUsers(q) {
    const { data } = await api('/api/users?query=' + encodeURIComponent(q))
    setUsers(data || [])
  }

  useEffect(() => {
    ;(async () => {
      const open = await api('/api/sessions/open')
      if (open.data) { navigate('/sell'); return }
      loadUsers('')
    })()
  }, [])

  async function startSession() {
    if (!selectedUser) { alert('Bitte einen Benutzer auswählen'); return }
    const cash = parseMoney(startCash)
    if (Number.isNaN(cash) || cash < 0) { alert('Ungültige Startkasse'); return }
    const r = await api('/api/sessions', {
      method: 'POST',
      body: JSON.stringify({ userId: selectedUser.id, startCash: cash })
    })
    if (r.status === 200) {
      navigate('/sell')
    } else if (r.status === 409) {
      setPendingStart({ userId: selectedUser.id, startCash: cash })
      setConflict(r.data)
    } else {
      alert('Sitzung konnte nicht gestartet werden (' + r.status + ')')
    }
  }

  async function closeAndContinue() {
    const open = await api('/api/sessions/open')
    if (open.data) await api('/api/sessions/' + open.data.id + '/close', { method: 'POST' })
    if (pendingStart) {
      const r = await api('/api/sessions', { method: 'POST', body: JSON.stringify(pendingStart) })
      if (r.status === 200) { navigate('/sell'); return }
    }
    setConflict(null)
    loadUsers(search)
  }

  return (
    <>
      <section id="login" hidden={conflict !== null}>
        <h2>Thekendienst starten</h2>
        <input
          id="search"
          placeholder="Name suchen…"
          value={search}
          autoComplete="off"
          onChange={e => { setSearch(e.target.value); loadUsers(e.target.value) }}
        />
        <ul id="users">
          {users.map(u => (
            <li
              key={u.id}
              className={selectedUser && selectedUser.id === u.id ? 'selected' : ''}
              onClick={() => setSelectedUser(u)}
            >
              {u.name}
            </li>
          ))}
        </ul>
        <p id="selected">{selectedUser ? 'Ausgewählt: ' + selectedUser.name : ''}</p>
        <label>
          Startkasse (€):{' '}
          <input id="startCash" type="text" inputMode="decimal" value={startCash} onChange={e => setStartCash(e.target.value)} />
        </label>
        <button onClick={startSession}>Thekendienst starten</button>
      </section>

      <section id="openPrompt" hidden={conflict === null}>
        <h2>Eine andere Sitzung ist noch offen</h2>
        <p id="openInfo">
          {conflict
            ? `Sitzung von ${conflict.userName} ist noch offen (Netto ${conflict.net} €, ${conflict.totalQuantity} Artikel). Schließen und fortfahren?`
            : ''}
        </p>
        <button onClick={closeAndContinue}>Sitzung schließen &amp; fortfahren</button>
        <button onClick={() => setConflict(null)}>Abbrechen</button>
      </section>
    </>
  )
}
