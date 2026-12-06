import { brackets, badge, buildBoard, drawArrow, place, sizePieces } from './chess.js'

/** Celular da abertura: repete 4 cenas (seta, perigo, lance brilhante, capivarada). */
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
  const setMsg = (text, ic, color) => {
    msg.classList.add('out')
    setTimeout(() => {
      msg.textContent = text
      msgIc.textContent = ic
      msgIc.style.background = color
      msg.classList.remove('out')
    }, 250)
  }
  const highlight = (names) =>
    board.querySelectorAll('.sq').forEach((s) => s.classList.toggle('hl', names.includes(s.dataset.sq)))

  const scenes = [
    () => {
      svg.innerHTML = ''; highlight([])
      drawArrow(svg, 'e1', 'g1', '#E6A028'); drawArrow(svg, 'd2', 'd3', '#3C82DC')
      drawArrow(svg, 'f3', 'g5', '#1EAA50', { primary: true })
      setEval(60); setMsg('Melhor lance: Cg5 · profundidade 19', '★', '#1EAA50')
    },
    () => {
      svg.innerHTML = ''; highlight([])
      brackets(svg, 'c4', '#FA412D').classList.add('on')
      drawArrow(svg, 'c4', 'b3', '#1EAA50', { primary: true })
      setEval(-30); setMsg('Atenção: bispo em c4 sob ataque', '!', '#FA412D')
    },
    () => {
      svg.innerHTML = ''; place(map.f3, 'g5'); highlight(['f3', 'g5'])
      setTimeout(() => badge(svg, 'g5', '#26C2A3', '!!'), 550)
      setEval(180); setMsg('Brilhante! Cg5!! era o melhor lance', '!!', '#26C2A3')
    },
    () => {
      svg.innerHTML = ''; place(map.f3, 'f3'); highlight(['c4', 'f7'])
      setTimeout(() => badge(svg, 'f7', '#FA412D', '??'), 100)
      setEval(-340); setMsg('Capivarada… o melhor era O-O', '??', '#FA412D')
    },
  ]

  let i = 0
  scenes[0]()
  let timer = null
  const start = () => { if (!timer) timer = setInterval(() => { i = (i + 1) % scenes.length; if (i === 0) place(map.f3, 'f3'); scenes[i]() }, 3600) }
  const stop = () => { clearInterval(timer); timer = null }
  start()
  // economiza bateria: pausa o ciclo quando a abertura sai da tela
  new IntersectionObserver(([e]) => (e.isIntersecting ? start() : stop()), { threshold: 0.1 }).observe(board)
  return stop
}
