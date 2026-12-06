# ♞ Chess Mentor

**O seu coach para partidas acirradas.** Um overlay para Android que analisa a partida que você está jogando no app do Chess.com com o Stockfish e mostra, por cima do tabuleiro, os melhores lances, alertas de peças penduradas e a nota de cada jogada (de Brilhante a Capivarada).

🇺🇸 [Read in English](README.md)

> 💻 **No computador?** Use o **[Chess Mentor PC](https://github.com/ZypherFF/Chess-Mentor-PC)**, a extensão para Chrome/Edge com os mesmos recursos, temas e código de estilo.

- 🏹 Setas com até 3 melhores lances
- 🎯 Alertas de peças penduradas e de capturas grátis
- 🏅 Selo com a nota de cada lance
- 🧭 Níveis de dica: só avaliação → ameaças → qual peça mover → lance completo
- 🎨 11 temas, 20 cores editáveis e animações ajustáveis
- 🌐 Três idiomas: English (padrão), Português (Brasil) e Español
- 🔌 Stockfish embutido: funciona sem internet

> **Uso pessoal, somente em partidas contra bots.** Veja o [aviso sobre as regras do Chess.com](#aviso-importante).

---

## Instalar (sem compilar)

1. Acesse a página de **[Releases](https://github.com/ZypherFF/Chess-Mentor/releases)** e baixe o `ChessMentor-x.y.z.apk` mais recente.
2. No celular, abra o arquivo e permita **instalar apps desconhecidos** para o app que abriu o APK.
3. Abra o **Chess Mentor** e:
   - toque em **Permitir sobreposição a outros apps** e ative a permissão;
   - toque em **Iniciar e abrir o Chess.com**;
   - quando o Android perguntar, escolha **Tela inteira**.
4. No Chess.com, comece uma partida contra um bot. Na posição inicial, o Mentor se calibra sozinho.
5. Toque no botão **♞** para abrir a gaveta de opções.

**Requisitos:** Android 10 ou mais novo, processador ARM de 64 bits (arm64-v8a) e o app do Chess.com instalado.

## Usar

| Onde | O que fazer |
|---|---|
| Launcher › **Idioma** | Alterna entre English, Português (Brasil) e Español. Vale para o launcher, a gaveta e as mensagens do treinador. |
| Launcher › **Estilo e animações** | Escolher tema, estilo de seta, cores e animações. A prévia mostra o resultado ao vivo. |
| Botão **♞** (arrastável) | Abre e fecha a gaveta de opções. |
| Gaveta | Liga/desliga cada recurso, copia o PGN, recalibra, pausa ou encerra o Mentor. |
| Código de estilo | Em Estilo › Temas, copie o código `CM1|…` para levar seu visual a outro aparelho ou ao [Chess Mentor PC](https://github.com/ZypherFF/Chess-Mentor-PC). |

A leitura do tabuleiro pausa enquanto a gaveta está aberta, para o menu não ser confundido com o tabuleiro.

## Versão PC

O **[Chess Mentor PC](https://github.com/ZypherFF/Chess-Mentor-PC)** leva o Mentor para o computador como uma extensão para Chrome/Edge. Ele lê o tabuleiro direto da página do Chess.com (sem captura de tela) e roda o Stockfish dentro do navegador. Tem a mesma gaveta, os mesmos temas, animações e idiomas, e o código de estilo `CM1|…` funciona nos dois: copie o seu visual no celular e cole no computador, ou o contrário.

Assim como este app, ele é feito para partidas contra bots e para o tabuleiro de análise: só funciona em `chess.com/play/computer` e `chess.com/analysis` e fica pausado em qualquer outro lugar.

## Compilar a partir do código

Precisa de **JDK 17+** e, para o APK, do **Android SDK**.

```bash
git clone https://github.com/ZypherFF/Chess-Mentor.git
cd Chess-Mentor
./scripts/fetch-stockfish.sh        # baixa o Stockfish oficial ARM64 para embutir no APK
./gradlew :core:test                # testes do núcleo (não precisa de Android SDK)
./gradlew :app:assembleRelease      # gera app/build/outputs/apk/release/app-release.apk
```

Para o APK, crie um arquivo `local.properties` com `sdk.dir=/caminho/para/android-sdk`.

## Site

O site de divulgação fica em `site/` e é publicado automaticamente no GitHub Pages: **https://zypherff.github.io/Chess-Mentor/**

```bash
cd site
npm install
npm run dev       # prévia local com atualização automática
npm run build     # versão de produção em site/dist
```

## Estrutura do projeto

```
core/   Kotlin puro, testável no PC
  chess/     regras, FEN, SAN, PGN
  engine/    protocolo UCI e interface de engine (Stockfish local ou API remota)
  review/    classificação de lances, precisão e livro de aberturas
  hints/     níveis de dica, ameaças e mensagens do treinador
  vision/    localizar o tabuleiro na tela e ler as casas
  tracker/   dedução dos lances a partir das mudanças no tabuleiro
  style/     temas, cores, animações e código de estilo
  render/    desenho do overlay, independente de Android (testável e exportável em PNG)
app/    Android: launcher, captura de tela, pipeline, overlay e gaveta
site/   site de divulgação (Vite + Tailwind CSS + GSAP), publicado no GitHub Pages
```

O plano de desenvolvimento (fases e decisões de projeto) fica fora deste repositório.

## Roadmap

- Assistente virtual com a personalidade que você escolher (Suportivo, Alegre, Melancólico, Chato…).
- Explicações dos lances em linguagem natural, importação do histórico do Chess.com, perfil de fraquezas, quebra-cabeças com os seus erros, diário de aberturas, análise do relógio e bots com estilo humano.

## Limitações conhecidas

- Testado com telas sintéticas e capturas reais enviadas durante o desenvolvimento; visual e detecção podem variar com o tema de tabuleiro e de peças do Chess.com.
- Somente Android com ARM de 64 bits.
- Tabuleiro em modo paisagem ou em tablet ainda não foi validado.
- Se o app marcar a tela como segura, a captura sai preta e o Mentor não funciona.

## Aviso importante

O Chess Mentor mostra análise de engine sobre a partida em andamento. O [regulamento de fair play do Chess.com](https://www.chess.com/legal/fair-play) proíbe o uso de engines durante partidas. Use o projeto para **treinar contra bots** e estudar as suas próprias partidas, e não em partidas valendo rating contra pessoas.

## Licença

O binário e o repositório inclui o **Stockfish**, ambos licenciados sob GPLv3. Por isso, o código-fonte deste repositório fica disponível para quem recebe o APK.
