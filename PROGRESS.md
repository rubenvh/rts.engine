# Progress log

Game vision lives in `DESIGN.md` (14000 BC hunter/gatherer clan on the Great Plains).
Design session (2026-11-18) fleshed it out: shared-clan local co-op (parent + 8yo daughter),
soft tone (no deaths — scared/exhausted/recovered), seasons as heartbeat, individuals who
reproduce, tech tree as the painted cave wall, poetic scenarios layered on a sandbox.
Co-op input decided: mouse+keyboard (P1) + gamepad (P2), one shared screen, two colored
cursors; core stays player-agnostic (N command producers, one queue).
Trails added: emergent desire paths from movement wear + deliberate craftsman paths;
unused trails decay back to grass each tick ("the land remembers").
Cave home-building added: functional/cozy/beautiful improvements; coziness drives
recovery, winter survival and baby survival; possible cave interior view.
Persons, not units: names, decoration/dress-up (craftsman adornments), aging stages,
personality as a fold over each person's experienced events, bonds from shared experiences.
MVP milestone = roadmap items 2–4 (tick, terrain, read-only Quil window); a "Someday"
list in DESIGN.md parks scope (meaning of losing, cave interior view, first dog).
Art direction: 2D pixel art, cozy warm palette, fire must feel warm, visible seasons/weather.
World generation: seeded, realistic geography (height → rivers → biomes), roadmap item 6;
MVP item 3 stays a hand-placed test map.
DESIGN.md now holds the design-driven roadmap; follow it for next steps.

## Current step
Step 57 in progress (design agreed 2026-12-26): seasonal regrowth, continuous, no clock.
- Regrowth is a *rate*: a per-season table of fractions of `:max` per tick (so changing
  `:max` needs no retuning). Spring > 0, summer faster, autumn 0 (halts), winter < 0:
  the forest "dies" back linearly, quickly, and reaches exactly 0 (floor 0, cap `:max`).
  This replaces the single `:regrow-ticks` idea; winter having no food is now a *result*.
- Deposits are fractional; `tile-info-text` rounds; `fruit-count` already copes (`ceil`).
- Regrowth is an *event* caused by `:tick` (not per-tile-per-tick spam if avoidable: consider
  one `:deposits-regrown` event carrying `{pos amount}`), emitted only for tiles that change.
- Foragers take whole units only: `(min yield (floor deposit))`, so the clan's food stays
  an integer. Existing `yields` table stays for now.
- Step order: 57a pure `regrowth/regrown` (amount capacity season -> amount; tests written,
  stub in place); 57b `:tick` emits regrowth, `evolve` applies it (exact event-list
  assertions in `commands_test.clj` will change); 57c whole-unit gathering + rounded text.
- Step 58 (later): replace `yields` by proportional extraction (the more food, the more a
  forager takes; roughly 0.5/1/0.5/0 per tick over a year for one forager on one tile) so
  foragers prefer fatter tiles and move around when sharing a tile. Open: how to carry
  fractional extraction while keeping the clan's food whole.
Decision (2026-12-27): stay with floats (no fixed-point ints / ratios) until a float bug shows up.
Wanted: a forager can clear a tile completely; later maybe forest -> grass (`:terrain-changed`).
Next (tomorrow): depletion reaction for foragers, designed by the learner first: what should a forager
consider when looking for a better tile? Facts in (state/events), commands out (`:move-unit`), kept
outside `decide` like an AI player. Finding (2026-12-29): the economy is not the only blocker;
foragers never move (forager 1 spawns on a tile without terrain/deposits, forager 2 on a 0.5 forest
tile), while the 263 forest tiles hold ~13100 food by tick 200 and winter wipes it by tick 400.
Retune (starting stock, `initial-fill`, `growth-rates`) only after foragers move.
Seed in `regrown` raised to 0.1; the snap branch now uses `(- capacity amount)` as delta.
Then: per-tile "empty for N ticks" counter in state
(`decide` emits `:terrain-changed` forest -> grass), a depletion reaction for foragers (facts in,
commands out, like an AI player), step 58 proportional extraction.
Step 58a complete: `regrown` is logistic for positive rates, `delta = 4r * a * (1 - a/capacity)`
with `a = (max amount 0.01)` as the seed (so an empty tile recovers slowly), linear for negative
rates (winter still reaches exactly 0), zero for autumn. Above 99% of capacity growth snaps to
capacity, so nearly full tiles stop raising events (growth only: autumn and winter don't snap).
Peak speed `4r * K/4 = r*K` keeps the meaning of the rates table. Tests pin the *shape*
(slow at both ends, fastest in the middle), not numbers. 100 tests / 254 assertions pass.
Design (2026-12-29): forest recovers slowly from near-empty, and after N ticks empty/low becomes
grass (counter per position in state, decided in `decide`); foragers reacting to depletion is a
separate function (events in, commands out) rather than logic inside `decide`.
Step 57c complete (design settled 2026-12-27): food is fractional everywhere. A forager clears a
tile completely (`(min yield deposit)`), the clan's stock may be fractional, and a meal larger
than the stock eats it all (`max 0`); a later `:malnourished` event can make the shortfall
matter for health. So no flooring: only display changed. `render/format-number` (nil -> "0",
whole -> no decimals, else one decimal via `Math/round`, locale-free; `format "%.1f"` gave
"0,5" under a comma locale) is used by `status-text` and `deposit-text`.
Observed in the game: a forager on a 0.5 tile stays at 0.5 (regrows 0.5, gathers 0.5 per tick).
Wanted later: forest -> grass (`:terrain-changed`) when a tile is overharvested.
95 tests / 239 assertions pass.
Step 57b-4 complete: `decide`'s `:tick` adds `(into regrown)` (`regrowth-events`) between
movements and gathered; `world/initial-fill` (0.01) makes new worlds start almost empty in
spring (named `def`, tests use `(* initial-fill 50)`). Gather-focused tests ignore regrowth with
a `without-regrowth` helper instead of exact event lists. 94 tests / 235 assertions pass.
Step 57b-3 complete: `regrowth/regrowth-events` (pure, state -> `[]` or one
`:deposits-regrown`). `tile-changes` returns `{pos {kind delta}}` or `nil` (merges all kinds
of a tile, built with `for` + `:when` + `into {}`); `regrowth-events` collects with
`(into {} (keep ...))`; missing `:time` defaults to tick 0 via `(get-in state [:time :tick] 0)`.
Lessons: `keep` = map + drop nil; give a function one return shape so results compose;
`map` over a map-entry walks its elements, destructure first; `(into {} pair)` treats the
pair's elements as entries. `:max` renamed to `:capacity` everywhere (deposit data).
93 tests / 233 assertions pass.
Step 57b-2 complete: `growth-rates` has a kind level (`{:food {...}}`); `regrown` is
`(regrown kind amount capacity season)` with `(get-in growth-rates [kind season] 0)`, so a
kind without rates (e.g. stone) neither grows nor withers (0 = identity for addition).
`:regrow-ticks` removed from the terrain table. Step 57b-1 complete: `evolve` applies
`:deposits-regrown` with `(update :deposits (partial merge-with (partial merge-with +) changes))`.
86 tests / 223 assertions pass.
Design (2026-12-26): `:deposits-regrown` carries *deltas* `{:changes {pos {kind delta}}}`
(deltas compose with `:food-gathered` computed from the same pre-tick state; absolute
amounts would overwrite it). `evolve`: nested `merge-with` adding numbers. `decide` loops
over `(terrain-deposits t)` kinds, not the keys of `:deposits` (exhausted tiles have no
entry), emits only changed tiles (filter with `==`, not `=`; `(= 50 50.0)` is false).
57b-2: kind level in `growth-rates` and a `kind` argument for `regrown`; `:regrow-ticks`
in the terrain table is obsolete.
Deposit kinds, deferred until a second kind exists: rename `:food` -> `:fruit` (plus
`:nuts`, `:mushrooms`, `:wood`, `:fish`, grain...), food becomes a derived category (the
status bar sums food kinds; the clan stock is per kind), diversity of food kinds affects
population health; touches `gather`, `evolve`, consumption, status bar. Do it as the step
that introduces the second kind, after step 58. World generation (roadmap 6) decides which
tiles carry which deposits and moves `:max` from per-terrain to per-tile deposit data.

Step 57a complete: pure `regrowth/regrown` (amount capacity season -> amount) with a
`growth-rates` table of fractions of capacity per tick: `{:spring 0.01 :summer 0.03
:autumn 0.0 :winter -0.1}`, clamped to `[0, capacity]` via `-> ... (min capacity) (max 0)`.
Tuned by simulation (full tile, one forager, capacity 50): empties in 99 ticks in spring,
97 in summer, 50 in autumn (no regrowth), winter withers it in 10; regrows 0->full in
100 ticks (spring) / 34 (summer). Retune after step 58 (proportional extraction).
Tests pin only relations (`regrowth_test.clj`); runner lists test namespaces by hand.
84 tests / 218 assertions pass.

Step 56c complete: `render/draw-fruit` draws `(take (fruit-count amount capacity)
(fruit-slots tile))` as small red ellipses at `tile->pixel` + offset, called per tile from
`draw-world`. Verified by eye: forest tiles show dots, empty tiles none. Test for
`fruit-count` made resilient (range check instead of re-deriving `max-fruit / 2`).
82 tests / 210 assertions pass.

Step 56b complete: pure `render/fruit-slots` builds a fixed layout of `max-fruit` pixel
offsets `[dx dy]` per tile: a `java.util.Random` seeded with `(hash position)`, kept local,
so the layout is deterministic and replayable (`->>` with `repeatedly`, `partition 2`,
`mapv vec`). 82 tests / 210 assertions pass.
Next: 56c draw a `take` of `fruit-count` slots as coloured dots on forest tiles in
`draw-world` (dots vanish one by one, no rearranging). Maybe keep dots off the tile edge.

Step 56a complete: pure `render/fruit-count` (`max-fruit` 20) turns a deposit ratio into a
whole number of dots: `(-> (/ amount capacity) (* max-fruit) double Math/ceil int)`.
`ceil` means any stock shows at least one dot (pinned by a `(fruit-count 1 50)` => 1 test).
81 tests / 206 assertions pass.
Next: 56b a fixed ordered slot list of dot offsets per tile position, draw a `take` of
`fruit-count` slots on forest tiles (dots vanish one by one, no rearranging).

Step 55 complete: `:mouse-moved on-hover` wired; pure `hover-text` (nil until the mouse
has moved) feeds `draw-bar`, which draws it right-aligned using `q/text-width`
(guarded with `when`, since `text-width` of nil fails at startup). `draw-bar` computes
`row`/`col1`/`col2` in a `let`. 80 tests / 202 assertions pass.
Next: 56 fruit continuum — forest tiles show more fruit dots the fuller the deposit.

Step 54 complete: pure `render/tile-info-text` turns `state/tile-info` output into
"forest (37/50 food)" / "grass" using `name`, `string/join` and a `for` over the
deposits map (open to new kinds), with a small `deposit-text` helper. 79 tests / 199
assertions pass.
Next: 55 wire `:mouse-moved` to `on-hover` and draw the text right-aligned in the status bar.

Step 53 complete: pure `render/on-hover` stores the hovered *position* in
`[:ui :hovered]` (state holds facts; text is derived at render time). Off-map moves
leave the last hovered tile; the bounds check uses `in-bounds?` with the grid's
width/height, applied with `cond->`. Not yet wired to Quil's `:mouse-moved`
(do that next, with the text formatter). 78 tests / 196 assertions pass.
Next: 54 pure tile-info text formatter + wire `:mouse-moved`; 55 draw it in the status bar.

Step 52 complete: state-level query `state/tile-info` returns `{:terrain t :deposits
{kind {:amount n :max m}}}` for a position, `nil` outside the map. Kinds come from the
terrain table (`terrain-deposits`), amounts from the `:deposits` layer with default 0, so
an exhausted forest still reports its max. Also added unit tests for `fill-deposits` and
`terrain-deposits`. All 77 tests / 193 assertions pass.
Design agreed for the hover info (steps below): hovering a tile shows its info in the
status bar, right-aligned; selection stays units-only. Store the hovered *position* in
`[:ui :hovered]` (pure `on-hover` for `:mouse-moved`), format text in the render adapter
(`tile-info` → e.g. "forest (37/50 food)", "grass"), nothing outside the map.
Planned: 53 `on-hover` + `[:ui :hovered]`; 54 pure tile-info text formatter; 55 draw it
right-aligned in the status bar; 56 fruit continuum — a forest tile shows more coloured
fruit dots the fuller its deposit (stock / `:max`), none (plain green) when empty. Use
a fixed ordered slot list per tile position and draw a prefix of it, so dots vanish one
by one instead of rearranging (Voronoi would rearrange them; parked for world generation).
Then regeneration using `:regrow-ticks`; foragers move on to the richest adjacent tile.
Open question: regeneration clock — a missing/zero entry carries no start time, so
either store exhaustion explicitly (e.g. an exhausted-at tick) or derive it from events.

Step 51 complete: gathering respects tile stock. `economy/gather` folds the
foragers with `reduce`, carrying the remaining deposits forward so foragers sharing
a tile cannot take more than it holds; amounts are clamped with `min`, empty tiles
emit no event, and events carry `:position`. A tile with no `:deposits` entry means
nothing to gather. The unused `:forage` command and its tests were removed (one
gather path). Terrain capacity is data: `terrain/properties` `:forest :deposits
{:food {:max 50 :regrow-ticks 1000}}`; `world/fill-deposits` builds the sparse
`:deposits` layer from it (empty entries filtered out) for `initial-state` and
`maze-state`. All 70 tests / 175 assertions pass.
Next: step 52 fruit continuum — a forest tile shows more coloured fruit dots the
fuller its deposit (stock / `:max`), none (plain green) when empty; no separate
exhausted colour. Think about: where the ratio is computed (pure domain/adapter fn,
testable without Quil), a deterministic dot layout derived from the tile position
(no randomness while drawing), fruit count as a function of the ratio. Then 53
regeneration using `:regrow-ticks`; 54 foragers move on to the richest adjacent tile.
Open question: regeneration clock — a missing/zero entry carries no start time, so
either store exhaustion explicitly (e.g. an exhausted-at tick) or derive it from events.

Step 50 complete: `:food-gathered` events may carry a `:position`; `evolve` then
also lowers `[:deposits pos :food]` (tile stock) via `cond->` inside `->`, with
`{:keys [position amount]}` destructuring. All 70 tests / 174 assertions pass.
Design agreed (food-regeneration feature, see steps below):
- Land holds `:deposits {[x y] {:food n}}` (kind-keyed, so wood/stone/clay join later);
  `:resources` stays the clan stockpile. Initial stock is map data (future editor can
  configure low-resource maps), not a hidden default in `parse-map`.
- `decide` guards, `evolve` believes: events are truthful facts, so `decide` must
  clamp a gather to what the tile holds (no zero-amount event for an empty tile).
- Per-kind max stock and regeneration duration go in a properties table (data).
Planned steps: 51 `decide` clamps gathers to tile stock and emits `:position`;
52 exhausted tiles + different colour; 53 regeneration (configurable duration);
54 foragers move on to the richest adjacent non-exhausted tile; 55 draw food dots by amount.
Open question: regeneration clock — fold over recorded `:time-passed`, or its own event?

Rejected-move drawing complete: `draw-rejected-move` draws a red outline at the
tile center, fading its alpha by blending `[255 0 0 0]` to `[255 0 0 255]` over
`rejected-move-frames` (20, a named constant shared with `handle-move-error`).
`draw-world` draws it when `[:ui :rejected-move]` is set. Tests reference the
constant instead of a literal. All 69 tests / 173 assertions pass.
Open follow-up: the `fade` helper may be inlined or renamed.

Feedback timer complete: `advance-frame` decrements the UI rejection's
`:frames-remaining` on every frame, paused or running, and removes
`:rejected-move` when it reaches zero. Paused frames still leave game state and
`:frames-since-tick` unchanged. All 68 tests / 168 assertions pass.
The fading circle is a later step.

Feedback step complete: rejected right-click moves store
`{:tile [x y] :frames-remaining 30}` at `[:ui :rejected-move]`, without changing
the game state. `handle-move-error` uses the requested tile already known to the
adapter; application errors need no UI-specific data. All 67 tests pass.
Open follow-up: draw a red circle fading over 30 frames, including while paused.

An alternative `maze-state` in `rts.domain.world` provides a 63-by-24 map for
pathfinding experiments. Its unit starts at `[1 1]`; `[7 7]` is reachable only
via a route of more than 200 positions. The sketch still uses `initial-state`.
Rendering now shares displayed-position calculation between drawing and hit
testing, with separate helpers for pixel selection and path drawing. Unit
fixtures include IDs, matching spawned and initial units.

Step 48 complete: left-click hit-tests each unit's displayed rectangular bounds,
using the unit map key for selection. Tests cover selection mid-animation,
clicking beyond its bounds, stationary selection, and deselection.
All 65 tests / 152 assertions pass. Open question: selection priority when
animated units overlap.

Step 47 complete: `draw-unit` uses `display-position` for the unit, its selection
outline and the start of its path. Progress is `:frames-since-tick` divided by 30.
All 64 tests / 150 assertions pass. Selection hit-testing remains a later step.

Step 46 complete: pure `(advance-frame app-state)` advances `:frames-since-tick`
while unpaused, resets it at 30 and invokes `tick-game`; paused frames keep the
state unchanged. The sketch initializes the counter and uses `advance-frame`
as its update handler. All 63 tests / 149 assertions pass. Animation drawing
and selection integration remain.

Step 45 complete: `unit-animations` compares old and new unit positions, collecting
changed positions into a map with `into {}`. `tick-game` replaces UI animations
each successful tick, clearing stale entries. All 62 tests / 143 assertions pass.
Open follow-up: animation timing, drawing, and selection against displayed positions.

Step 44 complete: pure render helper `(display-position unit animation progress)`
reuses `blend` for position vectors, with destructured animation endpoints and a
domain-position fallback when animation is nil. `blend` parameters were renamed
from colors to values to reflect its general use. All 61 tests / 141 assertions pass.
Design agreed: animate completed moves in UI state, independently of destination
changes; drawing and selection will share the displayed position so units remain
selectable mid-animation. Timing, pause behavior, and click integration come later.

Step 43 complete: pathfinding uses a persistent FIFO queue (`conj` enqueues,
`peek` reads the front, `pop` dequeues), preserving breadth-first shortest paths.
Neighbors are ordered orthogonally first, then diagonally. Rendering extracts
`draw-unit` and `tile-center` to show the selected unit's path and destination.
Initial world units now carry their ids; the sample map includes another island.
Open follow-up: smooth movement and selection against displayed positions.

Step 34 complete: mouse input, first interactive feature. Pure helpers `pixel->tile`
(conversion-naming `foo->bar`), domain query `unit-at` (returns the *id* — ids are
references, values are snapshots), `on-click` selects/deselects via `[:ui :selected]`.
Sketch state reshaped to `{:game <domain> :ui <viewer>}` — selection is UI state,
never domain (replay must not depend on attention). Tick decoupled from frame rate:
30 fps render, `:tick` every 30th frame (`q/frame-count` + `mod`); `:update` must
always return a state. `draw-on-tile` is a user-designed higher-order helper
(`ellipse-mode :corner` dissolved its boolean flag).

Step 35 complete: right-click issues `:move-unit` for the selected unit — the first
human-issued command, same `decide`/`handle` path as the clock. `if-let` for
"selected or bail"; rejected commands (`:too-far`, water, …) silently keep the old
state (error branch reserved for future feedback). `on-click` branches return
nil-or-new-state, collapsed by a single `(or … app-state)`. Moves are one adjacent
tile; pathfinding later. Next candidates: multi-tile movement over ticks
(pathfinding), feedback for rejected commands, trails, or world generation.
Economy note: one forager feeds `units-fed-per-forager` (3) people in spring.

Design session (2026-11-22) reshaped the roadmap in DESIGN.md: mouse input pulled
before trails (trails need movement); individuals pushed later; new item 7 = first
art pass (hand-drawn canonical pixel tiles + tint/overlay for seasons, AI variants
maybe); camera/scrolling folded into world gen (item 6). Decisions recorded in
DESIGN.md: seasonal look = canonical tile + tint/overlay; seasons change terrain
*properties* (ice, floods, fords, snow move-cost) as data; passability as
terrain-requires × traveler-capabilities (Someday); atmosphere layer parked.

## Completed steps
- Step 1: project setup; `clojure -X:test` passes.
- Step 2: `evolve` applies a `:unit-spawned` event.
- Step 3: `evolve` selects behavior by event type, handles unit movement, and replays events with `reduce`.
- Step 4: `decide` translates move commands and returns errors for missing units and unsupported command types.
- Step 5: `in-bounds?` checks grid coordinates, and `decide` rejects out-of-bounds moves.
- Step 6: `decide` handles `:spawn-unit`, rejecting taken unit ids and out-of-bounds positions.
- Step 7: `evolve` handles `:food-gathered`, incrementing `[:resources :food]` with `update-in` and `(fnil + 0)`.
- Step 8: `decide` handles `:forage`, rejecting non-foragers with `get-in`.
- Step 9: refactored `decide` with `let` and `{:keys [...]}` destructuring, on green tests.
- Step 10: `handle` composes `decide` and `reduce evolve`, passing errors through.
- Step 11: `adjacent?` checks Chebyshev distance with vector destructuring and `Math/abs`.
- Step 12: `:move-unit` rejects moves farther than one tile (`:too-far`), guard ordered after `:unit-not-found`.
- Step 13: `:tick` maps over foragers (`vals`, `filter`, `mapv`, `#(...)` lambda) to emit `:food-gathered` events.
- Step 14: `terrain-at` looks up sparse `:tiles` keyed by position vectors, defaulting to `:grass`.
- Step 15: `:move-unit` rejects `:water` destinations; ordered `cond` guards let later checks assume earlier ones.
- Step 16: `coords` enumerates grid positions with a `for` comprehension (outer binding varies slowest).
- Step 17: `parse-map` parses ASCII rows via a `def`'d legend, `for` with `:let`/`:when`, and `into {}`.
- Step 18: `:forage` requires `:forest` terrain; cleanup with `not=` and a single `unit` binding.
- Step 19: `require-unit` helper + `(or error happy-path)` removes duplicated guards.
- Step 20: `:tick` filters on `and` of type + terrain, reusing `terrain-at`.
- Step 21: hand-drawn ASCII world as `def` data in `rts.domain.world`; new test namespaces must be added to `test-runner`.
- Step 22: pure `terrain-color` palette in the render adapter; color is presentation, not domain.
- Step 23: `draw-world` with Quil (`doseq`, `q/fill`/`q/rect`/`q/ellipse`, `no-stroke`); run with `clojure -M:render`.
- Step 24: game loop with fun-mode middleware; `:update` = `(:state (handle state {:cmd :tick}))`; MVP window now ticks.
- Step 25: status bar strip below the map; window height = map + bar; `q/text` y is the baseline.
- Step 26: `:time-passed` event increments `[:time :tick]`; `into [x] xs` prepends; time is a recorded fact.
- Step 27: `rts.domain.time` — `day-of`/`season-of` derive the calendar from ticks with `quot`/`mod`.
- Step 28: pure `status-text` (food, day, season) in the render adapter; `draw-bar` just paints it.
- Step 29: `season-progress` — exact ratio of season elapsed, from raw ticks (fluid season transitions decided).
- Step 30: `blend` lerps two RGB colors by progress — multi-collection `mapv`, closure over `ratio`.
- Step 31: seasonal `palette` as data; `terrain-color` blends season→next with a mid-season-peak shifted clock.
- Step 32: seasonal `yields` as data; per-forager amounts, zero-amount events dropped; `->>` pipeline + `comp`.
- Step 33: `:food-consumed` (clamped at 0) on day completion; `day-passed?`; `rts.domain.economy` extracted.
- Step 34: mouse selection — `pixel->tile`, `unit-at`, `on-click`, `{:game … :ui …}` app state, 30 fps with 1 Hz tick.
- Step 35: right-click `:move-unit` — first human command through `handle`; `(or branches app-state)` fallback.
- Step 36: terrain properties as data (`move-cost`); `passable?` derives from properties; validation is data-driven.
- Step 44: `display-position` reuses vector interpolation for animation, falling back to the domain position without animation.
- Step 45: `unit-animations` compares immutable snapshots and `into {}` collects the results into a map.
- Step 46: `advance-frame` tracks unpaused frames and ticks at the 30-frame boundary.
- Step 47: `draw-unit` uses the UI animation and frame progress to draw interpolated positions.
- Step 48: select units by hit-testing their interpolated UI positions.
- Step 49: `draw-rejected-move` fades a red outline via alpha blending; named constants keep code and tests in sync.
- Step 50: `evolve` depletes tile stock in `:deposits` when a gather event has a `:position`; `cond->` inside `->`.
- Step 51: `gather` clamps to tile stock with `reduce`-carried state; terrain capacity as data; `fill-deposits`; `:forage` removed.
- Step 52: `tile-info` state query combines the terrain table (what could exist) with the deposits layer (how much exists now).

## Concepts learned
- A Clojure CLI alias can run `clojure.test` with `clojure -X:test`.
- Maps, keyword lookup, and immutable updates with `assoc` and `assoc-in`.
- `case` selects an expression based on a value, with an optional default.
- `cond` checks conditions in order and returns the result for the first true condition.
- `reduce` passes a function value to repeatedly process events, carrying each result forward.
- Commands express intent; `decide` can turn an accepted command into an event fact.
- `contains?` checks whether a map has a key, and `if` selects a value based on that check.
- Decision errors are results, not game-state events.
- Grid coordinates use `[x y]`; valid values start at zero and are below width and height.
- `first` and `second` retrieve x and y from a position vector.
- `case` clauses are alternating value/expression pairs; a missing expression silently steals the default.
- `update-in` transforms a nested value with a function; `fnil` substitutes a default for `nil` arguments.
- `get-in` reads a nested value by path; sibling of `assoc-in`/`update-in`.
- `let` with `{:keys [...]}` destructures maps, like C# tuple deconstruction or property patterns.
- An error result short-circuits; a falsy keyword lookup (`(:error result)`) distinguishes result shapes.
- Vectors destructure positionally (`[x y]`), in `let` and in parameter lists.
- Java interop with static methods: `(Math/abs n)`; prefer core functions (`max`) when they exist.
- Anonymous functions: `(fn [x] ...)` and the `#(... %)` shorthand are Clojure's lambdas.
- `(get m k default)` and `(get-in m path default)` return a fallback when the key is missing; vectors can be map keys.
- `for` is a lazy comprehension (~ LINQ nested `from`); `=` compares seqs and vectors element-wise; `vec` converts.
- `for` supports `:let` and `:when` modifiers; maps are functions: `(legend ch :grass)` looks up with a default.
- `map` the function transforms sequences (LINQ `Select`); it is not map lookup — that's `get` or calling the map.
- `or` returns the first truthy value (like C# `??`); an error map is truthy, `nil` falls through.
- `when-not` returns its body or `nil` — ideal for "error or nothing" checks. `(get m k)` is nil-safe; `(m k)` throws if `m` is nil.
- Sets are functions: `(#{:water} x)` returns `x` or `nil`; `some` returns the first truthy result (LINQ `Any` + witness).
- Lenient parsing (defaults) hides typos; strict parsing (throwing) surfaces them — a trade-off to choose deliberately.
- `doseq` is the eager, side-effecting `for` (same `:let`/`:when` modifiers); iterating a map yields `[k v]` pairs — use `vals` for values.
- Quil: pixel origin top-left, zero-based; shapes stroke by default (`no-stroke`); `ellipse` takes its *center*.
- Quil fun-mode: `:setup` *returns* the state, `:update` is state→state, `:draw` receives it — pure core, I/O at the edge.
- Reading stack traces: find your own namespace's deepest frame; `(keyword map)` beats `(map keyword)` for nil-safety.
- `quot`/`mod` for integer division and cycling; store one fact, derive many projections (tick → day → season).
- `name` strips the colon from a keyword; `format` ~ C# `string.Format`; `inc`/`dec` return new values.
- Zero-based counting in the domain (clean `quot`/`mod`), one-based at the presentation edge (`inc`).
- Integer `/` yields exact ratios; `==` compares numeric value across types. Keep domain math exact; lose precision only at the edges.
- `map`/`mapv` accept multiple collections (LINQ `Zip`); anonymous fns are closures — they capture surrounding bindings.
- Shift the clock, not the data (coordinate transform); `mod` wraps negatives correctly where `quot` rounds toward zero.
- `->>` threads a value through last-argument positions (~ F# `|>`); `->` threads first (for `assoc`-style map fns); `comp` composes functions.
- Events are facts worth recording: emit no event rather than a zero-amount one; keeps the replay log meaningful.
- `fnil` decorates any function with nil-safety; `(seq coll)` is the idiomatic non-empty test (~ LINQ `Any()`).
- When a pipeline's shape diverges, name the parts in a `let`; `->>` for seq transforms, `->` for building values.
- Store ids to remember, values to use now — immutable values are snapshots, ids are stable references.
- Maps-are-functions cuts both ways: passing a map where a fn is expected fails silently with nils.
- `when-let` binds and tests at once; frame handlers must be total (always return state, never nil).
- Functions are values: pass `q/rect`/`q/ellipse` into your own higher-order helpers; beware the boolean-trap parameter.
- `if-let` = `when-let` with an else; nil-returning `when` branches + one `(or … fallback)` replace repeated else clauses.
- Commands-as-data: clock, mouse, and future AI all speak to the same `decide` — input is an adapter concern.
- Data-driven rules (lookup tables) over conditionals — the domain grows via data edits, not code rewrites.
- Shape-based reuse: the same pure interpolation function works on RGB triples and position pairs.
- `map` produces a sequence; `into {}` collects its map entries into a single map.
- `mod` wraps a frame counter at the tick boundary; keep the counter unchanged while paused.
- Integer division with `/` produces an exact ratio for animation progress.
- Half-open bounds (`start <= coordinate < end`) avoid including a neighboring tile's boundary.
- Colour plus alpha is just a 4-vector; Quil's `stroke`/`fill` take alpha as the last argument.
- Name shared magic numbers (`def`) and have tests reference them, so changing the value cannot silently break either side.
- Destructure maps directly in the parameter list: `(defn f [{:keys [a b]}] ...)`.
- Separate layers per concern (terrain, deposits) vs. enriching one tile record: static and dynamic data evolve independently; sparse layers are cheap.
- `decide` guards, `evolve` believes: an event is a fact, so it must never record something impossible.
- `cond->` inside `->` makes one threaded step conditional (like a fluent `.When(cond, ...)`).
- `reduce` with a map accumulator carries several values forward (remaining stock + collected events); independent `map` steps cannot see earlier results.
- `as->` takes its value first, so it fits inside `->`, never directly in `->>`; when a thread's shape diverges, name the value with `let`.
- A sparse layer stays sparse: filter out empty results (`(seq ds)`) so "no entry" keeps its meaning.
- Capacity and regeneration live as data in the terrain properties table; code reads them via lookup functions.
- `for` returns a lazy sequence; wrap it in `into {}` to collect entries into a map (one-entry maps work too). Maps merge shallowly with `merge`; `merge-with merge` goes one level deeper.
- Derive a view from the source-of-truth table (what could exist) with defaults for what the state does not record (how much exists now).
- The ratio is the domain's truth; the dot count is a rendering decision. Rounding (`ceil` vs `int`) is a policy: pin it with a test. `->` with `double Math/ceil int` reads in order, unlike nested calls.
- A seeded `java.util.Random` is a pure function of its seed: derive the seed from the position (`hash`, not `(* x y)`, which collides) for a layout that looks random but replays identically. Keep the mutable generator local; return an eager vector.
- Test the property, not the implementation's arithmetic: a range check (`(<= lo x hi)`) survives constant changes where `(= (/ max 2) ...)` broke for odd `max-fruit`. Drawing stays thin: a `draw-fruit` adapter over pure `fruit-count` and `fruit-slots`.
- A rate is data: the model lives in a per-season table, the function is arithmetic plus clamping. Tune numbers by simulating the system, not by feel (regrowth above the forager's yield means a tile never empties). `=` compares type too (`(= 50 50.0)` is false); `==` compares numbers only.

## Open questions / things to revisit
- (Resolved in step 57 design) Regeneration clock: none needed, regrowth is a seasonal rate.
- Randomized starting deposits (parked until world generation, roadmap item 6): `fill-deposits`
  currently fills every deposit to `:max`. Decide what varies (amount, which tiles, richness
  level), and how the seed flows in (explicit argument; pure generator vs `java.util.Random`);
  it builds initial state, so the saved game stores either the deposits or the seed.
- Consider whether unknown events should be ignored or reported as errors.
- Camera/scrolling: UI-only state in the render adapter (`{:game ..., :camera ...}`),
  never in the domain — replay must not depend on viewpoint. Build it with world
  generation (roadmap item 6), when maps outgrow the window. Arrow keys via `:key-pressed`.
