// Move ratings as the site shows them: symbol, text key ("cls.*") and the grey ramp
// of the Carbon look (the brighter the badge, the better the move).
export const CLS = [
  ['!!', 'brilliant', '#f8f9fa', '#212529'],
  ['!', 'great', '#e9ecef', '#212529'],
  ['★', 'best', '#dee2e6', '#212529'],
  ['👍', 'excellent', '#ced4da', '#212529'],
  ['✓', 'good', '#adb5bd', '#212529'],
  ['📖', 'book', '#6c757d', '#fff'],
  ['?!', 'inaccuracy', '#6c757d', '#fff'],
  ['?', 'mistake', '#495057', '#fff'],
  ['✗', 'miss', '#495057', '#fff'],
  ['??', 'blunder', '#212529', '#fff'],
]

/** { key: { sym, bg, fg } } */
export const CLS_BY_KEY = Object.fromEntries(CLS.map(([sym, key, bg, fg]) => [key, { sym, bg, fg }]))
