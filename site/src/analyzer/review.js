// Move classification, accuracy and opening book: same formulas and thresholds as the app
// (core/review) and Chess Mentor PC (src/core). Scores are always from White's point of view.
import { Chess } from 'chess.js'

/* ---------- scores ---------- */

const forSide = (s, side) => (side === 'w' ? s : s.mate !== undefined ? { mate: -s.mate } : { cp: -(s.cp ?? 0) })

export const WinChance = {
  /** Lichess formula, 0–100. */
  fromCp(cp) {
    const c = Math.max(-1000, Math.min(1000, cp))
    return 50 + 50 * (2 / (1 + Math.exp(-0.00368208 * c)) - 1)
  },
  of(score, pov) {
    const s = forSide(score, pov)
    if (s.mate !== undefined) return s.mate > 0 ? 100 : 0
    return WinChance.fromCp(s.cp ?? 0)
  },
  /** Accuracy of one move (0–100) from the lost winning chance. */
  moveAccuracy(winLoss) {
    return Math.max(0, Math.min(100, 103.1668 * Math.exp(-0.04354 * Math.max(0, winLoss)) - 3.1669))
  },
}

export function displayScore(s) {
  if (s.mate !== undefined) return (s.mate > 0 ? '+M' : '-M') + Math.abs(s.mate)
  const v = (s.cp ?? 0) / 100
  return (v >= 0 ? '+' : '') + v.toFixed(1)
}

/* ---------- board helpers ---------- */

const VALUE = { p: 100, n: 300, b: 320, r: 500, q: 900, k: 20000 }
const atLeastMinor = (t) => !!t && t !== 'p' && t !== 'k'
const SQUARES = []
for (let r = 1; r <= 8; r++) for (const f of 'abcdefgh') SQUARES.push(f + r)

const position = (fen) => new Chess(fen, { skipValidation: true })
const sideToMove = (fen) => (fen.split(' ')[1] === 'b' ? 'b' : 'w')

function playUci(fen, uci) {
  const c = position(fen)
  try {
    c.move({ from: uci.slice(0, 2), to: uci.slice(2, 4), promotion: uci[4] ?? 'q' })
    return c
  } catch { return null }
}

export function sanOf(fen, uci) {
  return playUci(fen, uci)?.history().at(-1) ?? null
}

// Simple hanging-piece test (no full SEE), as in the app (review/Hanging).
const Hanging = {
  isEnPrise(pos, sq, owner) {
    const piece = pos.get(sq)
    if (!piece) return false
    const attackers = pos.attackers(sq, owner === 'w' ? 'b' : 'w')
    if (!attackers.length) return false
    const defenders = pos.attackers(sq, owner)
    const cheapest = Math.min(...attackers.map((a) => VALUE[pos.get(a).type]))
    return !defenders.length || cheapest < VALUE[piece.type]
  },
  pieces(pos, owner) {
    return SQUARES.filter((sq) => {
      const p = pos.get(sq)
      return !!p && p.color === owner && p.type !== 'k' && Hanging.isEnPrise(pos, sq, owner)
    })
  },
}

/** Pieces of the side to move in [fen] that are en prise (the app's hanging-piece alert). */
export const threatened = (fen) => Hanging.pieces(position(fen), sideToMove(fen))

/* ---------- opening book (same lines as the app) ---------- */

const LINES = [
  ['e2e4 e7e5 g1f3 b8c6 f1b5 a7a6 b5a4 g8f6 e1g1', 'Ruy Lopez', 'Ruy Lopez'],
  ['e2e4 e7e5 g1f3 b8c6 f1c4 f8c5 c2c3 g8f6', 'Italian Game (Giuoco Piano)', 'Italiana (Giuoco Piano)'],
  ['e2e4 e7e5 g1f3 b8c6 f1c4 g8f6 d2d3', 'Italian: Two Knights', 'Italiana: Dois Cavalos'],
  ['e2e4 e7e5 g1f3 b8c6 d2d4 e5d4 f3d4', 'Scotch Game', 'Escocesa'],
  ['e2e4 e7e5 g1f3 g8f6 f3e5 d7d6 e5f3 f6e4', 'Petrov', 'Petrov'],
  ['e2e4 e7e5 f2f4 e5f4', "King's Gambit", 'Gambito do Rei'],
  ['e2e4 e7e5 b1c3 g8f6', 'Vienna Game', 'Vienense'],
  ['e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 a7a6', 'Sicilian Najdorf', 'Siciliana Najdorf'],
  ['e2e4 c7c5 g1f3 b8c6 d2d4 c5d4 f3d4 g8f6 b1c3', 'Sicilian Classical', 'Siciliana Clássica'],
  ['e2e4 c7c5 g1f3 e7e6 d2d4 c5d4 f3d4', 'Sicilian Paulsen', 'Siciliana Paulsen'],
  ['e2e4 c7c5 b1c3 b8c6 g2g3', 'Closed Sicilian', 'Siciliana Fechada'],
  ['e2e4 c7c5 c2c3 g8f6 e4e5 f6d5', 'Sicilian Alapin', 'Siciliana Alapin'],
  ['e2e4 e7e6 d2d4 d7d5 b1c3 g8f6', 'French Defense', 'Francesa'],
  ['e2e4 e7e6 d2d4 d7d5 e4e5 c7c5 c2c3', 'French: Advance', 'Francesa: Avanço'],
  ['e2e4 c7c6 d2d4 d7d5 b1c3 d5e4 c3e4', 'Caro-Kann', 'Caro-Kann'],
  ['e2e4 c7c6 d2d4 d7d5 e4e5 c8f5', 'Caro-Kann: Advance', 'Caro-Kann: Avanço'],
  ['e2e4 d7d5 e4d5 d8d5 b1c3 d5a5', 'Scandinavian', 'Escandinava'],
  ['e2e4 g8f6 e4e5 f6d5 d2d4 d7d6', 'Alekhine', 'Alekhine'],
  ['e2e4 d7d6 d2d4 g8f6 b1c3 g7g6', 'Pirc', 'Pirc'],
  ['d2d4 d7d5 c2c4 e7e6 b1c3 g8f6', "Queen's Gambit Declined", 'Gambito da Dama Recusado'],
  ['d2d4 d7d5 c2c4 d5c4 g1f3 g8f6', "Queen's Gambit Accepted", 'Gambito da Dama Aceito'],
  ['d2d4 d7d5 c2c4 c7c6 g1f3 g8f6', 'Slav', 'Eslava'],
  ['d2d4 d7d5 c1f4 g8f6 e2e3', 'London System', 'Londres'],
  ['d2d4 g8f6 c1f4 d7d5 e2e3', 'London System', 'Londres'],
  ['d2d4 g8f6 c2c4 g7g6 b1c3 f8g7 e2e4 d7d6', "King's Indian", 'Índia do Rei'],
  ['d2d4 g8f6 c2c4 e7e6 b1c3 f8b4', 'Nimzo-Indian', 'Nimzo-Índia'],
  ['d2d4 g8f6 c2c4 e7e6 g1f3 b7b6', "Queen's Indian", 'Índia da Dama'],
  ['d2d4 g8f6 c2c4 g7g6 b1c3 d7d5', 'Grünfeld', 'Grünfeld'],
  ['d2d4 f7f5 g2g3 g8f6 f1g2', 'Dutch', 'Holandesa'],
  ['c2c4 e7e5 b1c3 g8f6 g1f3', 'English', 'Inglesa'],
  ['c2c4 g8f6 b1c3 e7e6', 'English', 'Inglesa'],
  ['g1f3 d7d5 g2g3 g8f6 f1g2', 'Réti', 'Réti'],
]

const prefixes = new Map()
for (const [seq, en, pt] of LINES) {
  const moves = seq.split(' ')
  for (let i = 1; i <= moves.length; i++) {
    const k = moves.slice(0, i).join(' ')
    if (!prefixes.has(k)) prefixes.set(k, new Map())
    prefixes.get(k).set(en, { en, pt })
  }
}

export const OpeningBook = {
  contains: (moves) => moves.length > 0 && prefixes.has(moves.join(' ')),
  /** Longest prefix of the game that leads to a single opening: { en, pt } or null. */
  name(moves) {
    for (let n = moves.length; n >= 1; n--) {
      const names = prefixes.get(moves.slice(0, n).join(' '))
      if (names?.size === 1) return [...names.values()][0]
    }
    return null
  },
}

/* ---------- classification ---------- */

/** Best to worst, as in the app. Keys match the site's "cls.*" texts. */
export const CLASSES = ['brilliant', 'great', 'best', 'excellent', 'good', 'book', 'inaccuracy', 'mistake', 'miss', 'blunder']
export const SYMBOL = { brilliant: '!!', great: '!', best: '★', excellent: '👍', good: '✓', book: '📖', inaccuracy: '?!', mistake: '?', miss: '✗', blunder: '??' }
const T = { excellent: 2, good: 5, inaccuracy: 10, mistake: 20, onlyMoveGap: 15 }

const sameMove = (a, b) => !!b && a.slice(0, 4) === b.slice(0, 4) && (a[4] ?? '') === (b[4] ?? '')

/**
 * [before]: analysis of the position before the move (MultiPV >= 2 for "great");
 * [after]: analysis of the position after it. [history]: UCI moves played before this one.
 */
export function classify(fenBefore, move, before, after, history) {
  const side = sideToMove(fenBefore)
  const afterPos = playUci(fenBefore, move)
  if (!afterPos) return null
  const bestLine = before.lines[0]
  const bestMove = before.bestmove ?? bestLine?.pv[0] ?? null
  const evalBefore = bestLine?.score ?? { cp: 0 }
  const evalAfter = afterPos.isCheckmate() ? { mate: side === 'w' ? 1 : -1 }
    : afterPos.isDraw() ? { cp: 0 }
      : after.lines[0]?.score ?? evalBefore
  const winBefore = WinChance.of(evalBefore, side)
  const winAfter = WinChance.of(evalAfter, side)
  const loss = Math.max(0, winBefore - winAfter)
  const isBest = sameMove(move, bestMove)

  let cls
  if (OpeningBook.contains([...history, move])) cls = 'book'
  else if ((isBest || loss < 0.5) && isBrilliant(fenBefore, move, winBefore, winAfter)) cls = 'brilliant'
  else if (isBest && isOnlyMove(before, side, winBefore)) cls = 'great'
  else if (isBest || loss < 0.5) cls = 'best'
  else if (loss < T.excellent) cls = 'excellent'
  else if (loss < T.good) cls = 'good'
  // Was clearly winning and let it slip, without losing.
  else if (winBefore >= 80 && winAfter >= 35 && winAfter <= 65 && loss >= T.mistake) cls = 'miss'
  else if (loss < T.inaccuracy) cls = 'inaccuracy'
  else if (loss < T.mistake) cls = 'mistake'
  else cls = 'blunder'

  return {
    side, move, cls, winBefore, winAfter, evalAfter,
    accuracy: WinChance.moveAccuracy(loss),
    bestMove, bestSan: bestMove ? sanOf(fenBefore, bestMove) : null,
  }
}

function isOnlyMove(a, side, winBest) {
  const second = a.lines[1]
  if (!second) return false
  return winBest >= 40 && winBest - WinChance.of(second.score, side) >= T.onlyMoveGap
}

// A (near) perfect move that gives up material and still leaves a good position.
function isBrilliant(fenBefore, move, winBefore, winAfter) {
  if (winAfter < 50 || winBefore > 97) return false
  const side = sideToMove(fenBefore)
  const before = position(fenBefore)
  const after = playUci(fenBefore, move)
  const to = move.slice(2, 4)
  const captured = before.get(to)?.type
  const moved = after.get(to)?.type
  if (!moved || moved === 'k') return false
  const movedSacrificed = atLeastMinor(moved) && Hanging.isEnPrise(after, to, side) &&
    VALUE[moved] > (captured ? VALUE[captured] : 0) + 50
  const hangingBefore = new Set(Hanging.pieces(before, side))
  const otherSacrificed = Hanging.pieces(after, side)
    .some((sq) => sq !== to && atLeastMinor(after.get(sq)?.type) && !hangingBefore.has(sq))
  return movedSacrificed || otherSacrificed
}

/** Accuracy per side (mean of arithmetic and harmonic averages) and counts per class. */
export function summarize(reviews) {
  const acc = (side) => {
    const xs = reviews.filter((r) => r.side === side).map((r) => r.accuracy)
    if (!xs.length) return 0
    const arithmetic = xs.reduce((a, b) => a + b, 0) / xs.length
    const harmonic = xs.length / xs.reduce((a, b) => a + 1 / Math.max(1, b), 0)
    return (arithmetic + harmonic) / 2
  }
  const counts = (side) => {
    const m = Object.fromEntries(CLASSES.map((c) => [c, 0]))
    for (const r of reviews) if (r.side === side) m[r.cls]++
    return m
  }
  return { accuracy: { w: acc('w'), b: acc('b') }, counts: { w: counts('w'), b: counts('b') } }
}
