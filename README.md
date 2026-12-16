# CLOCK CLIENT — Fabric 1.21.11

A clockwork-themed Minecraft Java client for Fabric and Java 21.

## Interface
- Right Shift opens or closes the ClickGUI. The key can also be rebound in Options > Controls.
- The ClickGUI has a category rail, module browser, and dedicated settings panel.
- Left-click a module to select it; use its switch or right-click the row to toggle it.
- Module settings use switches, mode selectors, and draggable sliders.
- Right-click a colour hue bar to switch rainbow mode.
- Scroll over the module list and settings panel independently.
- Module toggles and setting edits are saved to the client config.

## Included modules
- StorageFinder and SpawnerFinder: block-entity highlighting with configurable range, style, colour, opacity, distance fade, and through-wall rendering.
- Xray: configurable ore and storage visibility filters.
- Freecam: detached camera with speed and tether settings.
- AntiVanish: local spectator and player-look alerts.
- Sky: custom sky tint settings.
- Sound ESP: short-lived positional sound markers with configurable range, lifetime, marker size, colour, fill, and through-wall display.
- Clockwork Sky: bundled sun and moon textures, enabled by default as a built-in resource pack.

This is a client-side utility/visualisation mod. It does not claim to bypass server anti-cheat systems.

## Build
Push to GitHub or run the CLOCK CLIENT build workflow from Actions. It uses JDK 21 and Gradle 9.3.0, runs the Gradle build, and uploads the mod artifact.


## Module keybinds and interface appearance
- Select any module and click its **TOGGLE KEY** box to assign a keyboard key.
- Press Backspace or Delete while assigning to clear the binding; Escape cancels the assignment.
- Right-click the key box to clear the module binding.
- Each module's keybind is saved in config/clockwork.json and toggles the module on a key press.
- The Client category contains Appearance settings for accent hue, panel opacity, background dim, GUI scale, automatic/three-panel/compact layouts, category rail width, module list width, card density, descriptions, grid, and rounded panels.
- The ClickGUI uses a centred virtual canvas and scales mouse input with the interface scale. Choose a smaller GUI scale in Appearance and reopen the menu to apply it; Auto layout switches to a compact navigation rail on narrower screens.
- StorageFinder now defaults to a 256-block scan range; its default display mode remains Outline.


## Added visual and combat-information tools
- Amethyst Finder scans a limited nearby area of already-loaded chunks and marks exposed budding amethyst and crystal buds/clusters. Markers use normal depth testing and do not render through solid blocks.
- Chunk Inspector displays current chunk and region coordinates plus the number of block entities in the already-loaded current chunk. The threshold is only a rough metadata warning, not proof of an unusual or valuable chunk.
- Sus Chunk scans only already-loaded nearby chunks, ranks them by block-entity count, draws depth-tested chunk outlines, and can list the highest-count candidates in a HUD. High counts are heuristic only; farms, villages, and storage areas can all trigger it. It does not request chunks or extract hidden/unloaded chunk data.
- Combat HUD shows vanilla attack cooldown and registered entity hits per second.
- Target HUD displays the entity currently under the crosshair, with optional health and distance details.
- Totem Counter counts Totems of Undying in the player's inventory and optional offhand.
- Armor HUD displays equipped armour durability.
- Keystrokes displays WASD and optional mouse-button state.
- All new modules appear in the ClickGUI and support individual configurable toggle keys.

CLOCK CLIENT does not include anti-cheat bypasses, hidden-chunk extraction, automated attacks, aim assistance, autoclicking, or reach manipulation.


## Build and rendering improvements
- Build Assist is a read-only construction HUD: hold a block to see the selected stack and total matching blocks carried in inventory, with optional offhand counting. It never places blocks automatically.
- StorageFinder and SpawnerFinder now scan nearby loaded chunks incrementally across client ticks instead of processing the entire scan area in one tick. Refresh interval, chunks-per-tick budget, and maximum markers are configurable.
- ESP keeps the previous completed result visible while the next scan runs, prioritizes nearby chunks, and refreshes immediately after the player changes chunk.


## Combat Trainer
- Read-only target selector scans living entities in a 12-block window and configurable field-of-view cone.
- Target type can be Players or All living; priority can be smallest angle, closest, or lowest health.
- HUD reports distance, practice-range status, yaw/pitch aim offset, total angular offset, crosshair alignment, and vanilla attack cooldown.
- Optional depth-tested outline highlights the selected candidate.
- Does not rotate the camera, attack, click, or alter entity movement; no through-wall target rendering.


## Reliability fixes in the latest maintenance pass
- ClickGUI mouse hit-testing, slider dragging, and scrolling now use the inverse of the centred GUI scale transform, so controls stay aligned at custom scales.
- Freecam transfers mouse-look deltas to its detached camera and exits cleanly if the world/player disappears.
- Combat Trainer only selects living entities with line of sight; its target selection remains informational and never moves the camera or attacks.
- Sky tint is hooked into the 1.21.11 environment-attribute probe instead of the removed legacy ClientLevel sky-colour method.


## Session HUD
- Shows live block coordinates, eight-way compass direction, and horizontal movement speed in blocks per second.
- Each line can be enabled independently; position and opacity are configurable.
- Uses local player movement data only and does not send extra network requests.


## Auto Totem
- Equips a carried Totem of Undying into the offhand using the standard player-inventory SWAP action.
- Configurable hotbar-first or main-inventory-first search, optional replacement of an occupied offhand, and swap delay.
- Does not issue clicks while another screen or container is open; no packet spam or anti-cheat bypass behavior.


## ClickGUI Module Search
- Press `/` or click the search field to filter modules by name or description in the selected category.
- Use the `ALL` / `ACTIVE` filter to show every module or only enabled modules.
- Press Backspace to remove the last character, Delete to clear the search, and Enter or Escape to stop typing.
- The settings panel follows the filtered results, and the GUI shows a clear empty state when nothing matches.


## ClickGUI refresh
- Expanded three-panel control center with more breathing room, clearer header hierarchy, improved module card sizing, and a refined mechanical theme.
- Added an All Modules library and a Favorites library.
- Pin any module with the star on its card or settings panel; favourites persist in `config/clockwork.json`.
- Added Clockwork, Crimson, Ice, Violet, Emerald, and Custom accent themes.
- GUI effects are enabled by default; Performance mode and Reduce GUI Effects remain available.

- Added System HUD with optional FPS, server ping, and JVM memory statistics.


## Reference-style in-game ClickGUI
- Default screen is a dark, compact module browser over the live Minecraft world with a slim category sidebar and a responsive two-column card grid.
- Gear opens a dedicated, centred customization page for every module; Escape or Back returns to the browser.
- Each module row has an animated enable switch, favourite pin and direct customization shortcut.
- Module search results are cached and invalidated on actual filter changes, reducing repeated per-frame stream/list allocation.
- Hover and switch transitions are eased per visible module. Reduce GUI Effects and Performance preset disable animation work for low-end systems.
- Window size is proportional to the active game viewport. Card density and row height remain adjustable in Appearance.

<!-- final client UI build validation -->
