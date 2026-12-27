import { createRoot } from 'react-dom/client'
import App from './App.jsx'
import './styles.css'

createRoot(document.getElementById('root')).render(<App />)

if ('serviceWorker' in navigator && import.meta.env.PROD) {
  navigator.serviceWorker.register('/sw.js').then(() => {
    // Cache this build's assets on the first visit, so the next one works offline.
    caches.open('krikbuzz-v1').then((cache) => {
      const assets = [...document.querySelectorAll('script[src], link[rel=stylesheet]')].map((el) => el.src || el.href)
      cache.addAll(assets)
    })
  })
}
