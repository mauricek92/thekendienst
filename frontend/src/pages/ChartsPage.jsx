import React, { useEffect, useRef, useState } from 'react'
import Chart from 'chart.js/auto'

export default function ChartsPage() {
  const [preset, setPreset] = useState('all')
  const [from, setFrom] = useState('')
  const [to, setTo] = useState('')
  const sessionsCanvas = useRef(null)
  const productsCanvas = useRef(null)
  const sessionsChart = useRef(null)
  const productsChart = useRef(null)

  function iso(d) {
    return d.toISOString().slice(0, 10)
  }

  function rangeParams() {
    const now = new Date()
    let f = null
    let t = null
    if (preset === 'today') { f = iso(now); t = iso(now) }
    else if (preset === 'week') {
      const day = (now.getDay() + 6) % 7 // Montag
      f = iso(new Date(now.getFullYear(), now.getMonth(), now.getDate() - day))
      t = iso(now)
    } else if (preset === 'month') {
      f = iso(new Date(now.getFullYear(), now.getMonth(), 1))
      t = iso(now)
    } else if (preset === 'custom') {
      f = from || null
      t = to || null
    }
    const params = new URLSearchParams()
    if (f) params.set('from', f)
    if (t) params.set('to', t)
    return params.toString()
  }

  async function loadCharts() {
    const params = rangeParams()
    const suffix = params ? '?' + params : ''
    const [sessions, sold] = await Promise.all([
      fetch('/api/charts/sessions-per-user' + suffix).then(r => r.json()),
      fetch('/api/charts/products-sold' + suffix).then(r => r.json())
    ])
    if (sessionsChart.current) sessionsChart.current.destroy()
    if (productsChart.current) productsChart.current.destroy()
    sessionsChart.current = new Chart(sessionsCanvas.current, {
      type: 'bar',
      data: {
        labels: sessions.map(s => s.user),
        datasets: [{ label: 'Beendete Sitzungen', data: sessions.map(s => s.sessions) }]
      },
      options: { scales: { y: { beginAtZero: true, ticks: { precision: 0 } } } }
    })
    productsChart.current = new Chart(productsCanvas.current, {
      type: 'bar',
      data: {
        labels: sold.map(s => s.product),
        datasets: [{ label: 'Verkaufte Einheiten', data: sold.map(s => s.quantity) }]
      },
      options: { scales: { y: { beginAtZero: true, ticks: { precision: 0 } } } }
    })
  }

  useEffect(() => { loadCharts() }, [preset])

  return (
    <>
      <section>
        <label>
          Zeitraum:{' '}
          <select id="preset" value={preset} onChange={e => setPreset(e.target.value)}>
            <option value="all">Gesamter Zeitraum</option>
            <option value="today">Heute</option>
            <option value="week">Diese Woche</option>
            <option value="month">Dieser Monat</option>
            <option value="custom">Benutzerdefinierter Zeitraum</option>
          </select>
        </label>
        <input id="from" type="date" value={from} onChange={e => setFrom(e.target.value)} style={{ display: preset === 'custom' ? 'inline' : 'none' }} />
        <input id="to" type="date" value={to} onChange={e => setTo(e.target.value)} style={{ display: preset === 'custom' ? 'inline' : 'none' }} />
        <button onClick={loadCharts}>Übernehmen</button>
      </section>

      <section>
        <h2>Beendete Sitzungen pro Benutzer</h2>
        <canvas id="sessionsChart" ref={sessionsCanvas}></canvas>
      </section>
      <section>
        <h2>Verkaufte Produkte</h2>
        <canvas id="productsChart" ref={productsCanvas}></canvas>
      </section>
    </>
  )
}
