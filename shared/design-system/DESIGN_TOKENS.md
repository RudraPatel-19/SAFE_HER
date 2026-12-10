# SafeHer Shared Design Tokens & Cross-Platform Brand Specification

**Project:** SafeHer — *Your Safety. Your Journey. Always Protected.*

Both Android and iOS use ONE unified **Purple-Lavender-White** design system mirrored 1:1 from:

- **Shared KMP Source of Truth:** `shared/src/commonMain/kotlin/com/safeher/shared/design/SafeHerDesignTokens.kt`
- **Machine-Readable Manifest:** `shared/design-system/tokens.json`
- **Android Compose Binding:** `app/src/main/java/com/example/ui/theme/Color.kt` & `Theme.kt`
- **iOS SwiftUI Binding:** `ios/SafeHer/DesignSystem/Theme/SafeHerTheme.swift`

---

## 1. Standardized Purple & Lavender Color Palettes

### A. Purple Brand Tonal Scale (`SafeHerDesignTokens.PurpleScale`)
| Scale | Token | HEX | Usage |
|---|---|---|---|
| `300` | `lightPurple` | `#A855E8` | Primary button gradient start, soft icon & badge highlights |
| `400` | `purpleAccent` | `#9654D8` | Secondary purple highlights, callout icons, deep gradient start |
| `500` | `primaryPurple` | `#8B45D8` | Primary buttons, active navigation icons, selected tabs, active input borders |
| `600` | `vividPurple` | `#7C3AED` | Interactive hover/focus accents, Police marker badge |
| `700` | `deepPurple` | `#673AB7` | Deep emphasis accents, high-contrast active states, reviewed incident badge |
| `800` | `royalPurpleDark` | `#4C1D95` | Pressed CTA state, high-contrast badge text on soft lavender surfaces |

### B. Lavender Surface & Border Scale (`SafeHerDesignTokens.LavenderScale`)
| Scale | Token | HEX | Usage |
|---|---|---|---|
| `50` | `mainLavender` | `#F7F2FF` | Main app canvas, soft screen backgrounds |
| `100` | `softLavender` | `#F5EEFF` | Subtle surface containers, inactive chips, grouped panels |
| `150` | `lavenderCard` | `#F3EAFF` | Tinted lavender callout cards, active navigation pill indicators |
| `200` | `lightLavender` | `#F0E6FF` | Decorative ambient glows, secondary chips, elevated lavender tint |
| `300` | `lavenderMist` | `#E9DCFC` | Pressed / selected tint on lavender chips and secondary cards |
| `400` | `lightLavenderBorder` | `#DCC9F4` | Card outlines, secondary button borders |
| `500` | `lavenderBorderStrong` | `#C4A6ED` | Emphasized lavender dividers, slider tracks, stepper rings |

### C. White Surface
| Token | HEX | Usage |
|---|---|---|
| `pureWhite` | `#FFFFFF` | Cards, input backgrounds, bottom bar, modal sheets, button text |

### D. Text Hierarchy
| Token | HEX | Usage |
|---|---|---|
| `primaryText` | `#241B4B` | Headings, screen titles, primary body text (Dark Navy) |
| `secondaryText` | `#777783` | Subtitles, descriptions, inactive icons |
| `mutedText` | `#A09BAA` | Input placeholders, captions, metadata |

### E. Borders & Dividers
| Token | HEX | Usage |
|---|---|---|
| `primaryBorder` | `#E5E1EA` | Default input borders, subtle neutral dividers |
| `lightLavenderBorder` | `#DCC9F4` | Card outlines, secondary button borders |
| `lavenderBorderStrong` | `#C4A6ED` | Emphasized lavender borders and controls |
| `activePurpleBorder` | `#8B45D8` | Focused input borders, selected tiles & OTP boxes |

### F. Official Gradients (`SafeHerDesignTokens.Gradients`)
- **Primary Gradient:** `#A855E8 -> #8B45D8` (Primary CTA buttons, brand shield emblem)
- **Deep Gradient:** `#9654D8 -> #673AB7` (High-emphasis accents and headers)
- **Lavender Ambient Gradient:** `#F7F2FF -> #F0E6FF` (Subtle hero backdrop & splash wash)
- **Soft Card Gradient:** `#FFFFFF -> #F3EAFF` (Elevated feature callout cards)

### G. Functional Emergency SOS Red (Strictly Non-Decorative)
| Token | HEX | Usage |
|---|---|---|
| `emergencySos` | `#E53935` | SOS trigger, active emergency banner, critical errors only |
| `emergencySosDark` | `#C62828` | Active SOS pressed state & high-contrast error text |
| `emergencySosSoft` | `#FDEDED` | Emergency alert banner background |

---

## 2. Strict Theme Standardization & Accessibility Rules

- **Single Unified Identity:** Both Android (`SafeHerTheme`) and iOS (`SafeHerApp` with `.preferredColorScheme(.light)` and `.tint(SafeHerTheme.primaryPurple)`) enforce the light Purple-Lavender-White theme across every screen. Black/dark-mode backgrounds are disabled.
- **No Off-Brand Decorative Colors:** No green, blue, cyan, orange, yellow, or pink decorative brand themes. Non-emergency status indicators map cleanly into the approved Purple-Lavender hierarchy.
- **WCAG Contrast Verification (`SafeHerDesignTokens.Contrast`):**
  - `primaryText` (`#241B4B`) on `mainLavender` (`#F7F2FF`) / `pureWhite` (`#FFFFFF`) / `lavenderCard` (`#F3EAFF`) exceeds WCAG AAA (`>= 12:1`).
  - `pureWhite` (`#FFFFFF`) on `primaryPurple` (`#8B45D8`), `vividPurple` (`#7C3AED`), `deepPurple` (`#673AB7`), and `royalPurpleDark` (`#4C1D95`) exceeds WCAG AA (`>= 4.5:1`).
  - `royalPurpleDark` (`#4C1D95`) on `lavenderCard` (`#F3EAFF`) / `lavenderMist` (`#E9DCFC`) provides `>= 9.5:1` contrast for high-legibility badges and pressed chips.
- **Platform Exceptions Preserved:** Official `SignInWithAppleButton` adheres to Apple HIG `.black` styling on light backgrounds; Android `Continue with Google` retains the authentic Google `G` emblem on a crisp `#FFFFFF` surface; native geographical map layers retain accurate cartography.

---

## 3. Elevation, Spacing, Radii & Touch Targets

| Token | Value | Usage |
|---|---|---|
| `cardShadowAlpha` | `0.08` | Subtle surface card shadow opacity (tinted `#8B45D8`) |
| `chipShadowAlpha` | `0.12` | Floating map & filter chip shadow opacity |
| `purpleShadowAlpha` | `0.18` | Primary CTA & FAB brand glow opacity |
| `borderSubtleAlpha` | `0.28` | Semantic alert border opacity |
| `scrimAlpha` | `0.45` | Modal sheet & dialog scrim opacity |
| `spacingXS` | `4` dp/pt | Tight icon-to-label gap |
| `spacingSM` | `8` dp/pt | Chip spacing, compact list separation |
| `spacingMD` | `12` dp/pt | Input stack gap, card internal item spacing |
| `cardPadding` / `sectionSpacing` | `16` dp/pt | Standard card padding & vertical section gap |
| `spacingXL` | `20` dp/pt | Primary form container padding |
| `spacingXXL` | `24` dp/pt | Screen outer margins & major header spacing |
| `radiusSmall` | `12` dp/pt | Chips, badges, secondary buttons |
| `cornerRadius` | `16` dp/pt | Inputs, primary CTA buttons, standard cards |
| `radiusLarge` | `22` dp/pt | Prominent brand emblem & auth card containers |
| `radiusExtraLarge` | `28` dp/pt | Bottom sheets & hero banners |
| Minimum Touch Target | `48` (Android) / `44`–`52` (iOS) | All interactive buttons, auth CTAs, and footer links |
