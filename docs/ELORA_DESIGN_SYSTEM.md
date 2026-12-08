# ELORA Persian Glass — Design System

## Brand direction

ELORA uses a Persian-inspired visual identity with a balanced glass treatment:
- Primary atmosphere: deep emerald.
- Accent colors: muted Persian gold and turquoise.
- Emblem: an original, simplified lion-and-sun motif inspired by historical Persian visual art.
- Surfaces: translucent tinted panels with restrained highlights and thin borders.
- Geometry: subtle repeating diamond geometry inspired by Persian ornament; decorative patterns must remain low contrast.

## Color tokens

| Token | Hex | Intended use |
|---|---|---|
| elora_emerald_950 | #081A14 | Deepest page background |
| elora_emerald_900 | #10271E | Secondary background / dark emblem details |
| elora_emerald_800 | #174B38 | Main emerald surface |
| elora_emerald_700 | #21664B | Elevated emerald / icon gradient |
| elora_turquoise | #35B8A4 | Interactive accents and focus states |
| elora_gold | #C6A45C | Emblem and restrained highlights |
| elora_gold_light | #E4D2A0 | Bright gold detail |
| elora_text_primary | #F1F2E9 | Primary text on dark surfaces |
| elora_text_secondary | #AABBB0 | Secondary text on dark surfaces |

## Surface treatment

- Use elora_glass_surface as a reusable tinted glass panel background.
- Use elora_persian_pattern only as a subtle decorative layer, never behind dense text.
- The glass drawable provides tint, gradient, rounded corners and a fine stroke. It does not claim to implement real-time background blur.
- Keep contrast and text legibility ahead of decorative effects. Avoid stacking multiple translucent layers.

## Dimensions

Shared dimensions are defined in res/values/elora_design_tokens.xml. Use shared tokens rather than adding near-duplicate values in individual screens.

## Logo assets

- elora_lion_sun.xml: gold-and-emerald launcher emblem.
- elora_lion_sun_monochrome.xml: single-color version for Android themed icons.
- elora_mark.xml: retained as the compact ELORA lettermark for contexts where the full emblem is too detailed.

## Layout and localization

- Mirror directional layout elements for Persian RTL and English LTR using Android's start/end layout attributes and locale-aware direction handling.
- Keep brand mark optically centered even when the wordmark is aligned to the language-specific edge.
- Do not use decorative Persian patterns as substitutes for navigation or controls.
- Preserve Telegram network, protocol and attribution identifiers required by the upstream client.

## Motion and accessibility

- Prefer short, low-amplitude transitions.
- Provide reduced-motion behavior where the screen supports animation.
- Do not rely on color alone to communicate unread, selected, online or error states.
- Blur is a progressive enhancement; provide a static translucent fallback for devices or screens where blur is expensive or unavailable.

## Implementation boundary

This phase establishes assets and tokens. It does not yet apply a complete glass redesign to chat lists, conversation screens or settings. Those are later implementation phases.
