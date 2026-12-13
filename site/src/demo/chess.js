// Pieces, board and marks mimicking the app's overlay (arrows, corners, badges).
const FEN = 'r1bqk2r/pppp1ppp/2n2n2/2b1p3/2B1P3/2N2N2/PPPP1PPP/R1BQK2R'
// Piece images keyed by file name: wK, bQ, ...
const SPRITES = Object.fromEntries(
  Object.entries(import.meta.glob('../pieces/*.svg', { eager: true, query: '?url', import: 'default' }))
    .map(([path, url]) => [path.match(/(\w+)\.svg$/)[1], url]),
)
const NS = 'http://www.w3.org/2000/svg'

// Board orientation of this page; false = White at the bottom.
let flipped = false
export const setFlipped = (v) => { flipped = v }

/** Display coordinates of a square: f = column from the left, r = row from the bottom. */
export const sq = (n) => {
  const f = n.charCodeAt(0) - 97, r = +n[1] - 1
  return flipped ? { f: 7 - f, r: 7 - r } : { f, r }
}
export const center = (n) => {
  const s = sq(n)
  return { x: s.f * 100 + 50, y: (7 - s.r) * 100 + 50 }
}
export const place = (piece, name) => {
  const s = sq(name)
  piece.style.left = s.f * 12.5 + '%'
  piece.style.top = (7 - s.r) * 12.5 + '%'
}

const el = (tag, attrs = {}, parent) => {
  const e = document.createElementNS(NS, tag)
  for (const k in attrs) e.setAttribute(k, attrs[k])
  if (parent) parent.appendChild(e)
  return e
}

/** Builds the 64 squares and the pieces of [fen] (the demo position by default). Returns {square: element}. */
export function buildBoard(boardEl, piecesEl, fen = FEN) {
  boardEl.innerHTML = ''
  for (let r = 0; r < 8; r++)
    for (let c = 0; c < 8; c++) {
      const d = document.createElement('div')
      d.className = 'sq' + ((r + c) % 2 ? ' d' : '')
      d.dataset.sq = flipped ? String.fromCharCode(104 - c) + (r + 1) : String.fromCharCode(97 + c) + (8 - r)
      boardEl.appendChild(d)
    }
  piecesEl.innerHTML = ''
  const map = {}
  fen.split(' ')[0].split('/').forEach((row, ri) => {
    let c = 0
    for (const ch of row) {
      if (/\d/.test(ch)) { c += +ch; continue }
      const p = document.createElement('span')
      const white = ch === ch.toUpperCase()
      p.className = 'pc ' + (white ? 'w' : 'b')
      const img = document.createElement('img')
      img.src = SPRITES[(white ? 'w' : 'b') + ch.toUpperCase()]
      img.alt = ''
      img.draggable = false
      p.appendChild(img)
      const name = String.fromCharCode(97 + c) + (8 - ri)
      place(p, name)
      map[name] = p
      piecesEl.appendChild(p)
      c++
    }
  })
  return map
}

/** Piece font size follows the board width. */
export function sizePieces(boardEl, piecesEl) {
  const fit = () => piecesEl.style.setProperty('--pfs', (boardEl.clientWidth / 8) * 0.82 + 'px')
  fit()
  new ResizeObserver(fit).observe(boardEl)
}

// Same arrow shape as the app: leaves the piece edge and stops before the target center.
function arrowGeom(from, to, primary, thick = 1) {
  const a = center(from), b = center(to)
  const len = Math.hypot(b.x - a.x, b.y - a.y)
  const ux = (b.x - a.x) / len, uy = (b.y - a.y) / len
  const S = 100
  const sx = a.x + ux * S * 0.3, sy = a.y + uy * S * 0.3
  const tx = b.x - ux * S * 0.3, ty = b.y - uy * S * 0.3
  const head = S * 0.22
  const bx = tx - ux * head, by = ty - uy * head
  const sw = S * (primary ? 0.11 : 0.08) * thick
  const hw = S * (primary ? 0.16 : 0.13) * thick
  const px = -uy, py = ux
  return { sx, sy, bx, by, sw, head: `${tx},${ty} ${bx + px * hw},${by + py * hw} ${bx - px * hw},${by - py * hw}` }
}

export function drawArrow(svg, from, to, color, { primary = false, style = 'solid', draw = true, id = '' } = {}) {
  const g = arrowGeom(from, to, primary, style === 'glow' ? 1.05 : 1)
  const grp = el('g', { class: 'arrow' + (primary ? ' best' : '') + (draw ? ' draw' : '') }, svg)
  let stroke = color
  if (style === 'comet') {
    const gid = 'cg' + id + Math.random().toString(36).slice(2, 7)
    const lg = el('linearGradient', { id: gid, gradientUnits: 'userSpaceOnUse', x1: g.sx, y1: g.sy, x2: g.bx, y2: g.by }, grp)
    el('stop', { offset: 0, 'stop-color': color, 'stop-opacity': 0 }, lg)
    el('stop', { offset: 1, 'stop-color': color, 'stop-opacity': 1 }, lg)
    stroke = `url(#${gid})`
  }
  if (style === 'glow') grp.setAttribute('style', `filter:drop-shadow(0 0 10px ${color}) drop-shadow(0 0 4px ${color})`)
  const shaft = el('line', {
    class: 'shaft', x1: g.sx, y1: g.sy, x2: g.bx, y2: g.by, stroke,
    'stroke-width': style === 'comet' ? g.sw * 1.25 : g.sw, pathLength: 1,
  }, grp)
  if (style === 'dashed') {
    shaft.setAttribute('stroke-dasharray', '.08 .05')
    grp.classList.remove('draw')
  }
  el('polygon', { class: 'head', points: g.head, fill: color }, grp)
  if (!grp.classList.contains('draw')) grp.querySelector('.head').style.opacity = 1
  return grp
}

/** Alert corners (hanging piece / free capture). */
export function brackets(svg, name, color) {
  const c = center(name), h = 46, L = 21, t = 7
  const grp = el('g', { class: 'brackets' }, svg)
  for (const [dx, dy] of [[-1, -1], [1, -1], [1, 1], [-1, 1]]) {
    const x = c.x + dx * h, y = c.y + dy * h
    el('path', {
      d: `M${x} ${y - dy * L} L${x} ${y} L${x - dx * L} ${y}`, fill: 'none', stroke: color,
      'stroke-width': t, 'stroke-linecap': 'round', 'stroke-linejoin': 'round',
    }, grp)
  }
  return grp
}

const starPath = (cx, cy, r) => {
  let d = ''
  for (let i = 0; i < 10; i++) {
    const a = -Math.PI / 2 + (i * Math.PI) / 5
    const rr = i % 2 ? r * 0.42 : r
    d += (i ? 'L' : 'M') + (cx + Math.cos(a) * rr).toFixed(1) + ' ' + (cy + Math.sin(a) * rr).toFixed(1)
  }
  return d + 'Z'
}

/** Move badge with sparkles. */
export function badge(svg, name, color, sym) {
  const c = center(name), bx = c.x + 36, by = c.y - 36
  const grp = el('g', {}, svg)
  const colors = ['#f8f9fa', '#e9ecef', '#ced4da', '#adb5bd', '#f8f9fa']
  for (let i = 0; i < 8; i++) {
    const ang = (i / 8) * Math.PI * 2, d = 70 + Math.random() * 25
    const s = el('path', { class: 'spark', d: starPath(bx, by, 9), fill: colors[i % 5] }, grp)
    s.style.setProperty('--dx', Math.cos(ang) * d + 'px')
    s.style.setProperty('--dy', Math.sin(ang) * d + 'px')
    s.style.animationDelay = 0.15 + i * 0.02 + 's'
  }
  const b = el('g', { class: 'badge' }, grp)
  el('circle', { cx: bx, cy: by, r: 27, fill: '#fff' }, b)
  el('circle', { cx: bx, cy: by, r: 24, fill: color }, b)
  const t = el('text', { x: bx, y: by + 9, 'text-anchor': 'middle', 'font-size': 26, 'font-weight': 900, fill: '#fff', 'font-family': 'system-ui,sans-serif' }, b)
  t.textContent = sym
  requestAnimationFrame(() => {
    b.classList.add('on')
    grp.querySelectorAll('.spark').forEach((s) => s.classList.add('on'))
  })
  return grp
}
