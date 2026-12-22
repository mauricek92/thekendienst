export async function api(path, opts = {}) {
  const headers = { 'Content-Type': 'application/json', ...(opts.headers || {}) }
  const token = sessionStorage.getItem('adminToken')
  if (token) headers['X-Admin-Token'] = token
  const r = await fetch(path, { ...opts, headers })
  const data = await r.json().catch(() => null)
  if (r.status === 401 && !path.endsWith('/unlock')) {
    sessionStorage.removeItem('adminToken')
  }
  return { status: r.status, data }
}
