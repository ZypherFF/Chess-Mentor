// Finished games from the Chess.com public API (https://www.chess.com/news/view/published-data-api).
// Only monthly archives are used: they hold completed games, never games in progress.
const API = 'https://api.chess.com/pub/player/'

export class PlayerNotFound extends Error {}

async function getJson(url) {
  const r = await fetch(url)
  if (r.status === 404) throw new PlayerNotFound()
  if (!r.ok) throw new Error('HTTP ' + r.status)
  return r.json()
}

/** Monthly archive URLs, newest first. */
export async function archives(username) {
  const j = await getJson(API + encodeURIComponent(username.trim().toLowerCase()) + '/games/archives')
  return [...(j.archives || [])].reverse()
}

/** Standard-chess games of one archive that have ended, newest first. */
export async function games(archiveUrl) {
  const j = await getJson(archiveUrl)
  return (j.games || [])
    .filter((g) => g.rules === 'chess' && g.pgn && isFinished(g.pgn))
    .sort((a, b) => b.end_time - a.end_time)
}

// Fail closed: a game without a final result is never offered for analysis.
const isFinished = (pgn) => /\[Result "(1-0|0-1|1\/2-1\/2)"\]/.test(pgn)

const DRAWS = new Set(['agreed', 'repetition', 'stalemate', 'insufficient', '50move', 'timevsinsufficient'])

/** 'win' | 'loss' | 'draw' from the point of view of [username]. */
export function outcome(game, username) {
  const me = game.white.username.toLowerCase() === username.toLowerCase() ? game.white : game.black
  if (me.result === 'win') return 'win'
  return DRAWS.has(me.result) ? 'draw' : 'loss'
}
