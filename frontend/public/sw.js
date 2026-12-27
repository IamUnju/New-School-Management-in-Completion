/*
 * Service worker of the school PWA (parent portal first), written for slow 3G and offline use.
 *  - App shell: index.html, manifest and icons are cached at install; hashed /assets/* are cached on first use
 *    (cache-first: their names change with every build).
 *  - Pages: network first, falling back to the cached shell, so the app opens without a connection.
 *  - Last-viewed data: GET JSON from the portal and "my timetable" endpoints is network-first with a time limit; when
 *    the network is down or too slow the last saved answer is served (marked with X-Served-From: sw-cache).
 *  - Private data never outlives the session: the page posts CLEAR_PRIVATE on sign-out and the data cache is deleted.
 *  - Nothing else from /api is cached (sign-in, payments, PDFs, staff screens).
 */
const VERSION = 'v1'
const SHELL = `shell-${VERSION}`
const ASSETS = `assets-${VERSION}`
const DATA = `data-${VERSION}`
const SHELL_FILES = ['/', '/index.html', '/manifest.webmanifest', '/favicon.svg', '/icons/icon-192.png', '/icons/icon-512.png']
const DATA_PATHS = [/^\/api\/v1\/portal\//, /^\/api\/v1\/timetable\/my$/, /^\/api\/v1\/my\/assignments$/]
const NETWORK_TIMEOUT_MS = 6000
const MAX_DATA_ENTRIES = 120

self.addEventListener('install', (event) => {
  event.waitUntil(caches.open(SHELL).then((cache) => cache.addAll(SHELL_FILES)).then(() => self.skipWaiting()))
})

self.addEventListener('activate', (event) => {
  const keep = new Set([SHELL, ASSETS, DATA])
  event.waitUntil(
    caches.keys()
      .then((keys) => Promise.all(keys.filter((key) => !keep.has(key)).map((key) => caches.delete(key))))
      .then(() => self.clients.claim()),
  )
})

self.addEventListener('message', (event) => {
  if (event.data && event.data.type === 'CLEAR_PRIVATE') {
    event.waitUntil(caches.delete(DATA))
  }
})

self.addEventListener('fetch', (event) => {
  const request = event.request
  if (request.method !== 'GET') return
  const url = new URL(request.url)
  if (url.origin !== self.location.origin) return

  if (request.mode === 'navigate') {
    event.respondWith(networkFirstPage(request))
  } else if (url.pathname.startsWith('/assets/')) {
    event.respondWith(cacheFirst(request, ASSETS))
  } else if (DATA_PATHS.some((pattern) => pattern.test(url.pathname))) {
    event.respondWith(networkFirstData(request))
  }
})

async function networkFirstPage(request) {
  try {
    const response = await fetch(request)
    if (response.ok) {
      const cache = await caches.open(SHELL)
      cache.put('/index.html', response.clone())
    }
    return response
  } catch {
    return (await caches.match('/index.html')) || Response.error()
  }
}

async function cacheFirst(request, cacheName) {
  const cached = await caches.match(request)
  if (cached) return cached
  const response = await fetch(request)
  if (response.ok) {
    const cache = await caches.open(cacheName)
    cache.put(request, response.clone())
  }
  return response
}

/** Network first with a time limit; the saved answer when offline or too slow. Only successful JSON is saved. */
async function networkFirstData(request) {
  const cache = await caches.open(DATA)
  const network = fetch(request).then(async (response) => {
    const type = response.headers.get('Content-Type') || ''
    if (response.ok && type.includes('application/json')) {
      await cache.put(request, response.clone())
      trim(cache)
    }
    return response
  })
  const cached = await cache.match(request)
  if (!cached) return network
  const timeout = new Promise((resolve) => setTimeout(() => resolve(null), NETWORK_TIMEOUT_MS))
  try {
    const first = await Promise.race([network, timeout])
    return first || markCached(cached)
  } catch {
    return markCached(cached)
  }
}

function markCached(response) {
  const headers = new Headers(response.headers)
  headers.set('X-Served-From', 'sw-cache')
  return response.blob().then((body) => new Response(body, { status: response.status, statusText: response.statusText, headers }))
}

async function trim(cache) {
  const keys = await cache.keys()
  for (let i = 0; i < keys.length - MAX_DATA_ENTRIES; i++) {
    await cache.delete(keys[i])
  }
}
