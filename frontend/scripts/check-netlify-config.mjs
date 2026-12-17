// Comprobación previa al despliegue en Netlify: evita publicar una web que no puede hablar con el backend.
import { readFileSync } from 'node:fs'

const toml = readFileSync(new URL('../netlify.toml', import.meta.url), 'utf8')
const problems = []

if (/^\s*to\s*=.*BACKEND_DOMAIN_AQUI/m.test(toml)) {
  problems.push('netlify.toml: sustituye BACKEND_DOMAIN_AQUI por el dominio de tu servidor backend.')
}
const secret = process.env.NETLIFY_PROXY_SECRET || ''
if (process.env.NETLIFY && secret.length < 32) {
  problems.push('Define NETLIFY_PROXY_SECRET (mínimo 32 caracteres, ámbito Builds + Runtime) en Netlify > Environment variables.')
}

if (problems.length) {
  console.error('\n[check-netlify-config] Despliegue detenido:\n  - ' + problems.join('\n  - ') + '\n')
  process.exit(1)
}
console.log('[check-netlify-config] OK')
