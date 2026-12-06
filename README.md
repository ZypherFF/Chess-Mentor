# ♞ Chess Mentor

**Your coach for close games.** An Android overlay that analyzes the game you are playing in the Chess.com app with Stockfish and shows, on top of the board, the best moves, hanging-piece alerts, and a rating for every move (from Brilliant to Blunder).

🇧🇷 [Leia em português](README.pt-BR.md)

> 💻 **On a computer?** Use **[Chess Mentor PC](https://github.com/ZypherFF/Chess-Mentor-PC)**, the Chrome/Edge extension with the same features, themes, and style code.

- 🏹 Arrows for up to 3 best moves
- 🎯 Alerts for hanging pieces and free captures
- 🏅 A badge with the rating of each move
- 🧭 Hint levels: evaluation only → threats → which piece to move → full move
- 🎨 11 themes, 20 editable colors, and adjustable animations
- 🌐 Three languages: English (default), Português (Brasil) and Español
- 🔌 Embedded Stockfish: works without internet

> **Personal use, bot games only.** See the [notice about Chess.com rules](#important-notice).

---

## Install (no build required)

1. Open the **[Releases](https://github.com/ZypherFF/Chess-Mentor/releases)** page and download the latest `ChessMentor-x.y.z.apk`.
2. On your phone, open the file and allow **install unknown apps** for the app that opened it.
3. Open **Chess Mentor** and:
   - tap **Allow overlay over other apps** and turn the permission on;
   - tap **Start and open Chess.com**;
   - when Android asks, choose **Entire screen**.
4. In Chess.com, start a game against a bot. From the starting position, Mentor calibrates itself.
5. Tap the **♞** button to open the options drawer.

**Requirements:** Android 10 or newer, a 64-bit ARM processor (arm64-v8a), and the Chess.com app installed.

## Usage

| Where | What to do |
|---|---|
| Launcher › **Language** | Switch between English, Português (Brasil) and Español. It applies to the launcher, the drawer and the coach messages. |
| Launcher › **Style and animations** | Choose a theme, arrow style, colors, and animations. The preview shows the result live. |
| **♞** button (draggable) | Opens and closes the options drawer. |
| Drawer | Turns each feature on or off, copies the PGN, recalibrates, pauses, or stops Mentor. |
| Style code | In Style › Themes, copy the `CM1|…` code to bring your look to another device or to [Chess Mentor PC](https://github.com/ZypherFF/Chess-Mentor-PC). |

Board reading pauses while the drawer is open, so the menu is not mistaken for the board.

## PC version

**[Chess Mentor PC](https://github.com/ZypherFF/Chess-Mentor-PC)** brings Mentor to the computer as a Chrome/Edge extension. It reads the board straight from the Chess.com page (no screen capture) and runs Stockfish inside the browser. It has the same drawer, themes, animations, and languages, and the `CM1|…` style code works in both: copy your look on the phone and paste it on the computer, or the other way around.

Like this app, it is meant for bot games and the analysis board: it only works on `chess.com/play/computer` and `chess.com/analysis` and stays paused everywhere else.

## Build from source

You need **JDK 17+** and, for the APK, the **Android SDK**.

```bash
git clone https://github.com/ZypherFF/Chess-Mentor.git
cd Chess-Mentor
./scripts/fetch-stockfish.sh        # downloads the official ARM64 Stockfish to embed in the APK
./gradlew :core:test                # core tests (no Android SDK needed)
./gradlew :app:assembleRelease      # builds app/build/outputs/apk/release/app-release.apk
```

For the APK, create a `local.properties` file with `sdk.dir=/path/to/android-sdk`.

## Website

The promotional website lives in `site/` and is published automatically to GitHub Pages: **https://zypherff.github.io/Chess-Mentor/**

```bash
cd site
npm install
npm run dev       # local preview with hot reload
npm run build     # production build in site/dist
```

## Project structure

```
core/   Pure Kotlin, testable on a PC
  chess/     rules, FEN, SAN, PGN
  engine/    UCI protocol and engine interface (local Stockfish or remote API)
  review/    move classification, accuracy, and opening book
  hints/     hint levels, threats, and coach messages
  vision/    finding the board on screen and reading its squares
  tracker/   deducing moves from changes on the board
  style/     themes, colors, animations, and the style code
  render/    overlay drawing, independent of Android (testable and exportable to PNG)
app/    Android: launcher, screen capture, pipeline, overlay, and drawer
site/   promotional website (Vite + Tailwind CSS + GSAP), published on GitHub Pages
```

The development plan (phases and design decisions) is kept outside this repository.

## Roadmap

- Virtual assistant with a personality you choose (Supportive, Cheerful, Melancholic, Grumpy…).
- Natural-language move explanations, Chess.com history import, weakness profile, puzzles from your own mistakes, opening journal, clock analysis, and human-like bots.

## Known limitations

- Tested with synthetic screens and real captures sent during development; visuals and detection may vary with the Chess.com board and piece themes.
- Android with 64-bit ARM only.
- Landscape or tablet boards have not been validated yet.
- If the app marks the screen as secure, the capture comes out black and Mentor does not work.

## Important notice

Chess Mentor shows engine analysis of the game in progress. The [Chess.com fair play policy](https://www.chess.com/legal/fair-play) prohibits engine use during games. Use this project to **train against bots** and to study your own games, not in rated games against people.

## License

The binary and the repo includes **Stockfish**, licensed under GPLv3. For that reason, this repository's source code is available to anyone who receives the APK.
