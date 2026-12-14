// Short move sounds synthesized with the Web Audio API (no audio files).
const KEY = 'cm-sound'
let ctx = null
let enabled = true
try { enabled = localStorage.getItem(KEY) !== 'off' } catch { /* storage blocked: sound stays on */ }

export const soundOn = () => enabled
export function setSound(v) {
  enabled = v
  try { localStorage.setItem(KEY, v ? 'on' : 'off') } catch { /* the choice lasts for this visit */ }
}

function audio() {
  ctx ??= new AudioContext()
  if (ctx.state === 'suspended') ctx.resume()
  return ctx
}

// A wooden knock: a burst of noise through a band-pass filter.
function knock(at, freq, dur, gain) {
  const a = audio(), t = a.currentTime + at
  const buf = a.createBuffer(1, Math.ceil(a.sampleRate * dur), a.sampleRate)
  const data = buf.getChannelData(0)
  for (let i = 0; i < data.length; i++) data[i] = (Math.random() * 2 - 1) * (1 - i / data.length) ** 3
  const src = a.createBufferSource()
  src.buffer = buf
  const bp = a.createBiquadFilter()
  bp.type = 'bandpass'
  bp.frequency.value = freq
  bp.Q.value = 1.2
  const g = a.createGain()
  g.gain.value = gain
  src.connect(bp).connect(g).connect(a.destination)
  src.start(t)
}

function tone(at, freq, dur, gain, type = 'triangle') {
  const a = audio(), t = a.currentTime + at
  const o = a.createOscillator()
  o.type = type
  o.frequency.value = freq
  const g = a.createGain()
  g.gain.setValueAtTime(0.0001, t)
  g.gain.exponentialRampToValueAtTime(gain, t + 0.01)
  g.gain.exponentialRampToValueAtTime(0.0001, t + dur)
  o.connect(g).connect(a.destination)
  o.start(t)
  o.stop(t + dur + 0.02)
}

const SOUNDS = {
  move: () => knock(0, 1700, 0.07, 0.9),
  capture: () => { knock(0, 1300, 0.07, 1.1); knock(0.06, 800, 0.09, 1) },
  check: () => { knock(0, 1700, 0.07, 0.8); tone(0.05, 880, 0.14, 0.12); tone(0.15, 1175, 0.2, 0.1) },
  mate: () => { knock(0, 1300, 0.08, 1); [523, 659, 784, 1047].forEach((f, i) => tone(0.08 + i * 0.11, f, i === 3 ? 0.6 : 0.16, 0.12)) },
}

/** Sound of a move: checkmate > check > capture > plain move. */
export function playMove(move) {
  if (!enabled || !move) return
  const kind = move.san.includes('#') ? 'mate' : move.san.includes('+') ? 'check' : move.captured ? 'capture' : 'move'
  try { SOUNDS[kind]() } catch { /* audio unavailable */ }
}
