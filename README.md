# Chess Mentor

Overlay para o app do Chess.com no Android: lê o tabuleiro da tela, analisa com o Stockfish
e mostra setas, avaliação, alertas e a classificação de cada lance. Uso pessoal, contra bots.

Plano completo e status: [PLANO.md](PLANO.md).

## Instalar

1. Copie `dist/ChessMentor-0.3.0.apk` para o celular (Android 10+, ARM 64 bits).
2. Abra o arquivo e permita "instalar apps desconhecidos" para o app que abriu o APK.
3. Abra o **Chess Mentor**:
   - toque em **Permitir sobreposição a outros apps** e ative;
   - toque em **Iniciar e abrir o Chess.com**; quando o Android perguntar, escolha **Tela inteira**.
4. No Chess.com, comece uma partida contra um bot. Na posição inicial o Mentor calibra sozinho.
5. Toque no botão ♞ para abrir a gaveta de opções.
6. Para mudar o visual, abra **Personalizar temas, cores e animações** no launcher (antes ou depois de iniciar; com o Mentor ligado, as mudanças valem na hora).

## Compilar

```bash
./scripts/fetch-stockfish.sh          # baixa o Stockfish oficial ARM64 para o APK
./gradlew :core:test                  # testes do núcleo (não precisa de Android SDK)
./gradlew :app:assembleRelease        # precisa do Android SDK (local.properties com sdk.dir)
```

O teste de integração com o Stockfish roda se houver um Stockfish instalado
(`/usr/games/stockfish` ou a variável `STOCKFISH_PATH`).

## Estrutura

- `core/` — Kotlin puro, testável no PC:
  - `chess/` regras, FEN, SAN, PGN
  - `engine/` protocolo UCI e interface de engine
  - `review/` classificação de lances, precisão, livro de aberturas
  - `hints/` treinador: níveis de dica, ameaças, mensagens
  - `vision/` localizar tabuleiro e ler casas
  - `tracker/` dedução de lances a partir da ocupação
  - `style/` temas, cores personalizáveis, animações, código compartilhável "CM1|…"
  - `render/` desenho do overlay (setas, selos, alertas) independente de Android, testável
- `app/` — Android: launcher, serviço de captura, pipeline, overlay e gaveta.

## Licença

O Stockfish é GPLv3. Como o app não será distribuído, isso não impõe obrigações; se um dia
for distribuído, o código precisa ser publicado sob GPLv3.
