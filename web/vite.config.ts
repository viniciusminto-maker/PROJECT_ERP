import { readdirSync, readFileSync } from 'node:fs'
import { join } from 'node:path'
import react from '@vitejs/plugin-react'
import { defineConfig, type Plugin } from 'vite'

/*
 * Painel novo (React + TypeScript). É servido pela API Java em /novo/ (dist/<ambiente>/novo — scripts/build.js copia
 * este build para cada ambiente). base './' = caminhos relativos: funciona em /novo/ sem configurar o servidor.
 * Desenvolvimento: `npm run dev` com a API em VITE_API (padrão http://localhost:3000) pelo proxy (mesma origem = cookie).
 */

/*
 * Modelos do reconhecimento de rosto (face-api 1.7.13): os MESMOS arquivos do app (ponto-mobile/www/models), para o
 * descritor da foto cadastrada sair igual ao que o aparelho calcula. Vão para dist/modelos (CSP: só a própria origem);
 * no desenvolvimento são servidos direto da pasta do app. Sem cópia duplicada no repositório.
 */
const PASTA_MODELOS = join(__dirname, '..', 'ponto-mobile', 'www', 'models')
function modelosRosto(): Plugin {
  return {
    name: 'modelos-rosto',
    configureServer(server) {
      server.middlewares.use('/modelos/', (req, res, next) => {
        const nome = (req.url ?? '').replace(/^\//, '').split('?')[0] ?? ''
        if (!/^[\w.-]+$/.test(nome)) return next()
        try {
          res.setHeader('Content-Type', nome.endsWith('.json') ? 'application/json' : 'application/octet-stream')
          res.end(readFileSync(join(PASTA_MODELOS, nome)))
        } catch {
          next()
        }
      })
    },
    generateBundle() {
      for (const nome of readdirSync(PASTA_MODELOS)) this.emitFile({ type: 'asset', fileName: 'modelos/' + nome, source: readFileSync(join(PASTA_MODELOS, nome)) })
    },
  }
}

export default defineConfig({
  plugins: [react(), modelosRosto()],
  base: './',
  build: { outDir: 'dist', emptyOutDir: true, sourcemap: false, chunkSizeWarningLimit: 1600 },
  server: {
    proxy: { '/api': { target: process.env.VITE_API ?? 'http://localhost:3000', changeOrigin: false } },
  },
})
