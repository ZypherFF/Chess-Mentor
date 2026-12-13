// Analyzer page: lists the finished Chess.com games of a player and reviews one with Stockfish.
import '../style.css'
import '@fontsource-variable/inter'
import '@fontsource-variable/bricolage-grotesque'
import { Chess } from 'chess.js'
import { CLS_BY_KEY } from '../classes.js'
import { badge, buildBoard, drawArrow, setFlipped } from '../demo/chess.js'
import { currentLang, initI18n, onLangChange, t, tf } from '../i18n.js'
import { archives, games, outcome, PlayerNotFound } from './chesscom.js'
import { Engine } from './engine.js'
import { classify, displayScore, OpeningBook, summarize, WinChance } from './review.js'

const $ = (id) => document.getElementById(id)
const esc = (s) => String(s).replace(/[&<>"']/g, (c) => `&#${c.charCodeAt(0)};`)

/* ---------- game list ---------- */

const list = { user: '', archives: [], next: 0, games: [] }
let statusKey = null, statusVars = {}

function setStatus(key, vars = {}) {
  statusKey = key
  statusVars = vars
  $('status').textContent = key ? tf(key, vars) : ''
}

async function search(e) {
  e.preventDefault()
  const user = $('user').value.trim()
  if (!/^[A-Za-z0-9_-]{2,40}$/.test(user)) return setStatus('an.badName')
  Object.assign(list, { user, archives: [], next: 0, games: [] })
  $('list').innerHTML = ''
  $('listSection').hidden = true
  setStatus('an.loading')
  try {
    list.archives = await archives(user)
    if (!list.archives.length) return setStatus('an.noGames')
    await loadMore()
  } catch (err) {
    setStatus(err instanceof PlayerNotFound ? 'an.notFound' : 'an.error')
  }
}

// Loads months until at least a few games appear (or the archives end).
async function loadMore() {
  const before = list.games.length
  $('older').disabled = true
  setStatus('an.loading')
  try {
    while (list.next < list.archives.length && list.games.length - before < 10) {
      list.games.push(...(await games(list.archives[list.next++])))
    }
  } catch {
    $('older').disabled = false
    return setStatus('an.error')
  }
  $('older').disabled = false
  $('older').hidden = list.next >= list.archives.length
  setStatus(list.games.length ? 'an.pick' : 'an.noGames', { user: list.user })
  renderList()
}

function renderList() {
  $('listSection').hidden = !list.games.length
  const fmt = new Intl.DateTimeFormat(currentLang() === 'pt' ? 'pt-BR' : 'en', { dateStyle: 'medium' })
  $('list').innerHTML = list.games.map((g, i) => {
    const white = g.white.username.toLowerCase() === list.user.toLowerCase()
    const opp = white ? g.black : g.white
    const res = outcome(g, list.user)
    return `<button type="button" class="an-game" data-i="${i}">
      <span class="an-side ${white ? 'w' : 'b'}" title="${t(white ? 'an.white' : 'an.black')}"></span>
      <span class="min-w-0 flex-1 truncate"><b>${esc(opp.username)}</b> <span class="text-ink-3">(${esc(opp.rating)})</span></span>
      <span class="hidden text-ink-3 sm:inline">${t('an.tc.' + g.time_class) ?? esc(g.time_class)}</span>
      <span class="text-ink-3">${fmt.format(new Date(g.end_time * 1000))}</span>
      <span class="an-res ${res}">${t('an.' + res)}</span>
    </button>`
  }).join('')
}

/* ---------- review ---------- */

let engine = null
let gen = 0
const game = { headers: {}, moves: [], fens: [], analyses: [], reviews: [], ply: 0, flipped: false }

function openGame(g) {
  const chess = new Chess()
  try { chess.loadPgn(g.pgn) } catch { return setStatus('an.error') }
  const moves = chess.history({ verbose: true })
  Object.assign(game, {
    headers: chess.getHeaders(),
    moves,
    fens: [moves[0]?.before ?? chess.fen(), ...moves.map((m) => m.after)],
    analyses: [], reviews: [], ply: 0,
    flipped: g.black.username.toLowerCase() === list.user.toLowerCase(),
  })
  $('review').hidden = false
  $('review').scrollIntoView({ behavior: 'smooth', block: 'start' })
  renderMoves()
  show(0)
  analyzeGame()
}

async function analyzeGame() {
  const my = ++gen
  engine?.stop()
  engine ??= new Engine()
  const movetime = +$('depth').value
  const total = game.fens.length
  progress(0, total)
  for (let i = 0; i < total; i++) {
    let a
    try { a = await engine.analyze(game.fens[i], movetime, 2) } catch { if (my === gen) $('progressText').textContent = t('an.engineError'); return }
    if (my !== gen) return
    game.analyses[i] = a
    if (i > 0) {
      const m = game.moves[i - 1]
      const history = game.moves.slice(0, i - 1).map(uci)
      game.reviews[i - 1] = classify(game.fens[i - 1], uci(m), game.analyses[i - 1], a, history)
      renderMoveBadge(i - 1)
    }
    progress(i + 1, total)
    if (i === game.ply || i === game.ply + 1) show(game.ply)
  }
  renderSummary()
}

const uci = (m) => m.from + m.to + (m.promotion ?? '')

function progress(done, total) {
  $('progressBar').style.width = (100 * done) / total + '%'
  $('progressWrap').dataset.done = done
  $('progressWrap').dataset.total = total
  $('progressText').textContent = done < total ? tf('an.analyzing', { n: done, total }) : t('an.done')
  $('progressWrap').classList.toggle('finished', done >= total)
}

function renderMoves() {
  const html = []
  for (let i = 0; i < game.moves.length; i += 2) {
    const cell = (j) => game.moves[j]
      ? `<button type="button" class="an-mv" data-ply="${j + 1}"><span>${esc(game.moves[j].san)}</span><i></i></button>`
      : '<span></span>'
    html.push(`<li><span class="n">${i / 2 + 1}.</span>${cell(i)}${cell(i + 1)}</li>`)
  }
  $('moves').innerHTML = html.join('')
  game.reviews.forEach((_, j) => renderMoveBadge(j))
  $('accW').textContent = $('accB').textContent = '–'
  $('counts').innerHTML = ''
  $('opening').textContent = ''
}

function renderMoveBadge(j) {
  const r = game.reviews[j]
  const i = document.querySelector(`.an-mv[data-ply="${j + 1}"] i`)
  if (!r || !i) return
  const c = CLS_BY_KEY[r.cls]
  i.textContent = c.sym
  i.style.background = c.bg
  i.style.color = c.fg
  i.title = t('cls.' + r.cls)
}

function renderSummary() {
  const s = summarize(game.reviews.filter(Boolean))
  $('accW').textContent = s.accuracy.w.toFixed(1)
  $('accB').textContent = s.accuracy.b.toFixed(1)
  const op = OpeningBook.name(game.moves.map(uci))
  const name = op ? op[currentLang()] ?? op.en : game.headers.ECOUrl?.split('/').pop()?.replace(/-/g, ' ')
  $('opening').textContent = name ? t('an.opening') + ' ' + name : ''
  const keys = ['brilliant', 'great', 'best', 'excellent', 'good', 'book', 'inaccuracy', 'mistake', 'miss', 'blunder']
  $('counts').innerHTML = `<div class="h"><span></span><span>${t('an.whiteShort')}</span><span>${t('an.blackShort')}</span></div>` +
    keys.map((k) => {
      const c = CLS_BY_KEY[k]
      return `<div><span><i style="background:${c.bg};color:${c.fg}">${c.sym}</i>${t('cls.' + k)}</span><b>${s.counts.w[k]}</b><b>${s.counts.b[k]}</b></div>`
    }).join('')
}

function players() {
  const h = game.headers
  const row = (side) => `<span class="an-side ${side}"></span><b>${esc(side === 'w' ? h.White : h.Black)}</b>
    <span class="text-ink-3">(${esc(side === 'w' ? h.WhiteElo : h.BlackElo)})</span>`
  $('pTop').innerHTML = row(game.flipped ? 'w' : 'b')
  $('pBottom').innerHTML = row(game.flipped ? 'b' : 'w')
}

/** Shows the position after [ply] moves, with the rating of that move and the best alternative. */
function show(ply) {
  game.ply = Math.max(0, Math.min(game.moves.length, ply))
  setFlipped(game.flipped)
  players()
  buildBoard($('board'), $('pieces'), game.fens[game.ply])
  const ov = $('ov')
  ov.innerHTML = ''
  const move = game.moves[game.ply - 1]
  const r = game.reviews[game.ply - 1]
  if (move) for (const s of [move.from, move.to]) document.querySelector(`#board [data-sq="${s}"]`)?.classList.add('hl')

  // Evaluation of the shown position.
  const a = game.analyses[game.ply]
  const score = a?.lines[0]?.score ?? (r ? r.evalAfter : null)
  const win = score ? WinChance.of(score, 'w') : 50
  $('evalW').style.height = win + '%'
  $('evalTag').textContent = score ? displayScore(score) : '…'
  $('evalTag').style.bottom = Math.min(94, Math.max(6, win)) + '%'

  let icon = '♞', text
  if (!move) text = t('an.start')
  else if (!r) text = tf('an.waiting', { san: move.san })
  else {
    const c = CLS_BY_KEY[r.cls]
    icon = c.sym
    $('msgIc').style.background = c.bg
    $('msgIc').style.color = c.fg
    const b = badge(ov, move.to, c.bg, c.sym).querySelector('.badge')
    b?.querySelector('text')?.setAttribute('fill', c.fg)
    b?.classList.add('on')
    if (r.cls === 'book') text = tf('an.isBook', { san: move.san })
    else if (['brilliant', 'great', 'best'].includes(r.cls)) text = tf('an.isGood', { san: move.san, cls: t('cls.' + r.cls) })
    else {
      text = tf('an.bestWas', { san: move.san, cls: t('cls.' + r.cls), best: r.bestSan ?? '?' })
      if (r.bestMove) drawArrow(ov, r.bestMove.slice(0, 2), r.bestMove.slice(2, 4), '#e9ecef', { primary: true, draw: false })
    }
  }
  if (!r) { $('msgIc').style.background = ''; $('msgIc').style.color = '' }
  $('msgIc').textContent = icon
  $('msg').textContent = text
  document.querySelectorAll('.an-mv').forEach((b) => b.setAttribute('aria-current', +b.dataset.ply === game.ply))
  document.querySelector('.an-mv[aria-current="true"]')?.scrollIntoView({ block: 'nearest' })
}

/* ---------- wiring ---------- */

initI18n()
onLangChange(() => {
  if (statusKey) setStatus(statusKey, statusVars)
  renderList()
  if (!$('review').hidden) {
    game.reviews.forEach((_, j) => renderMoveBadge(j))
    if (game.analyses.length === game.fens.length) renderSummary()
    const w = $('progressWrap').dataset
    if (w.total) progress(+w.done, +w.total)
    show(game.ply)
  }
})

$('search').addEventListener('submit', search)
$('older').addEventListener('click', loadMore)
$('list').addEventListener('click', (e) => {
  const b = e.target.closest('.an-game')
  if (b) openGame(list.games[+b.dataset.i])
})
$('moves').addEventListener('click', (e) => {
  const b = e.target.closest('.an-mv')
  if (b) show(+b.dataset.ply)
})
document.querySelectorAll('[data-go]').forEach((b) => b.addEventListener('click', () => {
  const to = { first: 0, prev: game.ply - 1, next: game.ply + 1, last: game.moves.length }[b.dataset.go]
  show(to)
}))
$('flip').addEventListener('click', () => { game.flipped = !game.flipped; show(game.ply) })
$('depth').addEventListener('change', () => { if (!$('review').hidden) analyzeGame() })
document.addEventListener('keydown', (e) => {
  if ($('review').hidden || e.target.matches('input, select, textarea')) return
  if (e.key === 'ArrowLeft') show(game.ply - 1)
  else if (e.key === 'ArrowRight') show(game.ply + 1)
  else return
  e.preventDefault()
})
