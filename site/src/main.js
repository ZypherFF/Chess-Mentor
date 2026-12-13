import './style.css'
import '@fontsource-variable/inter'
import '@fontsource-variable/bricolage-grotesque'
import gsap from 'gsap'
import { ScrollTrigger } from 'gsap/ScrollTrigger'
import Lenis from 'lenis'
import { initHero } from './demo/hero.js'
import { initPlayground } from './demo/playground.js'
import { initI18n, onLangChange, t } from './i18n.js'

const reduced = matchMedia('(prefers-reduced-motion: reduce)').matches
const finePointer = matchMedia('(hover: hover) and (pointer: fine)').matches
const $$ = (s, r = document) => [...r.querySelectorAll(s)]

/* ---- feature ticker ---- */
// Grey ramp: the brighter the badge, the better the move.
const CLS = [['!!', 'brilliant', '#f8f9fa', '#212529'], ['!', 'great', '#e9ecef', '#212529'], ['★', 'best', '#dee2e6', '#212529'], ['👍', 'excellent', '#ced4da', '#212529'], ['✓', 'good', '#adb5bd', '#212529'], ['📖', 'book', '#6c757d', '#fff'], ['?!', 'inaccuracy', '#6c757d', '#fff'], ['?', 'mistake', '#495057', '#fff'], ['✗', 'miss', '#495057', '#fff'], ['??', 'blunder', '#212529', '#fff']]
function renderTicker() {
  document.getElementById('track').innerHTML = [...CLS, ...CLS].map(([s, key, bg, fg]) => `<span class="chip"><span class="s" style="background:${bg};color:${fg}">${s}</span>${t('cls.' + key)}</span>`).join('')
}

/* ---- title: each word becomes an animatable element ---- */
function splitWords(root) {
  const walk = (node, grad) => {
    for (const child of [...node.childNodes]) {
      if (child.nodeType === 3) {
        const frag = document.createDocumentFragment()
        child.textContent.split(/(\s+)/).forEach((part) => {
          if (!part) return
          if (/^\s+$/.test(part)) { frag.appendChild(document.createTextNode(' ')); return }
          const w = document.createElement('span')
          w.className = 'hero-word inline-block' + (grad ? ' grad-text' : '')
          w.textContent = part
          frag.appendChild(w)
        })
        node.replaceChild(frag, child)
      } else if (child.nodeType === 1) {
        walk(child, grad || child.hasAttribute('data-grad'))
      }
    }
  }
  walk(root, false)
  root.querySelectorAll('[data-grad]').forEach((n) => n.removeAttribute('data-grad'))
}

/* ---- latest release version (cached, with silent fallback) ---- */
async function loadRelease() {
  try {
    const key = 'cm-release'
    let data = null
    const cached = sessionStorage.getItem(key)
    if (cached) data = JSON.parse(cached)
    else {
      const r = await fetch('https://api.github.com/repos/ZypherFF/Chess-Mentor/releases/latest', { headers: { Accept: 'application/vnd.github+json' } })
      if (!r.ok) return
      const j = await r.json()
      const apk = (j.assets || []).find((a) => a.name.endsWith('.apk'))
      data = { tag: j.tag_name, size: apk ? apk.size : 0 }
      sessionStorage.setItem(key, JSON.stringify(data))
    }
    if (data.tag) $$('[data-release-tag]').forEach((e) => (e.textContent = data.tag))
    if (data.size) $$('[data-release-size]').forEach((e) => (e.textContent = '~' + Math.round(data.size / 1048576) + ' MB'))
  } catch { /* keep the HTML default values */ }
}

/* ---- demos (do not depend on GSAP) ---- */
// Language first: the title is split into words after it has its final text.
onLangChange(renderTicker)
initI18n()
initHero()
initPlayground()
loadRelease()

/* ---- animations and smooth scrolling ---- */
function initMotion() {
  gsap.registerPlugin(ScrollTrigger)

  const lenis = new Lenis({ lerp: 0.1, wheelMultiplier: 1 })
  lenis.on('scroll', ScrollTrigger.update)
  gsap.ticker.add((t) => lenis.raf(t * 1000))
  gsap.ticker.lagSmoothing(0)
  $$('a[href^="#"]').forEach((a) => a.addEventListener('click', (e) => {
    const target = document.querySelector(a.getAttribute('href'))
    if (!target) return
    e.preventDefault()
    lenis.scrollTo(a.getAttribute('href') === '#top' ? 0 : target, { offset: -70, duration: 1.4 })
  }))

  // hero entrance
  const h1 = document.getElementById('heroTitle')
  splitWords(h1)
  const tl = gsap.timeline({ defaults: { ease: 'power3.out' } })
  tl.fromTo('[data-hero="eyebrow"]', { y: 18, opacity: 0 }, { y: 0, opacity: 1, duration: 0.7 })
    .fromTo('.hero-word', { y: '0.45em', opacity: 0, rotate: 3 }, { y: 0, opacity: 1, rotate: 0, duration: 0.9, stagger: 0.05 }, '-=0.45')
    .fromTo('[data-hero="lead"],[data-hero="cta"],[data-hero="release"],[data-hero="trust"]', { y: 22, opacity: 0 }, { y: 0, opacity: 1, duration: 0.8, stagger: 0.1, clearProps: 'transform' }, '-=0.55')
    .fromTo('[data-hero="phone"]', { y: 70, opacity: 0, scale: 0.94 }, { y: 0, opacity: 1, scale: 1, duration: 1.2, clearProps: 'transform' }, 0.2)

  // Counters start at 0 only when animating (without JS they show the final value).
  $$('[data-count]').forEach((b) => (b.textContent = '0'))

  // reveal on scroll
  gsap.set('[data-reveal]', { y: 36 })
  ScrollTrigger.batch('[data-reveal]', {
    start: 'top 90%',
    once: true,
    onEnter: (els) => {
      els.forEach((e) => e.classList.add('in-view'))
      gsap.to(els, { opacity: 1, y: 0, duration: 0.9, stagger: 0.09, ease: 'power3.out', clearProps: 'transform' })
      els.forEach((e) => {
        e.querySelectorAll('[data-count]').forEach(countUp)
        if (e.hasAttribute('data-count')) countUp(e)
        const acc = e.querySelector('.acc')
        if (acc) { acc.style.transition = 'stroke-dashoffset 1.6s cubic-bezier(.22,1,.36,1)'; requestAnimationFrame(() => (acc.style.strokeDashoffset = 8)) }
      })
    },
  })
  function countUp(b) {
    if (b.dataset.done) return
    b.dataset.done = '1'
    const end = +b.dataset.count
    const o = { v: 0 }
    gsap.to(o, { v: end, duration: 1.4, ease: 'power3.out', onUpdate: () => (b.textContent = Math.round(o.v)) })
  }

  // progress bar and parallax
  gsap.to('#progress', { scaleX: 1, ease: 'none', scrollTrigger: { start: 0, end: 'max', scrub: 0.2 } })
  $$('[data-blob]').forEach((b) => gsap.to(b, { yPercent: +b.dataset.blob, ease: 'none', scrollTrigger: { start: 0, end: 'max', scrub: true } }))
  $$('[data-parallax]').forEach((d) => gsap.to(d, { yPercent: +d.dataset.parallax, ease: 'none', scrollTrigger: { start: 0, end: 'max', scrub: true } }))

  // header gains a border on scroll
  const nav = document.getElementById('nav')
  ScrollTrigger.create({ start: 10, end: 'max', onToggle: (s) => nav.classList.toggle('border-line', s.isActive) })

  // "magnetic" buttons and mouse-following glow (mouse only)
  if (finePointer) {
    $$('[data-magnet]').forEach((b) => {
      const x = gsap.quickTo(b, 'x', { duration: 0.5, ease: 'power3.out' })
      const y = gsap.quickTo(b, 'y', { duration: 0.5, ease: 'power3.out' })
      b.addEventListener('pointermove', (e) => {
        const r = b.getBoundingClientRect()
        x((e.clientX - (r.left + r.width / 2)) * 0.22)
        y((e.clientY - (r.top + r.height / 2)) * 0.3)
      })
      b.addEventListener('pointerleave', () => { x(0); y(0) })
    })
    $$('[data-spot]').forEach((c) => c.addEventListener('pointermove', (e) => {
      const r = c.getBoundingClientRect()
      c.style.setProperty('--mx', e.clientX - r.left + 'px')
      c.style.setProperty('--my', e.clientY - r.top + 'px')
    }))
  }
}

// A language switch rewrites the title and can change the page height.
onLangChange(() => {
  if (reduced || document.documentElement.classList.contains('no-anim')) return
  splitWords(document.getElementById('heroTitle'))
  ScrollTrigger.refresh()
})

if (reduced) {
  document.documentElement.classList.add('no-anim')
  $$('[data-count]').forEach((b) => (b.textContent = b.dataset.count))
  const acc = document.querySelector('.acc')
  if (acc) acc.style.strokeDashoffset = 8
} else {
  try { initMotion() } catch (err) {
    console.error('Animations disabled:', err)
    document.documentElement.classList.add('no-anim')
    $$('[data-count]').forEach((b) => (b.textContent = b.dataset.count))
  }
}
