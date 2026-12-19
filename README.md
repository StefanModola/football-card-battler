# Football Card Battler

A 1v1 turn-based tactical football card battler built in **pure Java 17** and **Java Swing / Java2D** with **zero external runtime dependencies**. Players assemble and deploy a 20-card football squad on a 5-slot pitch, leverage live Club/League/Nationality Squad Chemistry, activate Manager Powers, and compete against a heuristic Bot AI across Quick Match, FUT Draft (1-of-3), and an automated Bot-vs-Bot Demo Mode.

---

## Implemented Gameplay Mechanics

### Game Modes
- **Quick Match:** Select from 3 pre-built 20-card squads (*La Liga Tiki-Taka*, *Premier League Gegenpress*, *Serie A Catenaccio*) and pair them with any of the 3 Managers.
- **FUT Draft (1-of-3):** Draft a balanced 20-card squad pick-by-pick (15 unique footballers + 5 tactic spells) using a tiered schedule (guaranteed Turn-1 starters, low/medium/high/marquee tiers, and 2 random Wildcard picks), complete with an icon-only **Chemistry Tracker** sidebar (League emblems, Club crests, and Nation flags sorted descending by count) and a chemistry-aware Bot auto-drafter.
- **Watch Demo (Bot vs. Bot):** One-click spectator mode with **Pause/Resume** and **`1x / 2x / 3x` speed controls** so reviewers can watch a full animated match play out automatically.

### Core Rules & Systems
- **5-Slot Pitch & Goal Target:** Reduce the opponent's **Goal HP from 30 to 0**. Incoming Goal damage hits **Keeper Shield** before reducing Goal HP.
- **Energy Curve & Opening Hand:** Energy starts at `1` on Turn 1 and scales `+1` per turn up to `10` (refilled each turn). Player 1 draws 3 opening cards and Player 2 draws 4 (max hand size 7), with `PlayerState.drawOpeningHand(...)` guaranteeing at least one `1`-Energy footballer for both players.
- **Live Squad Chemistry (0–3 Diamonds):** `ChemistryCalculator` dynamically recalculates matching non-blank **Club**, **League**, and **Nationality** links across active teammates on the pitch (matching Club also matches League for `+2` links). Each diamond grants `+1 Attack / +1 Max Stamina` (capped at `3`). Gaining diamonds raises current Stamina; losing diamonds clamps current Stamina without directly subtracting HP.
- **Card Rarity Tiers & Catalog (`54` Cards):** `45` unique footballers (`U01`–`U45`, OVR `75`–`91`, zero duplicate footballers allowed per deck) + `9` Tactic Spells (`S01`–`S09`), categorized across 4 rarities (`BASE`, `FANS_FAVOURITE`, `TOP_MASTER`, `ICON`).
- **Positions & Combat Keywords:**
  - `Position`: `DEF` (`-1` Goal damage), `MID` (`0`), `FWD` (`+1` Goal damage), minimum `1` Goal damage.
  - `Keyword`: `INTERCEPTOR` (Taunt — must be defeated before targeting other units or the Goal), `QUICK_COUNTER` (Rush — attacks enemy units immediately on deploy turn, Goal unlocked next turn), `ON_DEPLOY`, and `ON_EXHAUST`.
  - Unified `EffectType` system shared across Tactic Spells and triggered abilities (`DAMAGE`, `HEAL_STAMINA`, `BUFF_ATTACK`, `BUFF_STAMINA`, `BUFF_BOTH`, `GAIN_SHIELD`, `DRAW_CARD`).
- **Manager Archetypes (`2` Energy, once per turn):**
  - `TIKI_TAKA` — Grant `+1/+1` to a friendly pitch unit.
  - `GEGENPRESS` — Deal `1` damage to any enemy unit or the enemy Goal.
  - `CATENACCIO` — Add `+2` Keeper Shield to own Goal, or heal a friendly `DEF` unit `+2` Stamina.
- **Stoppage Time:** Drawing from an empty deck deals escalating damage (`1, 2, 3...`) to the player's own Goal (absorbed by Keeper Shield first).
- **Heuristic Bot AI & Arena UX:** `BotOpponent` executes step-by-step animated turns (`playNextAction`) with lethal `DAMAGE` spell targeting, low-HP `INTERCEPTOR` defense, safe `QUICK_COUNTER` trades, and broadcast callout banners. Legal targets glow with `[TARGET]` badges (respecting Taunt, Rush, and spell position filters), non-targets dim, `ESC` cancels targeting, and matches end on a styled **Full-Time Match Summary & Stats** screen.

---

## Architecture & OOP Design

The codebase (`25` production `.java` files + `3` JUnit 4 test classes) enforces strict separation between domain rules and Swing rendering — `model/` and `engine/` have zero UI imports, allowing headless Bot simulations and unit tests to run directly against the engine.

```mermaid
flowchart LR
    UI["ui/ (Swing & Java2D Views)"] --> ENGINE["engine/ (MatchEngine, BotOpponent, DraftSession, ChemistryCalculator)"]
    UI --> IO["io/ (CsvDataLoader)"]
    ENGINE --> MODEL["model/ (AbstractCard, PlayerUnitCard, TacticSpellCard, ManagerCard, Targetable, PlayerState, MatchState)"]
    IO --> MODEL
    IO --> RES["resources/ (cards.csv, managers.csv, starter_decks.csv)"]
    TEST["test/ (JUnit 4 Suite)"] --> ENGINE
    TEST --> IO
```

| Package | Key Classes & Responsibilities |
| :--- | :--- |
| `model/` | `Targetable` interface (`PlayerUnitCard`, `GoalTarget`); `AbstractCard` hierarchy with deep-copy `copy()` cloning (`PlayerUnitCard`, `TacticSpellCard`); `ManagerCard`, `PlayerState`, `MatchState`; behavior-rich enums (`Position`, `Rarity`, `Keyword`, `EffectType`, `ManagerArchetype`). |
| `engine/` | `MatchEngine` (full rule enforcement, combat resolution, exhaustion cleanup, per-player `MatchStats`), `ChemistryCalculator`, `BotOpponent` (headless & step-by-step AI with `BotAction` telemetry), `DraftSession` (20-pick 1-of-3 generator & Bot auto-draft), `GameConfig` constants. |
| `io/` | `CsvDataLoader` — portable classpath CSV loading via `getResourceAsStream` with deck size and duplicate-footballer validation. |
| `ui/` | `SetupFrame` (entry point & 4-step tutorial), `DraftFrame` (1-of-3 draft & icon-only Chemistry sidebar), `MatchArenaFrame` (live pitch, targeting UX, Demo Mode controls, Full-Time stats), `FootballCardComponent` (Java2D EA FC shield cards, procedural portraits + optional `/resources/portraits/<id>.png` support), `PitchPanel`, `AnimationOverlay` (60fps GlassPane effects). |
| `test/` | JUnit 4 test suite (`13` tests): `ChemistryCalculatorTest`, `MatchEngineTest`, `DraftSessionTest`. |

Additional UML architecture artifacts (PlantUML, Mermaid, overview/detailed class diagrams, and runtime object diagram) are available in [`docs/`](docs/).

---

## Tech Stack

- **Language:** Java 17+ (pure JDK standard library — zero third-party runtime dependencies)
- **GUI & Rendering:** Java Swing & custom Java2D (`Graphics2D`)
- **Data Persistence:** Portable classpath CSV (`resources/cards.csv`, `resources/managers.csv`, `resources/starter_decks.csv`)
- **Testing:** JUnit 4 (`4.13.2` + `hamcrest-core 1.3`)

---

## Build, Run & Test

### Prerequisites
- **JDK 17+** (`java -version` and `javac -version`)

### 1. Download & Run Pre-Built JAR (Fastest)
Download `football-card-battler.jar` from the [GitHub Releases](../../releases) page and run:
```bash
java -jar football-card-battler.jar
```

### 2. Compile & Run from Source

**macOS / Linux:**
```bash
javac --release 17 -encoding UTF-8 -d out model/*.java engine/*.java io/*.java ui/*.java
cp -r resources out/
java -cp out ui.SetupFrame
```

**Windows (PowerShell):**
```powershell
javac --release 17 -encoding UTF-8 -d out (Get-ChildItem model, engine, io, ui -Filter *.java | ForEach-Object FullName)
Copy-Item -Recurse -Force resources out\resources
java -cp out ui.SetupFrame
```

### 3. Build a Standalone Runnable JAR
```bash
jar --create --file football-card-battler.jar --main-class ui.SetupFrame -C out .
java -jar football-card-battler.jar
```

### 4. Run the JUnit 4 Unit Tests (`13` Tests)
With `junit-4.13.2.jar` and `hamcrest-core-1.3.jar` on your classpath (or directly inside IntelliJ IDEA / BlueJ):

**macOS / Linux:**
```bash
javac --release 17 -encoding UTF-8 -cp "out:junit-4.13.2.jar:hamcrest-core-1.3.jar" -d out_test test/*.java
java -cp "out:out_test:junit-4.13.2.jar:hamcrest-core-1.3.jar" org.junit.runner.JUnitCore \
  test.ChemistryCalculatorTest test.MatchEngineTest test.DraftSessionTest
```

**Windows (PowerShell):**
```powershell
$junit = "$env:USERPROFILE\.m2\repository\junit\junit\4.13.2\junit-4.13.2.jar"
$hamcrest = "$env:USERPROFILE\.m2\repository\org\hamcrest\hamcrest-core\1.3\hamcrest-core-1.3.jar"
javac --release 17 -encoding UTF-8 -cp "out;$junit;$hamcrest" -d out_test test\*.java
java -cp "out;out_test;$junit;$hamcrest" org.junit.runner.JUnitCore `
  test.ChemistryCalculatorTest test.MatchEngineTest test.DraftSessionTest
```

---

## Screenshots & Gameplay Preview

> *Add screenshots or GIFs below after capturing them from the running app (e.g., inside `docs/screenshots/`):*
> - `![Match Setup Screen](docs/screenshots/setup.png)` — Quick Match, FUT Draft, and Watch Demo launcher
> - `![FUT Draft 1-of-3](docs/screenshots/draft.png)` — 1-of-3 card selection with live icon-only Chemistry Tracker
> - `![Match Arena](docs/screenshots/arena.png)` — Live 5-slot stadium pitch, Chemistry Diamonds, and targeting highlights
> - `![Full-Time Stats](docs/screenshots/full_time.png)` — Post-match summary & statistics dialog
