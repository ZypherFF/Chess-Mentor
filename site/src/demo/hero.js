import { brackets, badge, buildBoard, drawArrow, place, sizePieces } from './chess.js'
import { onLangChange, t } from '../i18n.js'

/** Hero phone: loops 4 scenes (arrow, danger, brilliant move, blunder). */
export function initHero() {
  const board = document.getElementById('heroBoard')
  const pieces = document.getElementById('heroPieces')
  const svg = document.getElementById('heroSvg')
  if (!board || !pieces || !svg) return () => {}

  const map = buildBoard(board, pieces)
  sizePieces(board, pieces)
  const evalW = document.getElementById('heroEvalW')
  const evalTag = document.getElementById('heroEvalTag')
  const msg = document.getElementById('heroMsg')
  const msgIc = document.getElementById('heroMsgIc')

  const setEval = (cp) => {
    const win = 50 + 50 * (2 / (1 + Math.exp(-0.00368 * cp)) - 1)
    evalW.style.height = win + '%'
    evalTag.style.bottom = win + '%'
    evalTag.textContent = (cp >= 0 ? '+' : '') + (cp / 100).toFixed(1)
  }
  let msgKey = 'scene.best'
  onLangChange(() => (msg.textContent = t(msgKey)))
  const setMsg = (key, ic, color, fg = '#fff') => {
    msgKey = key
    msg.classList.add('out')
    setTimeout(() => {
      msg.textContent = t(msgKey)
      msgIc.textContent = ic
      msgIc.style.background = color
      msgIc.style.color = fg
      msg.classList.remove('out')
    }, 250)
  }
  const highlight = (names) =>
    board.querySelectorAll('.sq').forEach((s) => s.classList.toggle('hl', names.includes(s.dataset.sq)))

  const scenes = [
    () => {
      svg.innerHTML = ''; highlight([])
      drawArrow(svg, 'e1', 'g1', '#495057'); drawArrow(svg, 'd2', 'd3', '#f8f9fa')
      drawArrow(svg, 'f3', 'g5', '#212529', { primary: true })
      setEval(60); setMsg('scene.best', '★', '#e9ecef', '#212529')
    },
    () => {
      svg.innerHTML = ''; highlight([])
      brackets(svg, 'c4', '#212529').classList.add('on')
      drawArrow(svg, 'c4', 'b3', '#f8f9fa', { primary: true })
      setEval(-30); setMsg('scene.danger', '!', '#495057')
    },
    () => {
      svg.innerHTML = ''; place(map.f3, 'g5'); highlight(['f3', 'g5'])
      setTimeout(() => badge(svg, 'g5', '#212529', '!!'), 550)
      setEval(180); setMsg('scene.brilliant', '!!', '#f8f9fa', '#212529')
    },
    () => {
      svg.innerHTML = ''; place(map.f3, 'f3'); highlight(['c4', 'f7'])
      setTimeout(() => badge(svg, 'f7', '#495057', '??'), 100)
      setEval(-340); setMsg('scene.blunder', '??', '#495057')
    },
  ]

  let i = 0
  scenes[0]()
  let timer = null
  const start = () => { if (!timer) timer = setInterval(() => { i = (i + 1) % scenes.length; if (i === 0) place(map.f3, 'f3'); scenes[i]() }, 3600) }
  const stop = () => { clearInterval(timer); timer = null }
  start()
  // Save battery: pause the loop when the hero is off screen.
  new IntersectionObserver(([e]) => (e.isIntersecting ? start() : stop()), { threshold: 0.1 }).observe(board)
  return stop
}
