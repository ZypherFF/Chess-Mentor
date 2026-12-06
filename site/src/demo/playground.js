import { brackets, buildBoard, drawArrow, sizePieces } from './chess.js'

// Cores reais dos temas do app (core/style/Theme.kt).
const THEMES = [
  { id: 'classic', name: 'Clássico', emoji: '♟️', bg: '#262421', surface: '#454340', text: '#FFFFFF', muted: '#A09D98', accent: '#1EAA50', second: '#3C82DC', third: '#E6A028', danger: '#FA412D', opp: '#46C85A', el: '#F0F0F0', ed: '#282828', arrow: 'solid' },
  { id: 'midnight', name: 'Meia-noite', emoji: '🌌', bg: '#0F1224', surface: '#232846', text: '#E8EAFF', muted: '#8C92C4', accent: '#7C83FF', second: '#4FD1C5', third: '#B794F4', danger: '#FF5C7A', opp: '#4FD1C5', el: '#DDE1FF', ed: '#1B1F3B', arrow: 'comet' },
  { id: 'neon', name: 'Neon Cyber', emoji: '⚡', bg: '#07030F', surface: '#2A1245', text: '#F4E9FF', muted: '#A78BCB', accent: '#FF2BD6', second: '#00F0FF', third: '#FFE600', danger: '#FF3355', opp: '#39FF14', el: '#00F0FF', ed: '#2A0A3D', arrow: 'glow' },
  { id: 'forest', name: 'Floresta', emoji: '🌲', bg: '#1B2A1F', surface: '#344A38', text: '#EAF3E4', muted: '#9DB4A0', accent: '#8BC34A', second: '#BCA38F', third: '#FFB74D', danger: '#E57373', opp: '#AED581', el: '#EAF3E4', ed: '#1F3324', arrow: 'solid' },
  { id: 'sunset', name: 'Pôr do sol', emoji: '🌅', bg: '#2B1426', surface: '#4A2740', text: '#FFEDE3', muted: '#C79BA8', accent: '#FF7A59', second: '#FFB86B', third: '#FF4D8D', danger: '#FF3B5C', opp: '#FFD166', el: '#FFE0C2', ed: '#3A1530', arrow: 'comet' },
  { id: 'ice', name: 'Gelo', emoji: '🧊', bg: '#0F1C26', surface: '#1F3647', text: '#E6F7FF', muted: '#8FB3C7', accent: '#7FDBFF', second: '#B2EBF2', third: '#90CAF9', danger: '#FF8A80', opp: '#80FFEA', el: '#F2FBFF', ed: '#12303F', arrow: 'glow' },
  { id: 'contrast', name: 'Alto contraste', emoji: '🌗', bg: '#000000', surface: '#2B2B2B', text: '#FFFFFF', muted: '#CCCCCC', accent: '#FFD600', second: '#00E5FF', third: '#FF6D00', danger: '#FF1744', opp: '#00E676', el: '#FFFFFF', ed: '#000000', arrow: 'solid' },
  { id: 'paper', name: 'Papel', emoji: '📜', bg: '#F5F1E6', surface: '#E3DCC8', text: '#2B2B2B', muted: '#6B665A', accent: '#3E7C59', second: '#2F6690', third: '#C77D2E', danger: '#C0392B', opp: '#2E8B57', el: '#FFFDF5', ed: '#3A3A3A', arrow: 'dashed' },
  { id: 'sakura', name: 'Sakura', emoji: '🌸', bg: '#2A1A22', surface: '#48303B', text: '#FFEAF1', muted: '#CDA3B4', accent: '#FF9EB5', second: '#BDE0FE', third: '#CDB4DB', danger: '#FF5D8F', opp: '#A8E6CF', el: '#FFE5EC', ed: '#3A2430', arrow: 'comet' },
  { id: 'ink', name: 'Tinta', emoji: '🖋️', bg: '#111111', surface: '#2A2A2A', text: '#F2F2F2', muted: '#9A9A9A', accent: '#EEEEEE', second: '#9E9E9E', third: '#6E6E6E', danger: '#FF4D4D', opp: '#DDDDDD', el: '#F2F2F2', ed: '#1A1A1A', arrow: 'dashed' },
  { id: 'lava', name: 'Lava', emoji: '🌋', bg: '#1A0A0A', surface: '#3D1A14', text: '#FFEDE6', muted: '#C49A8E', accent: '#FF5722', second: '#FFC107', third: '#FF8A65', danger: '#FF1744', opp: '#FFEE58', el: '#FFE0B2', ed: '#2A0F0A', arrow: 'glow' },
]
const ASTYLES = [['auto', 'Seguir o tema'], ['solid', 'Sólida'], ['comet', 'Cometa'], ['glow', 'Brilho'], ['dashed', 'Tracejada']]

const lum = (h) => {
  const n = parseInt(h.slice(1), 16)
  const f = (c) => (c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4)
  return 0.2126 * f((n >> 16 & 255) / 255) + 0.7152 * f((n >> 8 & 255) / 255) + 0.0722 * f((n & 255) / 255)
}
const onColor = (h) => (lum(h) > 0.45 ? '#16142B' : '#FFFFFF')

/** Seletor de temas ao vivo: troca cores, estilo de seta e cantoneiras. */
export function initPlayground() {
  const root = document.getElementById('estilo')
  const board = document.getElementById('pgBoard')
  const pieces = document.getElementById('pgPieces')
  const svg = document.getElementById('pgSvg')
  const themesEl = document.getElementById('themes')
  const stylesEl = document.getElementById('astyles')
  const swatches = document.getElementById('swatches')
  if (!root || !board) return

  buildBoard(board, pieces)
  sizePieces(board, pieces)
  let cur = THEMES[1], aStyle = 'auto'

  function render(redraw = true) {
    const t = cur, P = root.style
    P.setProperty('--pg-bg', t.bg); P.setProperty('--pg-surface', t.surface); P.setProperty('--pg-text', t.text)
    P.setProperty('--pg-muted', t.muted); P.setProperty('--pg-accent', t.accent); P.setProperty('--pg-on-accent', onColor(t.accent))
    P.setProperty('--pg-evallight', t.el); P.setProperty('--pg-evaldark', t.ed)
    P.setProperty('--pg-msgbg', t.id === 'paper' ? 'rgba(245,241,230,.95)' : 'rgba(0,0,0,.55)')
    P.setProperty('--pg-msgtext', t.id === 'paper' ? '#2B2B2B' : t.text)
    root.querySelectorAll('[data-id]').forEach((b) => { const on = b.dataset.id === t.id; b.classList.toggle('on', on); b.setAttribute('aria-pressed', on) })
    root.querySelectorAll('[data-a]').forEach((b) => { const on = b.dataset.a === aStyle; b.classList.toggle('on', on); b.setAttribute('aria-pressed', on) })
    swatches.innerHTML = [t.accent, t.second, t.third, t.danger, t.opp].map((c) => `<i style="background:${c}"></i>`).join('')
    if (!redraw) return
    svg.innerHTML = ''
    const st = aStyle === 'auto' ? t.arrow : aStyle
    drawArrow(svg, 'e1', 'g1', t.third, { style: st, id: 'c' })
    drawArrow(svg, 'd2', 'd3', t.second, { style: st, id: 'b' })
    drawArrow(svg, 'f3', 'g5', t.accent, { primary: true, style: st, id: 'a' })
    brackets(svg, 'c4', t.danger).classList.add('on')
    brackets(svg, 'f7', t.opp).classList.add('on')
  }

  themesEl.innerHTML = THEMES.map((t) => `<button type="button" class="tchip" data-id="${t.id}"><span class="sw" style="background:${t.accent}"></span>${t.emoji} ${t.name}</button>`).join('')
  stylesEl.innerHTML = ASTYLES.map(([k, l]) => `<button type="button" class="tchip" data-a="${k}">${l}</button>`).join('')
  themesEl.addEventListener('click', (e) => { const b = e.target.closest('.tchip'); if (!b) return; touched = true; cur = THEMES.find((t) => t.id === b.dataset.id); render() })
  stylesEl.addEventListener('click', (e) => { const b = e.target.closest('.tchip'); if (!b) return; touched = true; aStyle = b.dataset.a; render() })

  let touched = false, inView = false
  render()
  new IntersectionObserver(([e]) => (inView = e.isIntersecting), { threshold: 0.4 }).observe(root)
  // passeia sozinho pelos temas até o visitante interagir
  if (!matchMedia('(prefers-reduced-motion: reduce)').matches)
    setInterval(() => { if (touched || !inView) return; cur = THEMES[(THEMES.indexOf(cur) + 1) % THEMES.length]; render() }, 4200)
}
