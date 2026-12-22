import React, { useEffect, useRef, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { api } from '../api'

export default function SellPage() {
  const navigate = useNavigate()
  const [session, setSession] = useState(null)
  const [products, setProducts] = useState([])
  const [showSummary, setShowSummary] = useState(false)
  const [finalSummary, setFinalSummary] = useState(null)
  // serialize sales so rapid tapping cannot apply responses out of order
  const queue = useRef(Promise.resolve())

  useEffect(() => {
    ;(async () => {
      const open = await api('/api/sessions/open')
      if (!open.data) { navigate('/login'); return }
      setSession(open.data)
      const p = await api('/api/products?active=true')
      setProducts(p.data || [])
    })()
  }, [])

  function add(product) {
    queue.current = queue.current.then(async () => {
      const r = await api('/api/sessions/' + session.id + '/lines', {
        method: 'POST',
        body: JSON.stringify({ productId: product.id, quantity: 1 })
      })
      if (r.status === 200) setSession(r.data)
      else alert(product.name + ' konnte nicht verkauft werden (' + r.status + ')')
    })
  }

  function revertLast() {
    queue.current = queue.current.then(async () => {
      const r = await api('/api/sessions/' + session.id + '/lines/last', { method: 'DELETE' })
      if (r.status === 200) setSession(r.data)
      else alert('Letzten Artikel konnte nicht storniert werden (' + r.status + ')')
    })
  }

  async function logout() {
    await queue.current
    const r = await api('/api/sessions/' + session.id + '/close', { method: 'POST' })
    if (r.status === 200) {
      setFinalSummary(r.data)
      setShowSummary(true)
    }
  }

  function summaryRows(s) {
    return s.lines.map(l => (
      <tr key={l.productId}>
        <td>{l.productName}</td>
        <td>{l.quantity}</td>
        <td>{Number(l.net).toFixed(2)}</td>
      </tr>
    ))
  }

  return (
    <>
      <section id="sessionView" hidden={showSummary}>
        <p id="sessionInfo">
          {session ? `Benutzer: ${session.userName} | Startkasse: ${Number(session.startCash).toFixed(2)} €` : ''}
        </p>
        <div id="products" className="grid">
          {products.map(p => (
            <button key={p.id} onClick={() => add(p)}>
              {p.name + '\n' + Number(p.price).toFixed(2) + ' €'}
            </button>
          ))}
        </div>
        <h2>Aktuelle Sitzung</h2>
        <table id="summary">
          <tbody>
            <tr><th>Artikel</th><th>Menge</th><th>Netto €</th></tr>
            {session && summaryRows(session)}
          </tbody>
        </table>
        <p>Netto: <span id="net" className="net">{session ? Number(session.net).toFixed(2) : ''}</span> €</p>
        <button onClick={revertLast} disabled={!session || session.lines.length === 0}>Letzten Artikel stornieren</button>
        <button onClick={logout}>Abmelden &amp; zusammenfassen</button>
      </section>

      {showSummary && finalSummary && (
        <div id="logoutSummary" className="modal-overlay">
          <div className="modal">
            <h2>Sitzungsübersicht</h2>
            <p id="summaryInfo">{`Benutzer: ${finalSummary.userName} | verkaufte Artikel: ${finalSummary.totalQuantity}`}</p>
            <table id="finalSummary">
              <tbody>
                <tr><th>Artikel</th><th>Menge</th><th>Netto €</th></tr>
                {summaryRows(finalSummary)}
              </tbody>
            </table>
            <p>Netto: <span id="finalNet" className="net">{Number(finalSummary.net).toFixed(2)}</span> €</p>
            <button onClick={() => { setShowSummary(false); navigate('/login') }}>Schließen</button>
          </div>
        </div>
      )}
    </>
  )
}
