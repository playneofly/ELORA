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

- Use `elora_glass_surface` as a reusable tinted glass panel background.
- Use `elora_persian_pattern` only as a subtle decorative layer, never behind dense text.
- The glass drawable provides tint, gradient, rounded corners and a fine stroke. It does not claim to implement real-time background blur.
- Keep contrast and text legibility ahead of decorative effects. Avoid stacking multiple translucent layers.

## Dimensions

Shared dimensions are defined in `res/values/elora_design_tokens.xml`. Use shared tokens rather than adding near-duplicate values in individual screens.

## Brand assets

- `elora_lion_sun.xml`: open, borderless gold-and-emerald lion-and-sun artwork with no enclosing ring or badge; used by launcher icons, welcome screen and sign-in screen.
- `elora_lion_sun_monochrome.xml`: single-color version for themed Android icons.
- `elora_wordmark.xml`: geometric ELORA wordmark used as the Android splash branding image.
- `elora_brand_lockup.xml`: combined emblem and wordmark composition.
- `elora_splash_background.xml`: legacy Android startup background with emerald field, subtle Persian geometry and centered emblem.
- `elora_launcher_{vintage,aqua,premium,turbo,nox}.xml`: branded alternatives for the existing launcher icon selector.
- `elora_mark.xml`: compact ELORA lettermark retained for contexts where the full emblem is too detailed.

## Launcher and startup

- The application icon and round icon use the ELORA adaptive launcher resources.
- Legacy density-specific launcher PNG fallbacks are also replaced with the ELORA lion-and-sun artwork.
- Existing alternate launcher aliases remain available, but now use ELORA-branded variants.
- Android 12+ uses the ELORA emblem, emerald splash background and wordmark branding image.
- The welcome and phone sign-in screens use ELORA branding, emerald backgrounds, gold/turquoise accents and the borderless emblem instead of Telegram's welcome logo/animation.
- Earlier Android versions use the static emerald splash drawable.

## Home screen implementation

- The main chats header uses the ELORA wordmark, centered lion-and-sun emblem and emerald gradient with a restrained gold divider.
- Main chat rows use inset rounded translucent surfaces with subtle borders; selection, unread counts and Telegram's existing interaction behavior remain owned by the upstream dialog cell.
- The existing Telegram main tab container is retained rather than duplicated. Its glass blur remains progressive enhancement, while ELORA applies emerald/turquoise/gold tab colors and an emerald unread counter locally without recoloring the rest of Telegram.
- Search remains the upstream functional search flow, with its existing blurred search field and filters. No replacement search implementation is introduced.

## Layout and localization

- Keep Android's locale-aware RTL/LTR behavior and start/end layout attributes; the app's existing Persian and English direction handling is retained.
- Keep brand mark optically centered even when the wordmark is aligned to the language-specific edge.
- Do not use decorative Persian patterns as substitutes for navigation or controls.
- Preserve Telegram network, protocol and attribution identifiers required by the upstream client.

## Motion and accessibility

- Prefer short, low-amplitude transitions.
- Provide reduced-motion behavior where the screen supports animation.
- Do not rely on color alone to communicate unread, selected, online or error states.
- Blur is a progressive enhancement; provide a static translucent fallback for devices or screens where blur is expensive or unavailable.

## Implementation boundary

Phase 1 establishes the design tokens and reusable surfaces. Phase 2 adds the brand emblem, wordmark, launcher variants and splash identity. The first home-screen slice now includes the branded header, inset chat-row surfaces and ELORA-styled existing bottom tabs. Conversation screens and settings still need their own design pass. The debug APK workflow now targets arm64-v8a only (not a universal multi-ABI build) to reduce build time. Android compilation and physical-device rendering are still required before release.
