Perfect — below is a **clean, flexible Markdown (`.md`) file** you can give to an AI or developer.

It:

* **Emphasises matching the UI** (this is critical)
* **Avoids being overly restrictive**
* Encourages **intelligent native decisions**
* Leaves room for practical judgment
* Is clearly scoped as **UI-only**

You can save this as something like
`UI_TO_JETPACK_COMPOSE.md`

---

```md
# UI Translation Guide: project-ui → Jetpack Compose

## Overview
This task focuses on translating the UI found in the `project-ui` folder into a native Android implementation using **Jetpack Compose**.

The `project-ui` folder contains **HTML/CSS UI screens with animations** that serve as the **visual reference** for the Android app.

The goal is to reproduce these screens in Jetpack Compose so that they:
- Look and feel the same
- Follow native Android UX expectations
- Are cleanly structured and scalable

This is a **UI-only phase**. No backend or business logic is required at this stage.

---

## Core Goal
The most important requirement is that the **Jetpack Compose UI closely matches the provided UI** in:
- Layout
- Spacing
- Visual hierarchy
- Colors and shapes
- Overall look and feel

Exact pixel perfection is not required, but **the intent and appearance must clearly match**.

---

## Approach & Flexibility
This is not a mechanical HTML-to-Android conversion.

- Use judgment when translating web patterns into native Android UI
- Adapt layouts where necessary so they feel natural on Android
- Avoid forcing web-specific behaviors that don’t translate well to mobile

If something in the web UI cannot be replicated exactly:
- Preserve the **experience and structure**
- Choose the closest native alternative

---

## Technology Choice
- All UI must be implemented using **Jetpack Compose**
- No XML layouts
- Compose is preferred for its flexibility, animation support, and modern approach

---

## Screens in Scope
The following screens should be translated:
- Onboarding screens
- Authentication screens (login / signup)
- Dashboard screens

Each screen should be implemented as a separate composable.

---

## Animations
- Recreate animations where reasonable using Jetpack Compose animation tools
- Animations should feel smooth and intentional
- If an animation is too complex or unnatural on Android, simplify it while keeping the same visual effect

---

## Layout & Structure
- Use standard Compose layout elements (`Column`, `Row`, `Box`)
- Keep layouts readable and maintainable
- Avoid unnecessary complexity
- Make screens responsive across different device sizes

---

## Styling & Theme
- Use a shared theme for colors, typography, and shapes
- Maintain the monochromatic look from the UI reference
- Rounded shapes and clean visuals are important
- Avoid hardcoding styles inside individual composables where possible

---

## Project Structure (Suggested, Not Mandatory)
A clean structure is encouraged, for example:
- `ui/onboarding`
- `ui/auth`
- `ui/dashboard`
- `ui/components`
- `ui/theme`

This is meant to help with organisation, not to restrict implementation.

---

## What This Phase Does NOT Include
- Backend integration
- API calls
- Business logic
- Payment flows
- Navigation logic beyond basic placeholders

---

## Completion Criteria
This task is considered complete when:
- All referenced UI screens are implemented in Jetpack Compose
- The Android UI clearly matches the original designs
- Screens feel native, polished, and usable
- Code is clean and easy to extend later

---

## Final Note
The key priority is **visual and experiential alignment** with the provided UI, while still producing a **proper native Android interface**.

The implementation should feel like a real Android app that happens to look exactly like the provided designs — not a web app forced into Android.
```

--
