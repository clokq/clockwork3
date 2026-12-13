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
- The Client category contains Appearance settings for accent hue, panel opacity, and background dim.
- StorageFinder now defaults to a 256-block scan range; its default display mode remains Outline.
