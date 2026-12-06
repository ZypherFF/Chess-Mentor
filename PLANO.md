# Chess Mentor — Plano de ação

Overlay para o app do Chess.com (Android) com análise do Stockfish em tempo real.
**Uso pessoal, somente em partidas contra bots.** O APK é publicado na aba Releases do GitHub; o código-fonte é público (GPLv3 por causa do Stockfish embutido).

## Como funciona

```
 Launcher (MainActivity)
   └─ pede permissões → autoriza captura de tela → liga o serviço → abre o Chess.com

 MentorService (primeiro plano)
   Captura (MediaProjection, ~3 fps, meia resolução)
     → BoardLocator   acha o tabuleiro 8x8 em qualquer tema
     → BoardReader    lê cada casa: vazia / peça branca / peça preta
                      (calibra na posição inicial; ignora o que o próprio overlay desenhou)
     → Stabilizer     ignora animações e peças sendo arrastadas
     → PositionTracker deduz o lance legal que explica a mudança
                      (tipos de peça vêm das regras, não da imagem)
     → Stockfish (UCI) analisa a posição nova, MultiPV
     → MoveClassifier classifica o lance (Brilhante … Capivarada)
     → Coach          monta setas, alertas e mensagens conforme o nível de dica
   Overlay
     ├─ camada do tabuleiro (setas, selo do lance, alertas nos cantos, barra de avaliação)
     ├─ botão flutuante ♞ (arrastável)
     └─ gaveta de opções (todas as funções liga/desliga; o padrão é escolha sua)
```

## Fases

| # | Fase | Status |
|---|------|--------|
| 1 | Núcleo de xadrez (regras, FEN, SAN, PGN) — validado com perft | ✅ feito |
| 2 | Protocolo UCI + Stockfish local (binário oficial ARM64 no APK) + API remota opcional | ✅ feito |
| 3 | **Classificação de lances estilo Chess.com** (ideia 1) | ✅ feito |
| 4 | Visão: localizar tabuleiro, ler casas, calibração, máscara do overlay | ✅ feito (testado em telas sintéticas) |
| 5 | Rastreio de partida por lances legais (inclui 2 lances entre quadros, promoções ambíguas, nova partida) | ✅ feito |
| 6 | Launcher + serviço de captura + overlay + gaveta de opções | ✅ feito (APK compila) |
| 7 | Teste no aparelho real e ajuste da visão com prints reais do Chess.com | ✅ v0.2 (ver abaixo) |
| 7b | **Estilo e animações** (v0.3): 11 temas, 20 cores editáveis, setas/selos, animações | ✅ feito (testado em renders; falta validar no aparelho) |
| 8 | Persistência das partidas (Room) e tela de revisão pós-jogo | planejado |
| 9 | Itens "Em breve" da gaveta (abaixo) | planejado |

### Fase 3 — Classificação de lances (detalhe)

Para cada lance comparamos a análise **antes** (melhor lance, MultiPV ≥ 2) com a **depois**:

- Chance de vitória: `50 + 50·(2/(1+e^(−0,00368·cp)) − 1)` (fórmula do Lichess).
- Perda = chance antes (com o melhor lance) − chance depois (com o lance jogado).
- Precisão do lance: `103,17·e^(−0,0435·perda) − 3,17`; precisão da partida = média entre aritmética e harmônica.

| Categoria | Regra |
|---|---|
| 📖 Teoria | sequência está no livro de aberturas |
| !! Brilhante | melhor lance (ou quase) que entrega peça (≥ cavalo) e mantém posição boa |
| ! Ótimo | melhor lance e o 2º melhor perde ≥ 15% de chance ("lance único") |
| ★ Melhor | igual ao da engine (ou perda < 0,5%) |
| 👍 Excelente | perda < 2% |
| ✓ Bom | perda < 5% |
| ?! Imprecisão | perda < 10% |
| ? Erro | perda < 20% |
| ✗ Chance perdida | estava ganhando (≥ 80%) e deixou a vantagem escapar |
| ?? Capivarada | perda ≥ 20% |

O selo aparece no canto da casa de destino, e a mensagem embaixo do tabuleiro diz qual era o melhor lance.

### Gaveta de opções (todas liga/desliga)

**Análise em tempo real:** barra de avaliação · nível de dica (desligado → só avaliação → ameaças →
qual peça mover → lance completo) · 1–3 setas · alertas de peças penduradas · mensagens do treinador.
**Classificação:** meus lances · lances do bot.
**Engine:** local/remota · tempo por lance · threads · meu lado · capturas por segundo.
**Ações:** copiar PGN · recalibrar · pausar · encerrar.

### Fase 9 — "Em breve" (já aparecem desativados na gaveta)

1. Explicações dos lances em linguagem natural (LLM a partir da linha do Stockfish).
2. Importar histórico pela API pública do Chess.com (`api.chess.com/pub/player/{user}/games/...`).
3. Perfil de fraquezas (por fase da partida, tipo de tática, abertura).
4. Quebra-cabeças gerados a partir dos seus erros (repetição espaçada).
5. Diário de aberturas (onde você sai da teoria e o que rende).
6. Análise do uso do relógio.
7. Bots com estilo humano (Maia) para treino.

## Correções da v0.2 (a partir dos testes no aparelho)

| Problema relatado | Causa | Correção |
|---|---|---|
| Para de sugerir depois do 1º lance | A seta cobria as casas de origem/destino; o lance sugerido, feito embaixo dela, não era visto. Ao deduzir depois, o rastreador às vezes errava e ficava um lance à frente (achava que era a vez do bot). | Seta nova que não cobre o centro das casas; leitura do **destaque amarelo do último lance** do Chess.com como prova de qual foi o lance e de quem é a vez; casa parcialmente coberta vale "tem peça" sem arriscar a cor. |
| Perde o tabuleiro ao abrir o menu | A gaveta (ou o menu do app) cobria o tabuleiro; a verificação falhava e o tabuleiro era descartado. | Leitura pausa com a gaveta aberta; quadros com o tabuleiro escurecido por menu são ignorados; só desiste do tabuleiro após 3 quadros seguidos; ao voltar, busca até 3 lances perdidos. |
| (achado nos testes) Casa de canto vazia lida como peça | As coordenadas "8"/"h" desenhadas pelo app numa casa vazia (após o roque). | A leitura ignora os cantos onde o app escreve as coordenadas. |

Testes novos: os 3 prints enviados viram teste automático (tabuleiro, 64 casas e destaque do último
lance), e uma simulação ponta a ponta joga 18 partidas (brancas/pretas, com menu do app e com a
gaveta cobrindo o tabuleiro) exigindo sugestão em todos os lances.

## Histórico da fase 7

A visão foi testada em telas **sintéticas** que imitam o app (tabuleiro verde/creme, coordenadas,
destaque do último lance, setas do overlay), nas duas orientações. Ela ainda não foi validada com
o app real. Para ajustar:

1. Instale o APK, abra uma partida contra bot e veja se o status muda para "Partida detectada".
2. Se não detectar, mande 2–3 **prints da tela** (posição inicial e meio de jogo, com o seu tema
   de tabuleiro/peças). Eles viram testes automatizados e servem para calibrar os limiares.

Riscos conhecidos: tema de peças muito diferente do padrão, tabuleiro em modo paisagem/tablet,
e captura bloqueada se o app marcar a tela como segura (aparece preta).

## v0.3 — Estilo e animações

Tela **Estilo e animações** no launcher (com prévia ao vivo que usa o mesmo desenhista do overlay):

- **Temas:** Clássico, Meia-noite, Neon, Floresta, Pôr do sol, Gelo, Alto contraste, Papel, Sakura, Tinta, Lava; estilo de seta (sólida, cometa, brilho, tracejada), paleta dos selos, espessura/opacidade/tamanho do texto.
- **Cores:** 20 pontos editáveis (setas, barra de avaliação, mensagens, alertas, selos, botão ♞, gaveta) com seletor HSV/hex/transparência; código "CM1|…" para copiar/colar.
- **Animações:** seta cresce/surge, pulso do melhor lance, zoom na peça pendurada, pulso na captura grátis, selo salta/treme, estrelinhas em lance brilhante, barra de avaliação suave, mensagem deslizando/digitada, botão ♞ respirando, gaveta deslizando; velocidade e intensidade.
- **Regra de ouro:** nada do que o overlay desenha pode atrapalhar a leitura do tabuleiro. O desenhista devolve a máscara exata de cada quadro; testes garantem que todo pixel pintado está na máscara e que o centro das casas continua livre.
