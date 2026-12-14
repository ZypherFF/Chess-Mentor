# ♞ Chess Mentor

**Your coach for close games.** An Android overlay that analyzes the game you are playing in the Chess.com app with Stockfish and shows, on top of the board, the best moves, hanging-piece alerts, and a rating for every move (from Brilliant to Blunder).

🌐 **Official website: https://zypherff.github.io/Chess-Mentor/**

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
| Style code | In Style › Themes, copy the `CM1|…` code to bring your look to another device. |

Board reading pauses while the drawer is open, so the menu is not mistaken for the board.

## Analyzer

The website also has an **[Analyzer](https://zypherff.github.io/Chess-Mentor/analyzer.html)** for games you have already played. Type your Chess.com username, pick a finished game, and Stockfish reviews it right in your browser: a rating for every move, accuracy for both sides, the opening, the best alternative when a move falls short, and corners around pieces left under attack. Nothing to install.

Only finished games are listed; games in progress are never analyzed.

![Analyzer reviewing a game in the middlegame](docs/analyzer.png)

## Build from source

You need **JDK 17 to 24** and, for the APK, the **Android SDK**.

```bash
git clone https://github.com/ZypherFF/Chess-Mentor.git
cd Chess-Mentor
./scripts/fetch-stockfish.sh        # downloads the official ARM64 Stockfish to embed in the APK
./gradlew :core:test                # core tests (no Android SDK needed)
./gradlew :app:assembleRelease      # builds app/build/outputs/apk/release/app-release.apk
```

For the APK, create a `local.properties` file with `sdk.dir=/path/to/android-sdk`.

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

## Suggestions

Have an idea for a future update? Open a [pull request](https://github.com/ZypherFF/Chess-Mentor/pulls) describing it in detail and, if possible, include the code changes that implement it. Ideas must respect the [notice about Chess.com rules](#important-notice).

## Known limitations

- Tested with synthetic screens and real screenshots; visuals and detection may vary with the Chess.com board and piece themes.
- Android with 64-bit ARM only.
- Landscape or tablet boards have not been validated yet.
- If the app marks the screen as secure, the capture comes out black and Mentor does not work.

## Important notice

Chess Mentor shows engine analysis of the game in progress. The [Chess.com fair play policy](https://www.chess.com/legal/fair-play) prohibits engine use during games. Use this project to **train against bots** and to study your own games, not in rated games against people.

## License

The app and this repository include **Stockfish**, licensed under GPLv3. For that reason, this repository's source code is available to anyone who receives the APK.

The chess pieces on the website are by [Cburnett](https://commons.wikimedia.org/wiki/Category:SVG_chess_pieces), licensed under GPL / CC BY-SA 3.0.
