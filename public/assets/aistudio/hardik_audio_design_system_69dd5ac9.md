---
name: "Hardik Audio — Monochrome Glass Studio"
description: "An adaptive Black & White frosted-glass design system for the Hardik wireless earbuds companion app."
---

## Overview

Hardik Audio is a flagship companion interface for precision wireless earbuds inspired by Nord 3 Pro acoustics. The aesthetic adapts automatically between crisp Studio White and deep Obsidian Black (`prefers-color-scheme` + manual Auto/White/Black toggle), featuring frosted glassmorphism layers and subtle specular glass-sheen animations.

## Colors

The palette uses a high-contrast monochrome Black & White system. Light mode pairs alabaster studio white (`#F5F5F7`) with obsidian ink (`#111113`); dark mode pairs deep carbon (`#111114`) with crisp white (`#FAFAFA`). Semantic status colors (`success`, `warning`, `error`) are reserved strictly for battery health, connection state, and alerts.

```yaml
colors:
  accent: "#52525B"
  success: "#15803D"
  warning: "#B45309"
  light:
    primary: "#111113"
    on-primary: "#FFFFFF"
    primary-container: "#27272A"
    on-primary-container: "#F4F4F5"
    secondary: "#52525B"
    on-secondary: "#FFFFFF"
    secondary-container: "#E4E4E7"
    on-secondary-container: "#18181B"
    tertiary: "#3F3F46"
    on-tertiary: "#FFFFFF"
    tertiary-container: "#D4D4D8"
    on-tertiary-container: "#18181B"
    error: "#BA1A1A"
    on-error: "#FFFFFF"
    error-container: "#FFDAD6"
    on-error-container: "#93000A"
    background: "#F5F5F7"
    on-background: "#111113"
    surface: "#F5F5F7"
    surface-dim: "#E4E4E7"
    surface-bright: "#FFFFFF"
    surface-container-lowest: "#FFFFFF"
    surface-container-low: "#EFEFF2"
    surface-container: "#E4E4E7"
    surface-container-high: "#DCDCE0"
    surface-container-highest: "#D4D4D8"
    on-surface: "#111113"
    surface-variant: "#E4E4E7"
    on-surface-variant: "#52525B"
    outline: "#71717A"
    outline-variant: "#D4D4D8"
    inverse-surface: "#18181B"
    inverse-on-surface: "#FAFAFA"
    inverse-primary: "#FAFAFA"
    shadow: "#000000"
    scrim: "#000000"
  dark:
    primary: "#FAFAFA"
    on-primary: "#111113"
    primary-container: "#27272A"
    on-primary-container: "#FAFAFA"
    secondary: "#D4D4D8"
    on-secondary: "#18181B"
    secondary-container: "#27272A"
    on-secondary-container: "#E4E4E7"
    tertiary: "#A1A1AA"
    on-tertiary: "#111113"
    tertiary-container: "#27272A"
    on-tertiary-container: "#F4F4F5"
    error: "#FFB4AB"
    on-error: "#690005"
    error-container: "#93000A"
    on-error-container: "#FFDAD6"
    background: "#111114"
    on-background: "#FAFAFA"
    surface: "#111114"
    surface-dim: "#0C0C0E"
    surface-bright: "#27272A"
    surface-container-lowest: "#18181C"
    surface-container-low: "#1F1F24"
    surface-container: "#27272D"
    surface-container-high: "#303038"
    surface-container-highest: "#3A3A44"
    on-surface: "#FAFAFA"
    surface-variant: "#27272D"
    on-surface-variant: "#A1A1AA"
    outline: "#71717A"
    outline-variant: "#32323A"
    inverse-surface: "#FAFAFA"
    inverse-on-surface: "#111113"
    inverse-primary: "#111113"
    shadow: "#000000"
    scrim: "#000000"
```

## Typography

**Manrope** drives display numerals and section titles with crisp geometric authority. **Plus Jakarta Sans** handles all UI labels, controls, and descriptions. **JetBrains Mono** renders live acoustic telemetry such as battery percentages, decibel ratings, and Hi-Res codec bitrates with `tabular-nums`.

```yaml
typography:
  display-lg:
    fontFamily: "Manrope"
    fontSize: 40px
    fontWeight: 700
    lineHeight: 44px
    letterSpacing: -0.5px
  display-lg-mobile:
    fontFamily: "Manrope"
    fontSize: 30px
    fontWeight: 700
    lineHeight: 34px
    letterSpacing: -0.4px
  headline-lg:
    fontFamily: "Manrope"
    fontSize: 28px
    fontWeight: 700
    lineHeight: 34px
    letterSpacing: -0.3px
  headline-md:
    fontFamily: "Manrope"
    fontSize: 22px
    fontWeight: 700
    lineHeight: 28px
    letterSpacing: -0.2px
  title-lg:
    fontFamily: "Manrope"
    fontSize: 18px
    fontWeight: 600
    lineHeight: 24px
    letterSpacing: -0.1px
  title-md:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 15px
    fontWeight: 600
    lineHeight: 20px
    letterSpacing: 0px
  body-md:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 14px
    fontWeight: 400
    lineHeight: 20px
    letterSpacing: 0px
  body-sm:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 12px
    fontWeight: 500
    lineHeight: 16px
    letterSpacing: 0.1px
  label-lg:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 13px
    fontWeight: 600
    lineHeight: 18px
    letterSpacing: 0.1px
  label-sm:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 11px
    fontWeight: 600
    lineHeight: 14px
    letterSpacing: 0.3px
  mono-lg:
    fontFamily: "JetBrains Mono"
    fontSize: 20px
    fontWeight: 700
    lineHeight: 24px
    letterSpacing: -0.2px
  mono-sm:
    fontFamily: "JetBrains Mono"
    fontSize: 11px
    fontWeight: 600
    lineHeight: 14px
    letterSpacing: 0.2px
```

## Layout & Spacing

Mobile-first single-column layout (`390px` target frame) with a `16px` page margin and a compact `12px` vertical rhythm between feature modules so battery telemetry, ANC controls, Spatial Audio, and quick-access acoustic tools scan cleanly without crowding.

```yaml
spacing:
  gutter-xs: 4px
  gutter-sm: 8px
  gutter-md: 12px
  gutter-lg: 16px
  gutter-xl: 24px
  section: 28px
  page-margin: 16px
```

## Elevation & Depth

Hierarchy relies on frosted glassmorphism (`backdrop-blur-md` over translucent `surface-container-lowest/80` in light mode and `surface-container/75` in dark mode) paired with crisp `1px` `outline-variant` specular borders and a subtle animated glass-sheen sweep on hero telemetry cards.

## Shapes

Pebble Organic geometry: hero device and telemetry containers use generous `32px` (`xl`) corners, feature cards use `20px` (`md`), inner controls use `16px` (`DEFAULT`), and segmented mode pills use `9999px` (`full`).

```yaml
rounded:
  sm: 8px
  DEFAULT: 16px
  md: 20px
  lg: 24px
  xl: 32px
  full: 9999px
```

## Motion & Micro-interaction

Interactions feel tactile and immediate, like physical audio hardware switches. State transitions complete in `120ms`; expandable accordion panels decelerate smoothly over `220ms`. Only `transform`, `opacity`, and color properties animate.

```yaml
motion:
  state-change:
    duration: 120ms
    delay: 0ms
    timingFunction: ease-out
  surface-enter:
    duration: 220ms
    delay: 0ms
    timingFunction: cubic-bezier(0.2, 0, 0, 1)
  surface-exit:
    duration: 150ms
    delay: 0ms
    timingFunction: cubic-bezier(0.3, 0, 1, 1)
```

## Voice & Content Strategy

Copy is crisp, technical yet approachable, and hardware-authentic. Use sentence case for descriptions, concise title case for feature headers (`Spatial Audio`, `Noise Control`, `Master EQ`), and exact numeric units (`84%`, `-49 dB`, `LHDC 5.0`). Action labels name the outcome (`Test Ear Tip Fit`, `Ring Left Bud`).

## Components

Component implementations live as individual HTML sticker sheet files in
`components/`. Each file contains the canonical, styled HTML components with
`<!-- COMPONENT: name -->` comment markers. Read each file before use.

- **Button** → `@components/button.html` — `button-primary`, `button-icon`, `button-with-icon`
- **Card** → `@components/card.html` — `card-elevated`, `card-action`, `card-interactive`, `card-interactive-2`
- **Tabs** → `@components/tabs.html` — `tabs-horizontal`, `tabs-with-icon`
- **Toggle** → `@components/toggle.html` — `toggle-standard`, `toggle-label`, `toggle-description`
