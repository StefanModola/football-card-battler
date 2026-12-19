# Football Card Battler — OOP Miniproject Documentation

| Field | Value |
| :--- | :--- |
| **Project Title** | Football Card Battler |
| **Author(s)** | Modola Stefan |
| **Group** | 30424 |

---

## 1. Task Description

### 1.1 Problem Overview & Purpose
**Football Card Battler** is a standalone 1v1 turn-based tactical football card game implemented in **pure standard Java (JDK 17+, zero external libraries)** with a custom Java2D Swing graphical user interface and portable classpath CSV persistence. The player acts as a football club manager building and deploying a 20-card squad (15 unique real-world footballers across La Liga, Premier League, and Serie A, plus 5 Tactic Spells) on a 5-slot pitch to reduce the opposing player's **Goal HP from 30 to 0**.

The application was designed specifically to exercise core Object-Oriented Programming principles naturally rather than artificially:
- **Inheritance & Polymorphism:** `AbstractCard` defines shared card identity, cost, rarity, and football chemistry metadata, extended by `PlayerUnitCard` and `TacticSpellCard` with polymorphic `copy()` cloning.
- **Interfaces:** `Targetable` provides a unified combat and effect contract implemented by both `PlayerUnitCard` and `GoalTarget`, enabling spells, triggered abilities, and Manager Powers to target either units or Goals seamlessly.
- **Behavior-Rich Enums:** `Position` encapsulates Goal damage modifiers (`DEF: -1`, `MID: 0`, `FWD: +1`), `Rarity` classifies special vs. base cards, `Keyword` drives combat/trigger rules (`INTERCEPTOR`, `QUICK_COUNTER`, `ON_DEPLOY`, `ON_EXHAUST`), `EffectType` unifies all 8 card effects, and `ManagerArchetype` defines tactical manager powers.
- **Collections & Defensive Encapsulation:** `Deque<AbstractCard>` (shuffled draw pile), `List<AbstractCard>` (hand, max 7), `List<PlayerUnitCard>` (5-slot pitch), `EnumSet<Keyword>`, `Map<String, AbstractCard>` (card catalog), and `Collections.unmodifiableList(...)` / deep-copy constructors prevent external state mutation.
- **Exception Handling & Validation:** Invalid moves (insufficient Energy, blocked Goal shot while enemy `INTERCEPTOR` is active, wrong spell position filter, full pitch, null targets) raise descriptive `IllegalArgumentException` / `IllegalStateException` exceptions caught cleanly by the UI.
- **Strict Separation of Concerns (MVC-style):** Game rules live exclusively in `model/` and `engine/` with zero Swing imports, enabling both automated JUnit 4 testing and a headless/spectator Bot-vs-Bot Demo Mode.

### 1.2 Core Game Rules & Mechanics
1. **Energy Curve & Opening Hand:** Each player starts at `1 Energy` on Turn 1 and gains `+1 Max Energy` per turn up to `10`, refilling fully at turn start. Player 1 draws 3 opening cards and Player 2 draws 4, with `PlayerState.drawOpeningHand(int)` guaranteeing at least one Turn-1 playable (`cost <= 1`) footballer for both sides.
2. **Squad Chemistry (0–3 Diamonds):** Whenever units enter or leave the 5-slot pitch, `ChemistryCalculator` counts matching non-blank **Club**, **League**, and **Nationality** links against all other active teammates (same club automatically also matches league, granting +2 links). Each diamond grants **+1 Attack and +1 Max Stamina** (capped at 3). Gaining diamonds raises current Stamina by the gain; losing diamonds clamps current Stamina to the new maximum without directly subtracting HP.
3. **Combat & Keywords:**
   - Attacking an enemy unit resolves **simultaneous damage** (`effectiveAttack` vs. `effectiveAttack`). Units reaching `0 Stamina` are removed from the pitch and trigger `ON_EXHAUST` if present.
   - `INTERCEPTOR` (Taunt) forces opponents to defeat all active Interceptors before targeting other units or the Goal.
   - `QUICK_COUNTER` (Rush) allows a newly deployed unit to attack enemy units immediately on its deploy turn (Goal shots remain restricted until the next turn).
   - Direct Goal shots deal `max(1, effectiveAttack + position.getGoalDamageModifier())`, absorbed by **Keeper Shield** before reducing Goal HP.
4. **Manager Powers (2 Energy, once per turn):**
   - `TIKI_TAKA`: Grant `+1/+1` to a friendly unit on the pitch.
   - `GEGENPRESS`: Deal `1` damage to any enemy unit or the enemy Goal.
   - `CATENACCIO`: Add `+2` Keeper Shield to own Goal, or heal a friendly `DEF` unit `+2` Stamina.
5. **Stoppage Time:** Drawing from an empty deck increments `stoppageTimeCounter` (1, 2, 3...) and deals that damage to the player's own Goal (hitting Keeper Shield first).

### 1.3 User Interaction Walkthrough & Game Modes
1. **Setup Screen (`SetupFrame`):** The user enters their club/manager name, picks a 20-card starter squad and Manager (with automatic manager sync and power description), chooses an opponent squad, and selects one of four actions:
   - **How to Play:** Opens a 4-step interactive tutorial dialog explaining objectives, Chemistry, keywords, and controls.
   - **Quick Match:** Launches `MatchArenaFrame` immediately against `BotOpponent`.
   - **FUT Draft (1-of-3):** Opens `DraftFrame` for a 20-pick balanced draft (guaranteed Turn-1 starters, low/medium/high/marquee tiers, 2 random Wildcard picks, zero duplicate footballers, and an icon-only left **Chemistry Tracker** sidebar showing League emblems, Club crests, and Nation flags sorted descending by count). Upon Pick 20, the Bot auto-drafts a chemistry-aware 20-card deck and the match kicks off.
   - **Watch Demo (Bot vs Bot):** Launches `MatchArenaFrame` in spectator Demo Mode with **Pause/Resume** and **`1x / 2x / 3x` speed controls**, allowing an instructor or reviewer to watch an entire animated match automatically.
2. **Match Arena (`MatchArenaFrame`):**
   - Hover any card, Goal, or Manager Power (180ms delay) for full HTML ability/stat tooltips.
   - Click an affordable hand card to deploy/cast, click a green-glowing pitch unit to attack, or click the Manager Power button.
   - Entering any targeting state highlights **only legal targets** with a `TARGET` badge (red for attacks/damage, green for buffs/heals/shield), dims illegal pitch units, highlights legal Goals with `[TARGET]`, and supports instant cancel via **`ESC`** or the `Cancel (ESC)` button.
   - Clicking **END TURN** runs `BotOpponent` step-by-step (`1050ms` per action) with broadcast callout banners (`AnimationOverlay`), strike projectiles, and floating combat numbers.
   - When either Goal reaches `0 HP`, the styled **Full-Time Match Summary** dialog displays the winner, turns played, side-by-side statistics (Final Goal HP, Goal Damage Dealt, Units Deployed, Spells Cast, Manager Powers Used, Enemy Units Defeated, Peak Pitch Chemistry), and **Back to Main Menu** / **Inspect Board** buttons.

### 1.4 GUI Sketches (Wireframes)

#### Screen 1 — Main Setup (`SetupFrame`)
```text
+------------------------------------------------------------------------+
|                        FOOTBALL CARD BATTLER                           |
|             1v1 Tactical Football Card Battler (Pure Java)             |
+------------------------------------------------------------------------+
|  Your Club / Name:    [ Manager Stefan                             ]   |
|  Your 20-Card Squad:  [ La Liga Tiki-Taka                      v   ]   |
|  Your Manager:        [ M01 - Pep Guardiola (TIKI_TAKA)        v   ]   |
|                         2 Energy Power: Give a friendly unit +1/+1.    |
|  Bot Opponent Squad:  [ Premier League Gegenpress              v   ]   |
+------------------------------------------------------------------------+
| [How to Play]  [Watch Demo (Bot vs Bot)]  [FUT DRAFT!]  [QUICK MATCH!] |
+------------------------------------------------------------------------+
```

#### Screen 2 — FUT Draft 1-of-3 (`DraftFrame`)
```text
+------------------------------------------------------------------------------+
|                              PICK 5 / 20                                     |
|                 Wildcard Odd Pick! (1 Star vs 2 Low)                         |
|                    [======>                      ] 4 / 20 drafted            |
+---------------+------------------------------------------+-------------------+
|  CHEMISTRY    |     Click 1 of the 3 cards to draft      | Your Drafted Squad|
|  LEAGUES      |  +--------+   +--------+   +--------+    | 1. [1] Cubarsi    |
|  [LL] 3       |  | 91 OVR |   | 83 OVR |   | 81 OVR |    | 2. [1] Fran G.    |
|  [PL] 1       |  |Haaland |   |Carvajal|   | Balde  |    | 3. [2] Pedri      |
|  CLUBS        |  |  FWD   |   |  DEF   |   |  DEF   |    | 4. [2] Fermin     |
|  [FCB] 2      |  | 8 / 8  |   | 4 / 6  |   | 3 / 5  |    |                   |
|  [RM]  1      |  +--------+   +--------+   +--------+    |                   |
|  NATIONS      |                                          |                   |
|  [ES] 3       |   Squad: DEF 2 | MID 2 | FWD 0 | Spells 0|                   |
+---------------+------------------------------------------+-------------------+
```

#### Screen 3 — Live Match Arena (`MatchArenaFrame`)
```text
+------------------------------------------------------------------------------+
| Turn 4 • Manager Stefan        [Pause][Speed 1x]* [How to Play] [New Match]  |
+------------------------------------------------------+-----------------------+
| Bot (Premier League) | Hand:4 | Deck:12 | [ENEMY GOAL 26/30] | Commentary    |
+------------------------------------------------------+-----------------------+
|  [ BOT PITCH — 5 SLOTS (Mowed Grass Java2D Pitch) ]  | • Kick off!           |
|  [Card 1]  [Card 2]  [EMPTY]   [EMPTY]   [EMPTY]     | • Pedri deployed      |
|                                                      | • Bot: Saka -> Pedri  |
|  ======== [ BOT ACTION CALLOUT BANNER ] ==========   | • Goal Shot: -6       |
|                                                      |                       |
|  [ HUMAN PITCH — 5 SLOTS (Legal targets glow) ]      |                       |
|  [Pedri 2♦] [Araujo 2♦] [EMPTY] [EMPTY]  [EMPTY]     |                       |
+------------------------------------------------------+-----------------------+
| TARGETING: Click an enemy unit or ENEMY GOAL...               [Cancel (ESC)] |
| Manager Stefan | Deck:13 | [Energy Gems 4/4] [YOUR GOAL 30/30] [PWR] [END ->]|
|  YOUR HAND: [Card 1] [Card 2] [Card 3] [Card 4]                              |
+------------------------------------------------------------------------------+
```

### 1.5 Implemented Scope vs. Planned Future Extensions
- **Fully Implemented (v1.0):** Complete domain model, 54-card CSV catalog (45 unique footballers + 9 spells), 3 starter squads, 3 Managers, Squad Chemistry (0–3 Diamonds), all keywords and unified effects, Stoppage Time, heuristic Bot AI with step-by-step animations, Quick Match, FUT Draft (1-of-3) with icon-only Chemistry Tracker, Watch Demo (Bot vs. Bot) with Pause/Speed controls, Full-Time Match Stats dialog, 13 JUnit 4 unit tests, and standalone Java 17 runnable `.jar`.
- **Planned Future Enhancements (Not Implemented in v1.0):** Persistent player profile with match coin rewards, Bronze/Silver/Gold/Special Pack openings, custom deck builder UI, synthesized audio effects, and external PNG portrait pack (although `/resources/portraits/<id>.png` drop-in loading is already wired in `FootballCardComponent`).

---

## 2. Class Discovery (CRC Cards)

### `model` Package

| **Targetable (Interface)** | |
| :--- | :--- |
| **Responsibilities** | **Collaborators** |
| - Define common contract for entities that can take damage, heal, and be destroyed | - `PlayerUnitCard` |
| - Expose current HP/Stamina and display name for combat & UI | - `GoalTarget`, `MatchEngine`, `BotOpponent` |

| **AbstractCard (Abstract Class)** | |
| :--- | :--- |
| **Responsibilities** | **Collaborators** |
| - Store immutable card identity, energy cost, rarity, and Club/League/Nation metadata | - `Rarity` |
| - Enforce polymorphic `copy()` cloning for independent deck instances | - `PlayerUnitCard`, `TacticSpellCard`, `PlayerState` |

| **PlayerUnitCard** | |
| :--- | :--- |
| **Responsibilities** | **Collaborators** |
| - Represent a deployable footballer with OVR, base/bonus ATK & STA, Position, and Keywords | - `AbstractCard`, `Targetable`, `Position`, `Keyword`, `EffectType` |
| - Compute effective stats with Chemistry Diamonds (0–3) and position-modified Goal damage | - `ChemistryCalculator`, `MatchEngine` |
| - Track per-turn attack eligibility (`canAttackUnit`, `canAttackGoal`, Rush restriction) | - `PlayerState` |

| **TacticSpellCard** | |
| :--- | :--- |
| **Responsibilities** | **Collaborators** |
| - Represent a single-use tactical spell with `EffectType`, magnitude, and optional `Position` filter | - `AbstractCard`, `EffectType`, `Position` |
| - Provide deep-copy cloning for deck construction | - `MatchEngine`, `CsvDataLoader` |

| **GoalTarget** | |
| :--- | :--- |
| **Responsibilities** | **Collaborators** |
| - Track a player's Goal HP (30) and Keeper Shield | - `Targetable` |
| - Absorb incoming damage with Keeper Shield before reducing Goal HP | - `PlayerState`, `MatchEngine` |

| **ManagerCard** | |
| :--- | :--- |
| **Responsibilities** | **Collaborators** |
| - Store Manager identity, `ManagerArchetype`, power cost (2 Energy), and once-per-turn usage flag | - `ManagerArchetype` |
| - Validate power availability and reset turn state each round | - `PlayerState`, `MatchEngine` |

| **PlayerState** | |
| :--- | :--- |
| **Responsibilities** | **Collaborators** |
| - Manage shuffled 20-card deck, hand (max 7), 5-slot pitch, Goal, Manager, Energy curve, and Stoppage Time | - `GoalTarget`, `ManagerCard`, `AbstractCard`, `PlayerUnitCard`, `GameConfig` |
| - Guarantee a Turn-1 playable unit in the opening hand (`drawOpeningHand`) | - `MatchState`, `MatchEngine` |

| **MatchState** | |
| :--- | :--- |
| **Responsibilities** | **Collaborators** |
| - Hold both `PlayerState` instances, turn counter, and active player index | - `PlayerState` |
| - Switch active turns and determine match completion and winner | - `MatchEngine` |

### `engine` & `io` Packages

| **GameConfig** | |
| :--- | :--- |
| **Responsibilities** | **Collaborators** |
| - Centralize immutable game balance and rule constants (Goal HP, pitch/hand/deck limits, Energy curve) | - `PlayerState`, `ChemistryCalculator`, `DraftSession`, `CsvDataLoader`, `MatchArenaFrame` |

| **ChemistryCalculator** | |
| :--- | :--- |
| **Responsibilities** | **Collaborators** |
| - Count matching non-blank Club, League, and Nationality links between teammates on the pitch | - `PlayerUnitCard` |
| - Synchronize live Chemistry Diamonds (0–3) across all active pitch units | - `GameConfig`, `MatchEngine` |

| **MatchEngine** | |
| :--- | :--- |
| **Responsibilities** | **Collaborators** |
| - Enforce all match rules: card deployment, spell casting, unified effects, combat, Taunt, Manager Powers, turn transitions | - `MatchState`, `ChemistryCalculator`, `PlayerState`, `Targetable` |
| - Clean up exhausted units, trigger `ON_EXHAUST`, maintain combat log and per-player `MatchStats` | - `BotOpponent`, `MatchArenaFrame` |

| **BotOpponent** | |
| :--- | :--- |
| **Responsibilities** | **Collaborators** |
| - Execute AI decisions either headlessly (`playTurn`) or step-by-step (`playNextAction`) | - `MatchEngine`, `PlayerState`, `PlayerUnitCard`, `TacticSpellCard` |
| - Perform lethal spell targeting, low-HP `INTERCEPTOR` defense, safe Rush trades, and `BotAction` telemetry | - `MatchArenaFrame` |

| **DraftSession** | |
| :--- | :--- |
| **Responsibilities** | **Collaborators** |
| - Drive a balanced 20-pick 1-of-3 draft schedule with zero duplicate footballers and random Wildcard picks | - `AbstractCard`, `PlayerUnitCard`, `TacticSpellCard`, `GameConfig` |
| - Auto-draft a chemistry-aware 20-card Bot squad (`autoDraftBotDeck`) | - `DraftFrame` |

| **CsvDataLoader** | |
| :--- | :--- |
| **Responsibilities** | **Collaborators** |
| - Parse `managers.csv`, `cards.csv`, and `starter_decks.csv` portably from classpath via `getResourceAsStream` | - `ManagerCard`, `PlayerUnitCard`, `TacticSpellCard`, `GameConfig` |
| - Validate deck size (20) and copy limits (no duplicate footballers) | - `SetupFrame` |

### `ui` Package

| **SetupFrame** | |
| :--- | :--- |
| **Responsibilities** | **Collaborators** |
| - Application entry point (`main`), squad/manager selection, and 4-step interactive tutorial dialog | - `CsvDataLoader`, `DraftFrame`, `MatchArenaFrame` |
| - Launch Quick Match, FUT Draft (1-of-3), or Watch Demo (Bot vs Bot) | - `PlayerState`, `ManagerCard` |

| **DraftFrame** | |
| :--- | :--- |
| **Responsibilities** | **Collaborators** |
| - Present 3 clickable `FootballCardComponent` choices per pick and track the 20-card roster | - `DraftSession`, `FootballCardComponent` |
| - Render the icon-only left Chemistry Tracker (Leagues, Clubs, Nations sorted descending by count) | - `MatchArenaFrame` |

| **MatchArenaFrame** | |
| :--- | :--- |
| **Responsibilities** | **Collaborators** |
| - Render the live stadium arena, Goal banners, Energy Crystal Bar, hand, pitch, and commentary log | - `MatchEngine`, `BotOpponent`, `PitchPanel`, `FootballCardComponent`, `AnimationOverlay` |
| - Highlight legal targets, animate step-by-step Bot turns & Demo Mode (Pause/Speed), and show Full-Time Match Stats | - `SetupFrame` |

| **FootballCardComponent / PitchPanel / AnimationOverlay** | |
| :--- | :--- |
| **Responsibilities** | **Collaborators** |
| - Paint EA FC shield cards, portraits, flags, club/league emblems, Chemistry Diamonds, and hover tooltips | - `AbstractCard`, `PlayerUnitCard`, `TacticSpellCard` |
| - Paint mowed stadium grass (`PitchPanel`) and 60fps projectiles, burst rings, floating damage, and callout banners (`AnimationOverlay`) | - `MatchArenaFrame`, `DraftFrame` |

---

## 3. Class & Object Diagrams

Standalone source and rendered files are saved in `docs/`:
- [class_diagram.puml](file:///C:/UTCN/OOP/Project/Project/docs/class_diagram.puml) (PlantUML)
- [class_diagram.mmd](file:///C:/UTCN/OOP/Project/Project/docs/class_diagram.mmd) (Mermaid)
- [class_diagram_overview.png](file:///C:/UTCN/OOP/Project/Project/docs/class_diagram_overview.png)
- [class_diagram_details.png](file:///C:/UTCN/OOP/Project/Project/docs/class_diagram_details.png)
- [object_diagram.png](file:///C:/UTCN/OOP/Project/Project/docs/object_diagram.png)

![High-Level UML Class Diagram](class_diagram_overview.png)
![Detailed UML Class Specifications](class_diagram_details.png)
![Runtime Object Diagram](object_diagram.png)

---

## 4. Algorithms / Pseudocode

### 4.1 `ChemistryCalculator.updatePitchChemistry(pitch)`
```text
ALGORITHM updatePitchChemistry(pitch):
    IF pitch == null THEN THROW IllegalArgumentException
    FOR EACH unit IN pitch DO
        links <- 0
        FOR EACH teammate IN pitch DO
            IF teammate != null AND teammate != unit THEN
                IF unit.nationality is not blank AND equalsIgnoreCase(teammate.nationality) THEN links <- links + 1
                IF unit.league is not blank AND equalsIgnoreCase(teammate.league) THEN links <- links + 1
                IF unit.club is not blank AND equalsIgnoreCase(teammate.club) THEN links <- links + 1
            END IF
        END FOR
        newDiamonds <- MIN(links, MAX_CHEMISTRY_DIAMONDS)   // capped at 3
        oldDiamonds <- unit.chemistryDiamonds
        unit.chemistryDiamonds <- newDiamonds
        IF newDiamonds > oldDiamonds THEN
            unit.currentStamina <- unit.currentStamina + (newDiamonds - oldDiamonds)
        ELSE
            unit.currentStamina <- MIN(unit.currentStamina, unit.getEffectiveMaxStamina())
        END IF
    END FOR
```

### 4.2 `PlayerState.drawOpeningHand(count)` (Guaranteed Turn-1 Playable Unit)
```text
ALGORITHM drawOpeningHand(count):
    guaranteed <- find first card in deck WHERE (card is PlayerUnitCard AND card.energyCost <= START_ENERGY)
    IF guaranteed != null THEN
        remove guaranteed from deck
        add guaranteed to hand
        remaining <- count - 1
    ELSE
        remaining <- count
    END IF
    REPEAT remaining TIMES:
        drawCard()
    END REPEAT
```

### 4.3 `MatchEngine.playUnitCard(card, optionalTarget)`
```text
ALGORITHM playUnitCard(card, optionalTarget):
    VALIDATE match not over, card in active.hand, active.currentEnergy >= card.energyCost, active.pitch.size < 5
    IF card has ON_DEPLOY THEN validateEffectTarget(card.effectType, optionalTarget)
    remove card from active.hand
    active.spendEnergy(card.energyCost)
    add card to active.pitch
    increment stats[active].unitsDeployed
    chemistryCalculator.updatePitchChemistry(active.pitch)
    update stats[active].peakChemistryDiamonds
    IF card has ON_DEPLOY THEN
        resolveEffect(active, inactive, card.effectType, card.effectValue, optionalTarget)
        IF card.effectType == DAMAGE THEN
            cleanupExhaustedUnits(active, inactive)
            cleanupExhaustedUnits(inactive, active)
        END IF
    END IF
    log(card.name + " deployed")
```

### 4.4 `MatchEngine.attackUnit(attacker, defender)` & `cleanupExhaustedUnits(owner, opponent)`
```text
ALGORITHM attackUnit(attacker, defender):
    VALIDATE match not over, attacker in active.pitch, defender in inactive.pitch, attacker.canAttackUnit()
    IF inactive.hasInterceptorOnPitch() AND NOT defender.hasKeyword(INTERCEPTOR) THEN
        THROW IllegalArgumentException("Must attack INTERCEPTOR first")
    END IF
    atkDmg <- attacker.getEffectiveAttack()
    defDmg <- defender.getEffectiveAttack()
    defender.takeDamage(atkDmg)
    attacker.takeDamage(defDmg)
    attacker.markAttacked()
    cleanupExhaustedUnits(active, inactive)
    cleanupExhaustedUnits(inactive, active)

ALGORITHM cleanupExhaustedUnits(owner, opponent):
    FOR EACH unit IN copyOf(owner.pitch) DO
        IF unit.isDestroyed() THEN
            remove unit from owner.pitch
            increment stats[opponent].enemyUnitsDefeated
            chemistryCalculator.updatePitchChemistry(owner.pitch)
            IF unit has ON_EXHAUST AND unit.effectType != NONE THEN
                target <- (unit.effectType == DAMAGE) ? opponent.goal : null
                resolveEffect(owner, opponent, unit.effectType, unit.effectValue, target)
            END IF
        END IF
    END FOR
```

### 4.5 `MatchEngine.endTurn()` (Energy Refill & Stoppage Time)
```text
ALGORITHM endTurn():
    IF isMatchOver() THEN THROW IllegalStateException
    matchState.switchActivePlayer()
    active <- matchState.getActivePlayer()
    active.startNewTurn()               // maxEnergy = MIN(maxEnergy + 1, 10), currentEnergy = maxEnergy, reset units & manager
    drawn <- active.drawCard()
    IF drawn == null THEN               // empty deck -> Stoppage Time
        active.stoppageTimeCounter <- active.stoppageTimeCounter + 1
        active.goal.takeDamage(active.stoppageTimeCounter)   // hits Keeper Shield first
    END IF
    IF isMatchOver() THEN log(winner + " won!")
```

### 4.6 `BotOpponent.playNextAction(engine)`
```text
ALGORITHM playNextAction(engine):
    IF engine.isMatchOver() THEN RETURN false
    // 1. Play best affordable card (prioritize INTERCEPTOR when Goal HP+Shield <= 10; lethal spell targeting for DAMAGE)
    IF playOneCard(engine) THEN record BotAction; RETURN true
    // 2. Use Manager Power if affordable and beneficial
    IF tryUseManagerPower(engine) THEN record BotAction; RETURN true
    // 3. Perform one smart attack (Lethal Goal check -> Interceptor clear -> Favorable trade -> Goal shot -> Safe Rush chip)
    IF performOneAttack(engine) THEN record BotAction; RETURN true
    // 4. End turn
    record END_TURN BotAction
    engine.endTurn()
    RETURN false
```

### 4.7 `DraftSession.generateNextChoices()` & `autoDraftBotDeck(catalog)`
```text
ALGORITHM generateNextChoices():
    tier <- schedule[draftedDeck.size]   // 2 Turn-1, 2 Low, 2 Wildcard, 4 Medium, 3 High, 2 Marquee, 4 Base Spell, 1 Special Spell
    sample 3 unique cards matching tier filter excluding already-drafted unit IDs (and respecting spell copy caps)
    IF tier == WILDCARD_ODD_PICK THEN
        combine 1 star (special or OVR >= 87) + 2 low-rated (non-special, OVR <= 83) and shuffle
    END IF
    IF fewer than 3 cards found THEN pad from remaining eligible pool

ALGORITHM autoDraftBotDeck(catalog):
    create DraftSession(catalog)
    WHILE NOT session.isComplete() DO
        pick choice maximizing (OVR + 5*clubMatches + 3*leagueMatches + 2*nationMatches)
    END WHILE
    RETURN session.getDraftedDeck()
```
