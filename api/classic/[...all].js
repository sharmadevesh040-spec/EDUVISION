// Vercel catch-all for the server-rendered classic portal.
// Route: /classic/*  (vercel.json rewrites /classic/:path* here)
//
// The portal is a Java Servlet + HttpSession app, so it only works when the
// Spring Boot backend is deployed. Set EDUVISION_API_URL to proxy to it.
const API_BASE = (process.env.EDUVISION_API_URL || '').replace(/\/+$/, '')

function sendHtml(res, code, html) {
  res.statusCode = code
  res.setHeader('Content-Type', 'text/html; charset=utf-8')
  res.end(html)
}

function readRawBody(req) {
  return new Promise((resolve) => {
    const chunks = []
    req.on('data', (chunk) => chunks.push(Buffer.from(chunk)))
    req.on('end', () => resolve(Buffer.concat(chunks)))
    req.on('error', () => resolve(Buffer.alloc(0)))
  })
}

module.exports = async (req, res) => {
  if (!API_BASE) {
    return sendHtml(res, 503, `<!doctype html><html><head><meta charset="utf-8">
<title>Classic portal</title></head><body style="font-family:system-ui;padding:40px;max-width:640px;margin:auto">
<h1>Classic portal offline</h1>
<p>The server-rendered classic portal runs on the Java backend.</p>
<p>Deploy the backend, then set <code>EDUVISION_API_URL</code> for this Vercel project
and redeploy. The modern app is still available at <a href="/">/</a>.</p>
</body></html>`)
  }

  const headers = {}
  for (const [key, value] of Object.entries(req.headers || {})) {
    const lower = key.toLowerCase()
    if (lower === 'host' || lower === 'connection' || lower === 'content-length') continue
    headers[key] = value
  }

  const init = { method: req.method, headers, redirect: 'manual' }
  if (req.method !== 'GET' && req.method !== 'HEAD') {
    init.body = await readRawBody(req)
  }

  // /classic/* is rewritten to /api/classic/*; the backend expects the original path.
  const targetPath = (req.url || '/classic').replace(/^\/api\/classic/, '/classic')

  const upstream = await fetch(`${API_BASE}${targetPath}`, init)
  res.statusCode = upstream.status
  const setCookies =
    typeof upstream.headers.getSetCookie === 'function' ? upstream.headers.getSetCookie() : []

  upstream.headers.forEach((value, key) => {
    const lower = key.toLowerCase()
    if (lower === 'transfer-encoding' || lower === 'content-encoding' || lower === 'connection') return
    if (lower === 'set-cookie') return
    res.setHeader(key, value)
  })
  if (setCookies.length > 0) {
    res.setHeader('Set-Cookie', setCookies)
  }
  res.end(Buffer.from(await upstream.arrayBuffer()))
}
