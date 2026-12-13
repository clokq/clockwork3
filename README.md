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
Push to GitHub or run the **build** workflow from Actions. The workflow uses JDK 21 and Gradle 9.3.0, runs the Gradle build, and uploads the JAR as `clockwork-jar`.

Local build: `gradle build` with JDK 21. Output: `build/libs/clock-client-0.1.0.jar`.

## Current modules
- StorageFinder and SpawnerFinder (range, render mode, colours, opacity, tracers/labels where implemented)
- Xray
- Freecam
- AntiVanish
- Sky controls and bundled Clockwork Sky resource pack

This README describes the implemented baseline; it does not claim unimplemented features are complete.