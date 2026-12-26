# Design taste

Comput follows the Material 3 Expressive direction of Shevery's `dev` branch,
adapted for a single-purpose console app.

## Shape language

- **Hero / cards**: extra-large rounded shapes (`extraLarge`, `large`).
- **Status badges**: expressive morph shapes (`MaterialShapes.Cookie9Sided`) for
  the Shevery connection indicator only; list rows and settings icons stay
  standard.
- **Buttons**: run/stop control morphs its corner radius (18dp → 28dp) with the
  motion scheme; mode pickers are `ToggleButton`s grouped with
  `ButtonGroupDefaults.connected*Shapes()` instead of `SegmentedButton`.

## Motion

- `MaterialExpressiveTheme` with `MotionScheme.expressive()` by default and
  `standard()` when reduced motion is on (also exposed as a Settings toggle and
  `LocalReducedMotion` composition local).
- Spatial animations use `MaterialTheme.motionScheme.defaultSpatialSpec()`;
  reduced motion snaps with `snap()`.

## Color

- Dynamic color on Android 12+; five seed palettes (Indigo, Teal, Orange,
  Pink, Green) with hand-tuned light/dark primary/secondary/tertiary pairs.
- Black-night theme forces pure black surfaces for AMOLED.

## Voice

- UI copy is plain English, second person, no marketing tone.
- Warnings state the risk and the action ("Only grant access to trusted apps…").
- Exit codes and stderr are always shown; success is never silent.

## Layout

- Adaptive navigation: bottom bar on phones, rail from 720dp.
- Output is the visual center: monospace, selectable, filterable, full-screen.
- Lab cards are visually quiet (surfaceContainerLow) with an explicit
  experimental disclaimer at the top.
