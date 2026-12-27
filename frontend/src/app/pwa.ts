/** Registers the service worker (production builds only: the dev server serves modules, not hashed assets). */
export function registerServiceWorker() {
  if (!import.meta.env.PROD || !('serviceWorker' in navigator)) return
  window.addEventListener('load', () => {
    navigator.serviceWorker.register('/sw.js').catch(() => undefined)
  })
}

/** Deletes the saved copies of private data (children, fees, results) when the session ends on this device. */
export function clearPrivateCaches() {
  if (!('serviceWorker' in navigator)) return
  navigator.serviceWorker.ready
    .then((registration) => registration.active?.postMessage({ type: 'CLEAR_PRIVATE' }))
    .catch(() => undefined)
  if ('caches' in window) {
    void caches.keys().then((keys) => Promise.all(keys.filter((k) => k.startsWith('data-')).map((k) => caches.delete(k))))
  }
}
