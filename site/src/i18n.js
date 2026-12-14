// English and Portuguese. Page texts live in index.html in English (data-i18n attributes);
// this file holds their Portuguese versions and the texts that scripts render.
// The browser language decides the first visit; a manual choice is remembered.
const KEY = 'cm-lang'

const PT = {
  "nav.features": "Recursos",
  "nav.style": "Estilo",
  "nav.how": "Como funciona",
  "nav.faq": "Dúvidas",
  "nav.download": "Baixar no GitHub",
  "nav.downloadShort": "Baixar",
  "hero.eyebrow": "Stockfish no seu bolso · Android",
  "hero.title": "Chess Mentor, o seu coach para <span data-grad>partidas acirradas.</span>",
  "hero.lead": "Setas com os melhores lances, alerta de peça pendurada e uma nota para cada jogada — tudo em tempo real, por cima do seu tabuleiro. Treine contra bots e veja o seu jogo subir de nível.",
  "hero.download": "Baixar no GitHub",
  "hero.code": "Ver o código",
  "hero.latest": "Última versão",
  "hero.free": "gratuito",
  "hero.realtime": "<span class=\"mono\">⚡</span> <b class=\"font-bold text-ink\">Tempo real</b> a cada lance",
  "hero.offline": "<span class=\"mono\">🔌</span> <b class=\"font-bold text-ink\">Offline</b> com Stockfish embutido",
  "hero.themes": "<span class=\"mono\">🎨</span> <b class=\"font-bold text-ink\">11 temas</b> + suas cores",
  "phone.you": "Você",
  "phone.move2": "2. Cf3 <i style=\"background:#6c757d\">📖</i>",
  "phone.move2b": "Cc6",
  "phone.move4": "4. Cc3 <i style=\"background:#adb5bd;color:#212529\">👍</i>",
  "phone.move4b": "Cf6",
  "card.brilliant": "Brilhante",
  "card.brilliantSub": "Cg5 — sacrifício certeiro",
  "card.accuracy": "Precisão",
  "card.accuracySub": "na sua última partida",
  "features.kicker": "Recursos",
  "features.title": "Um treinador que joga junto.",
  "features.lead": "O Chess Mentor lê o tabuleiro da tela, pergunta ao Stockfish e responde com o visual que você escolher. Cada função liga e desliga num toque.",
  "f.arrows": "Setas que pensam junto",
  "f.arrowsText": "Até 3 setas com os melhores lances, a principal pulsando. Elas nunca cobrem as peças — a leitura continua precisa.",
  "f.best": "Melhor",
  "f.second": "2º",
  "f.third": "3º",
  "f.danger": "Peça pendurada? Zoom.",
  "f.dangerText": "Cantoneiras dão um zoom-in na peça em perigo e ficam respirando até você resolver.",
  "f.rating": "Cada lance ganha uma nota",
  "f.ratingText": "De Brilhante a Capivarada: o selo aparece na casa do lance, com estrelinhas quando você manda bem.",
  "f.hints": "Dicas no seu ritmo",
  "f.hintsText": "Escolha quanta ajuda quer: só a avaliação, as ameaças, qual peça mover ou o lance completo.",
  "f.level1": "Avaliação",
  "f.level2": "Ameaças",
  "f.level3": "Qual peça",
  "f.level4": "Lance completo",
  "f.offline": "Funciona offline",
  "f.offlineText": "O Stockfish vem dentro do app. Sem internet, sem fila, sem espera.",
  "f.live": "Precisão e abertura ao vivo",
  "f.liveText": "A gaveta ♞ mostra sua precisão, a do bot, a abertura jogada e quantos lances de cada tipo você fez. Copie o PGN com um toque e estude depois.",
  "f.opening": "<b class=\"text-ink\">Abertura Italiana</b><br>!! 1 · ★ 14 · 👍 9 · ?! 2<br><span class=\"text-ink-3\">bot: 84,3%</span>",
  "style.kicker": "Estilo e animações",
  "style.title": "Seu tabuleiro, sua vibe.",
  "style.lead": "11 temas prontos, 20 cores editáveis, 4 estilos de seta e animações que dá para acelerar, suavizar ou desligar. Toque num tema e veja a mudança.",
  "style.arrow": "Estilo da seta",
  "style.msg": "Melhor lance: Cg5 — ataca f7 duas vezes.",
  "how.kicker": "Como funciona",
  "how.title": "Três passos até o primeiro !!",
  "how.lead": "Sem cadastro, sem conta. Baixe, permita e jogue.",
  "how.s1": "Baixe no GitHub",
  "how.s1Text": "Abra a página de <a class=\"font-semibold text-accent underline decoration-2 underline-offset-4\" href=\"https://github.com/ZypherFF/Chess-Mentor/releases/latest\" target=\"_blank\" rel=\"noopener\">Releases</a>, baixe o APK mais recente e abra o arquivo no celular (Android 10+).",
  "how.s2": "Escolha seu visual",
  "how.s2Text": "Permita a sobreposição e passe em <b>Estilo e animações</b> para deixar tudo com a sua cara antes de começar.",
  "how.s3": "Jogue contra um bot",
  "how.s3Text": "Toque em iniciar, compartilhe a tela inteira e comece a partida. O Mentor calibra sozinho.",
  "count.themes": "temas prontos",
  "count.colors": "cores personalizáveis",
  "count.anims": "animações ajustáveis",
  "count.moves": "tipos de lance",
  "faq.kicker": "Dúvidas",
  "faq.title": "Perguntas frequentes",
  "faq.q1": "Preciso de root ou de computador?",
  "faq.a1": "Não. O Mentor usa a captura de tela do próprio Android e a permissão de sobreposição. Tudo roda no celular.",
  "faq.q2": "Funciona sem internet?",
  "faq.a2": "Sim. O Stockfish vem embutido no app. A engine remota é opcional e só é usada se você escolher.",
  "faq.q3": "Posso usar em partidas contra pessoas?",
  "faq.a3": "Não deveria. O <a class=\"font-semibold text-accent underline underline-offset-4\" href=\"https://www.chess.com/legal/fair-play\" target=\"_blank\" rel=\"noopener\">regulamento de fair play do Chess.com</a> proíbe o uso de engines durante partidas. O projeto existe para treinar contra bots e estudar as suas próprias partidas.",
  "faq.q4": "É gratuito? Posso ver o código?",
  "faq.a4": "É gratuito e o código está aberto no <a class=\"font-semibold text-accent underline underline-offset-4\" href=\"https://github.com/ZypherFF/Chess-Mentor\" target=\"_blank\" rel=\"noopener\">GitHub</a>. O app inclui o Stockfish, licenciado sob GPLv3.",
  "faq.q5": "Quais celulares são compatíveis?",
  "faq.a5": "Android 10 ou mais novo, com processador ARM de 64 bits (a grande maioria dos aparelhos atuais) e o app do Chess.com instalado.",
  "faq.q6": "O app coleta meus dados?",
  "faq.a6": "Não há conta nem coleta de dados. A análise roda no aparelho; a internet só é usada se você ativar a engine remota.",
  "end.title": "Pronto para a próxima partida acirrada?",
  "end.text": "Baixe no GitHub, escolha seu tema e desafie um bot. O seu coach já está esperando no canto da tela.",
  "end.download": "Baixar Chess Mentor",
  "end.github": "Ver no GitHub →",
  "foot.note": "Projeto pessoal · para treinar contra bots · análise pelo Stockfish (GPLv3)",
  "phone.aria": "Demonstração do Chess Mentor em uma partida: setas, alertas e notas de lance sobre o tabuleiro",
  "themes.aria": "Temas",
  "arrow.aria": "Estilo da seta",
  "foot.aria": "Rodapé",
  "lang.aria": "Idioma",
  "meta.title": "Chess Mentor — o seu coach para partidas acirradas",
  "meta.description": "Chess Mentor: análise do Stockfish em tempo real por cima do seu tabuleiro. Setas com os melhores lances, alerta de peça pendurada e nota para cada jogada. Android, gratuito e de código aberto.",
  "cls.brilliant": "Brilhante",
  "cls.great": "Ótimo",
  "cls.best": "Melhor",
  "cls.excellent": "Excelente",
  "cls.good": "Bom",
  "cls.book": "Teoria",
  "cls.inaccuracy": "Imprecisão",
  "cls.mistake": "Erro",
  "cls.miss": "Chance perdida",
  "cls.blunder": "Capivarada",
  "scene.best": "Melhor lance: Cg5 · profundidade 19",
  "scene.danger": "Atenção: bispo em c4 sob ataque",
  "scene.brilliant": "Brilhante! Cg5!! era o melhor lance",
  "scene.blunder": "Capivarada… o melhor era O-O",
  "theme.classic": "Clássico",
  "theme.midnight": "Meia-noite",
  "theme.neon": "Neon Cyber",
  "theme.forest": "Floresta",
  "theme.sunset": "Pôr do sol",
  "theme.ice": "Gelo",
  "theme.contrast": "Alto contraste",
  "theme.paper": "Papel",
  "theme.sakura": "Sakura",
  "theme.ink": "Tinta",
  "theme.lava": "Lava",
  "arrow.auto": "Seguir o tema",
  "arrow.solid": "Sólida",
  "arrow.comet": "Cometa",
  "arrow.glow": "Brilho",
  "arrow.dashed": "Tracejada",
  "nav.analyzer": "Analisador",
  "foot.analyzer": "Analisador",
  // analyzer page
  "an.meta.title": "Analisador — Chess Mentor",
  "an.meta.description": "Revise suas partidas terminadas do Chess.com com o Stockfish, direto no navegador: nota para cada lance, precisão e as melhores alternativas.",
  "an.navHome": "Início",
  "an.title": "Revise suas partidas do Chess.com.",
  "an.lead": "Digite seu usuário do Chess.com, escolha uma partida terminada e o Stockfish dá nota a cada lance, aqui mesmo no navegador — do mesmo jeito que o app.",
  "an.userLabel": "Usuário do Chess.com",
  "an.userPlaceholder": "usuário",
  "an.find": "Buscar partidas",
  "an.older": "Carregar partidas mais antigas",
  "an.navAria": "Lances",
  "an.first": "Primeiro lance",
  "an.prev": "Lance anterior",
  "an.next": "Próximo lance",
  "an.last": "Último lance",
  "an.flip": "Girar o tabuleiro",
  "an.sound": "Som",
  "an.reviewTitle": "Revisão da partida",
  "an.depth": "Profundidade",
  "an.fast": "Rápida",
  "an.normal": "Normal",
  "an.deep": "Profunda",
  "an.accWhite": "Precisão das brancas",
  "an.accBlack": "Precisão das pretas",
  "an.fairplay": "Só aparecem partidas terminadas: partidas em andamento nunca são analisadas. O Chess Mentor serve para estudar as suas partidas e treinar contra bots, nunca para ajudar durante partidas contra pessoas.",
  "an.credits": "Partidas da API pública do Chess.com · análise pelo Stockfish 19 (GPLv3)",
  "an.badName": "Digite um nome de usuário válido do Chess.com.",
  "an.loading": "Buscando partidas…",
  "an.noGames": "Nenhuma partida terminada encontrada.",
  "an.notFound": "Jogador não encontrado no Chess.com.",
  "an.error": "Não foi possível falar com o Chess.com. Tente de novo em instantes.",
  "an.pick": "Partidas de {user}. Escolha uma para analisar.",
  "an.white": "Brancas",
  "an.black": "Pretas",
  "an.whiteShort": "Brancas",
  "an.blackShort": "Pretas",
  "an.tc.bullet": "Bullet",
  "an.tc.blitz": "Blitz",
  "an.tc.rapid": "Rápida",
  "an.tc.daily": "Diária",
  "an.win": "Vitória",
  "an.loss": "Derrota",
  "an.draw": "Empate",
  "an.engineError": "O Stockfish parou de responder. Recarregue a página e tente de novo.",
  "an.analyzing": "Analisando: {n} de {total} posições…",
  "an.done": "Análise concluída.",
  "an.opening": "Abertura:",
  "an.start": "Posição inicial. Use as setas para percorrer a partida.",
  "an.waiting": "{san} — aguardando a análise…",
  "an.isBook": "{san} é um lance de teoria.",
  "an.isGood": "{san}: {cls}.",
  "an.bestWas": "{san}: {cls}. O melhor era {best}.",
}

const EN = {
  "an.badName": "Type a valid Chess.com username.",
  "an.loading": "Looking for games…",
  "an.noGames": "No finished games found.",
  "an.notFound": "Player not found on Chess.com.",
  "an.error": "Could not reach Chess.com. Try again in a moment.",
  "an.pick": "Games of {user}. Pick one to analyze.",
  "an.white": "White",
  "an.black": "Black",
  "an.whiteShort": "White",
  "an.blackShort": "Black",
  "an.tc.bullet": "Bullet",
  "an.tc.blitz": "Blitz",
  "an.tc.rapid": "Rapid",
  "an.tc.daily": "Daily",
  "an.win": "Win",
  "an.loss": "Loss",
  "an.draw": "Draw",
  "an.engineError": "Stockfish stopped responding. Reload the page and try again.",
  "an.analyzing": "Analyzing: {n} of {total} positions…",
  "an.done": "Analysis complete.",
  "an.opening": "Opening:",
  "an.start": "Starting position. Use the arrows to step through the game.",
  "an.waiting": "{san} — waiting for the analysis…",
  "an.isBook": "{san} is a book move.",
  "an.isGood": "{san}: {cls}.",
  "an.bestWas": "{san}: {cls}. Best was {best}.",
  "cls.brilliant": "Brilliant",
  "cls.great": "Great",
  "cls.best": "Best",
  "cls.excellent": "Excellent",
  "cls.good": "Good",
  "cls.book": "Book",
  "cls.inaccuracy": "Inaccuracy",
  "cls.mistake": "Mistake",
  "cls.miss": "Missed win",
  "cls.blunder": "Blunder",
  "scene.best": "Best move: Ng5 · depth 19",
  "scene.danger": "Watch out: bishop on c4 under attack",
  "scene.brilliant": "Brilliant! Ng5!! was the best move",
  "scene.blunder": "Blunder… O-O was best",
  "theme.classic": "Classic",
  "theme.midnight": "Midnight",
  "theme.neon": "Neon Cyber",
  "theme.forest": "Forest",
  "theme.sunset": "Sunset",
  "theme.ice": "Ice",
  "theme.contrast": "High contrast",
  "theme.paper": "Paper",
  "theme.sakura": "Sakura",
  "theme.ink": "Ink",
  "theme.lava": "Lava",
  "arrow.auto": "Follow theme",
  "arrow.solid": "Solid",
  "arrow.comet": "Comet",
  "arrow.glow": "Glow",
  "arrow.dashed": "Dashed",
}

const listeners = []
let lang = 'en'
// Key prefix of the page title and description ("meta" on the home page).
const META = document.body.dataset.i18nMeta || 'meta'

export const t = (key) => (lang === 'pt' ? PT[key] : EN[key]) ?? EN[key]
/** Fills {name} placeholders of a text. */
export const tf = (key, vars) => t(key).replace(/\{(\w+)\}/g, (_, k) => vars[k] ?? '')
export const currentLang = () => lang
export const onLangChange = (fn) => listeners.push(fn)

function detect() {
  try {
    const saved = localStorage.getItem(KEY)
    if (saved === 'en' || saved === 'pt') return saved
  } catch { /* storage blocked: follow the browser */ }
  const preferred = navigator.languages?.[0] || navigator.language || 'en'
  return preferred.toLowerCase().startsWith('pt') ? 'pt' : 'en'
}

function apply(next) {
  lang = next
  document.documentElement.lang = lang === 'pt' ? 'pt-BR' : 'en'
  document.querySelectorAll('[data-i18n]').forEach((el) => (el.innerHTML = t(el.dataset.i18n)))
  document.querySelectorAll('[data-i18n-aria]').forEach((el) => el.setAttribute('aria-label', t(el.dataset.i18nAria)))
  document.querySelectorAll('[data-i18n-placeholder]').forEach((el) => (el.placeholder = t(el.dataset.i18nPlaceholder)))
  document.title = t(META + '.title')
  document.querySelector('meta[name="description"]').content = t(META + '.description')
  document.querySelectorAll('[data-lang]').forEach((b) => b.setAttribute('aria-pressed', b.dataset.lang === lang))
  listeners.forEach((fn) => fn())
}

export function initI18n() {
  // Keep the English text from the HTML so it can be restored.
  document.querySelectorAll('[data-i18n]').forEach((el) => (EN[el.dataset.i18n] = el.innerHTML))
  document.querySelectorAll('[data-i18n-aria]').forEach((el) => (EN[el.dataset.i18nAria] = el.getAttribute('aria-label')))
  document.querySelectorAll('[data-i18n-placeholder]').forEach((el) => (EN[el.dataset.i18nPlaceholder] = el.placeholder))
  EN[META + '.title'] = document.title
  EN[META + '.description'] = document.querySelector('meta[name="description"]').content
  document.querySelectorAll('[data-lang]').forEach((b) => b.addEventListener('click', () => {
    try { localStorage.setItem(KEY, b.dataset.lang) } catch { /* the choice lasts for this visit */ }
    if (b.dataset.lang !== lang) apply(b.dataset.lang)
  }))
  apply(detect())
}
