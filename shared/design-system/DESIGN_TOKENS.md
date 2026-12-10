# SafeHer Shared Design Tokens & Cross-Platform Brand Specification

**Project:** SafeHer — *Your Safety. Your Journey. Always Protected.*

Both Android and iOS use ONE unified **Purple-Lavender-White** design system mirrored 1:1 from:

- **Shared KMP Source of Truth:** `shared/src/commonMain/kotlin/com/safeher/shared/design/SafeHerDesignTokens.kt`
- **Android Compose Binding:** `app/src/main/java/com/example/ui/theme/Color.kt` & `Theme.kt`
- **iOS SwiftUI Binding:** `ios/SafeHer/DesignSystem/Theme/SafeHerTheme.swift`

---

## 1. Official SafeHer Color Palette

### A. Primary Purple Colors
| Token | HEX | Usage |
|---|---|---|
| `primaryPurple` | `#8B45D8` | Primary buttons, active navigation icons, selected tabs, active input borders, links |
| `lightPurple` | `#A855E8` | Primary button gradient start, soft highlights |
| `deepPurple` | `#673AB7` | Deep emphasis accents, high-contrast active states, deep gradient end |
| `purpleAccent` | `#9654D8` | Secondary purple highlights, callout icons, deep gradient start |

### B. Lavender Background Colors
| Token | HEX | Usage |
|---|---|---|
| `mainLavender` | `#F7F2FF` | Main app canvas, soft screen backgrounds |
| `lightLavender` | `#F0E6FF` | Decorative ambient glows, secondary chips |
| `softLavender` | `#F5EEFF` | Subtle surface containers, inactive chips, grouped panels |
| `lavenderCard` | `#F3EAFF` | Tinted lavender callout cards, active navigation pill indicators |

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
| `primaryBorder` | `#E5E1EA` | Default input borders, subtle dividers |
| `lightLavenderBorder` | `#DCC9F4` | Card outlines, secondary button borders |
| `activePurpleBorder` | `#8B45D8` | Focused input borders, selected tiles & OTP boxes |

### F. Official Gradients
- **Primary Gradient:** `#A855E8 -> #8B45D8` (Primary CTA buttons, brand shield emblem)
- **Deep Gradient:** `#9654D8 -> #673AB7` (High-emphasis accents and headers)

### G. Functional Emergency SOS Red (Strictly Non-Decorative)
| Token | HEX | Usage |
|---|---|---|
| `emergencySos` | `#E53935` | SOS trigger, active emergency banner, critical errors only |
| `emergencySosDark` | `#C62828` | Active SOS pressed state & high-contrast error text |
| `emergencySosSoft` | `#FDEDED` | Emergency alert banner background |

---

## 2. Strict Theme Standardization Rules

- **Single Unified Identity:** Both Android (`SafeHerTheme`) and iOS (`SafeHerApp` with `.preferredColorScheme(.light)` and `.tint(SafeHerTheme.primaryPurple)`) enforce the light Purple-Lavender-White theme across every screen. Black/dark-mode backgrounds are disabled.
- **No Off-Brand Decorative Colors:** No green, blue, cyan, orange, yellow, or pink decorative brand themes. Non-emergency status indicators map cleanly into the approved Purple-Lavender hierarchy.
- **Platform Exceptions Preserved:** Official `SignInWithAppleButton` adheres to Apple HIG `.black` styling on light backgrounds; Android `Continue with Google` retains the authentic Google `G` emblem on a crisp `#FFFFFF` surface; native geographical map layers retain accurate cartography.

---

## 3. Spacing, Radii & Touch Targets

| Token | Value (`dp` / `pt`) | Usage |
|---|---|---|
| `spacingXS` | `4` | Tight icon-to-label gap |
| `spacingSM` | `8` | Chip spacing, compact list separation |
| `spacingMD` | `12` | Input stack gap, card internal item spacing |
| `cardPadding` / `sectionSpacing` | `16` | Standard card padding & vertical section gap |
| `spacingXL` | `20` | Primary form container padding |
| `spacingXXL` | `24` | Screen outer margins & major header spacing |
| `radiusSmall` | `12` | Chips, badges, secondary buttons |
| `cornerRadius` | `16` | Inputs, primary CTA buttons, standard cards |
| `radiusLarge` | `22` | Prominent brand emblem & auth card containers |
| `radiusExtraLarge` | `28` | Bottom sheets & hero banners |
| Minimum Touch Target | `48` (Android) / `44`–`52` (iOS) | All interactive buttons, auth CTAs, and footer links |
