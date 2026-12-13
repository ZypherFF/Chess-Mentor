// Stockfish 19 lite (WASM, single thread) in a Web Worker, speaking UCI.
// Scores come out from White's point of view, as in the app.
import engineUrl from 'stockfish/bin/stockfish-19-lite-single.js?url'
import wasmUrl from 'stockfish/bin/stockfish-19-lite-single.wasm?url'

export class Engine {
  constructor() {
    // The engine script reads the location of its .wasm from the URL hash.
    const wasm = new URL(wasmUrl, location.href).href
    this.worker = new Worker(new URL(engineUrl, location.href).href + '#' + encodeURIComponent(wasm))
    this.listeners = []
    this.worker.onmessage = (e) => {
      const line = String(e.data)
      this.listeners = this.listeners.filter((l) => !l(line))
    }
    this.multiPv = 1
    this.ready = (async () => {
      this.send('uci')
      await this.waitFor((l) => l === 'uciok', null, 60000)
      this.send('isready')
      await this.waitFor((l) => l === 'readyok')
    })()
  }

  send(cmd) { this.worker.postMessage(cmd) }

  waitFor(pred, onLine, timeoutMs = 20000) {
    return new Promise((resolve, reject) => {
      const timer = setTimeout(() => reject(new Error('engine timeout')), timeoutMs)
      this.listeners.push((l) => {
        onLine?.(l)
        if (!pred(l)) return false
        clearTimeout(timer)
        resolve(l)
        return true
      })
    })
  }

  /**
   * Analyzes one position; resolves with { lines: [{ multipv, score, pv }], bestmove }.
   * Searches run one at a time, so a stopped search never answers for the next one.
   */
  analyze(fen, movetimeMs, multiPv = 2) {
    const run = (this.chain ?? Promise.resolve()).then(() => this.search(fen, movetimeMs, multiPv))
    this.chain = run.catch(() => undefined)
    return run
  }

  async search(fen, movetimeMs, multiPv) {
    await this.ready
    if (multiPv !== this.multiPv) {
      this.send(`setoption name MultiPV value ${multiPv}`)
      this.multiPv = multiPv
    }
    const black = fen.split(' ')[1] === 'b'
    const lines = new Map()
    this.send(`position fen ${fen}`)
    this.send(`go movetime ${movetimeMs}`)
    const best = await this.waitFor(
      (l) => l.startsWith('bestmove'),
      (l) => {
        if (!l.startsWith('info') || !l.includes(' pv ')) return
        const k = Number(/\bmultipv (\d+)/.exec(l)?.[1] ?? 1)
        const cp = /\bscore cp (-?\d+)/.exec(l)
        const mate = /\bscore mate (-?\d+)/.exec(l)
        let score = cp ? { cp: Number(cp[1]) } : mate ? { mate: Number(mate[1]) } : null
        if (!score) return
        // UCI reports the score of the side to move; keep White's.
        if (black) score = score.mate !== undefined ? { mate: -score.mate } : { cp: -score.cp }
        lines.set(k, { multipv: k, score, pv: l.split(' pv ')[1].trim().split(/\s+/) })
      },
      movetimeMs + 15000,
    )
    const mv = best.split(/\s+/)[1]
    return { lines: [...lines.values()].sort((a, b) => a.multipv - b.multipv), bestmove: mv && mv !== '(none)' ? mv : null }
  }

  /** Stops the current search; the pending analyze() resolves early. */
  stop() { this.send('stop') }

  terminate() { this.worker.terminate() }
}
