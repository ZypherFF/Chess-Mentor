// Board sounds of the analyzer, played from the files in ./sounds.
const KEY = 'cm-sound'
const URLS = Object.fromEntries(
  Object.entries(import.meta.glob('./sounds/*.mp3', { eager: true, query: '?url', import: 'default' }))
    .map(([path, url]) => [path.match(/([\w-]+)\.mp3$/)[1], url]),
)

let enabled = true
try { enabled = localStorage.getItem(KEY) !== 'off' } catch { /* storage blocked: sound stays on */ }

export const soundOn = () => enabled
export function setSound(v) {
  enabled = v
  try { localStorage.setItem(KEY, v ? 'on' : 'off') } catch { /* the choice lasts for this visit */ }
}

const cache = {}
/** Plays one of: move-self, move-opponent, capture, castle, move-check, promote, game-start, game-end, notify. */
export function play(name, delayMs = 0, rate = 1) {
  if (!enabled || !URLS[name]) return
  const start = () => {
    // A fresh element per play lets quick moves overlap instead of cutting each other.
    const a = (cache[name] ??= new Audio(URLS[name])).cloneNode()
    a.playbackRate = rate
    a.play().catch(() => { /* autoplay blocked or audio unavailable */ })
  }
  delayMs ? setTimeout(start, delayMs) : start()
}

/** Sound of a move: check > promotion > capture > castling > plain move ([own] = the searched player's move). */
export function playMove(move, own, rate = 1) {
  if (!move) return
  const f = move.flags
  play(move.san.includes('+') || move.san.includes('#') ? 'move-check'
    : f.includes('p') ? 'promote'
      : move.captured ? 'capture'
        : f.includes('k') || f.includes('q') ? 'castle'
          : own ? 'move-self' : 'move-opponent', 0, rate)
}
