# CLOCK CLIENT — Fabric 1.21.11

A modular, clockwork-themed Minecraft Java client built for Fabric and Java 21.

## Controls
- Right Shift: open/close the ClickGUI.
- Left-click a module: toggle it.
- Right-click a module: open its settings.
- Scroll: move through the GUI.
- Right-click a colour hue bar: toggle rainbow mode.

Settings are saved to `config/clockwork.json`.

## Build
Push to GitHub or run the **CLOCK CLIENT build** workflow from Actions. It uses JDK 21 and Gradle 9.3.0, runs `gradle clean build`, and uploads `CLOCK-CLIENT-1.21.11`.

Local build: `gradle build` with JDK 21. Output: `build/libs/clock-client-0.1.0.jar`.

## Included modules
- StorageFinder and SpawnerFinder: block-entity highlighting with configurable range, style, colour, opacity, distance fade, and through-wall rendering.
- Xray: configurable ore and storage visibility filters.
- Freecam: detached camera with speed and tether settings.
- AntiVanish: local spectator and player-look alerts.
- Sky: experimental client-side sky tint settings.
- Sound ESP: short-lived positional sound markers with configurable range, lifetime, marker size, colour, fill, and through-wall display.
- Clockwork Sky: bundled sun and moon textures, enabled by default as a built-in resource pack.

The client is a client-side utility/visualisation mod. It does not claim to bypass server anti-cheat systems.
