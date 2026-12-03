# ConcertX UI pass

## Scope

Native Android Kotlin/XML app. Preserve the login's indigo, amber, ticket-paper surfaces, and Android sans-serif family. Apply the design-taste-frontend app-screen workflow to the existing Android project. SQLite work and Maps integration are deferred at the user's request. Existing authentication, SMS, and database code is unchanged.

## Design decisions

- Chosen direction: accent-ladder. Keep the existing brand palette and type, as requested; the login's indigo shell overrides the skill's default palette restriction. No redraws.
- Screen question: which concert should I see, and how do I book the right quantity?
- Product identity: the three supplied LANY, NIKI, and Tulus images, concert details from the assignment JSON, and the existing paper ticket metaphor.
- Home uses an artwork carousel, a city/saved filter, a real catalogue count, price/stock sorting, and a scannable RecyclerView catalogue.
- Poster captions sit outside the artwork. The detail screen preserves the full supplied poster with fitCenter.
- The detail screen keeps the total and purchase button visible while the rest scrolls. Invalid quantities keep purchase disabled and show an inline explanation.
- Transaction controls use separate rows for quantity and actions. Editing clears field errors immediately so error popups cannot cover Update.
- Profile uses read-only fields and totals computed from the current user's transactions. Removed invented membership tiers and the static QR/gate claims from order summaries.
- System bars, dialogs, chips, navigation, and night-mode rendering use the same brand. Auth forms and quantity presets remain scrollable or wrap on small screens.

## Source data and boundaries

The in-memory concert fixture matches this assignment source:
https://gist.githubusercontent.com/axelkrnwn/31139c9cfee4aca4acee3a36907a8c7e/raw/f4be1d6783d4331363e92b1bc450bf77259ea07c/concertx.json

There are three concerts with IDs 1/2/3, prices Rp 1,500,000 / 950,000 / 450,000, and initial stocks 200/150/100. ISO dates remain as supplied by the JSON and are formatted for display. The LANY artwork says October 30 while the JSON says October 29; keep the assignment data unchanged. Dates are historical relative to this task; the UI does not invent new dates or claim they are upcoming.

Artist images in drawable-nodpi are copied unchanged from the supplied asset folder.

## Stage photography revision

The user requested more visual impact and internet-sourced stage imagery. Home now uses an immersive stage photograph with readable photographic shading, amber discovery and saved-show actions, and an indigo ticket carousel with a live page count. Profile and My Tickets carry the same stage image in their headers. Artist photos remain the supplied assignment assets.

Additional asset: `app/src/main/res/drawable-nodpi/stage_live.jpg`

- Photo: Crowd enjoying a concert with purple stage lights
- Photographer: Nicolas Flor (displayed as Nicolás Flor on Unsplash)
- Source: https://unsplash.com/photos/crowd-enjoying-a-concert-with-purple-stage-lights-0AhdUvf4tVA
- License: https://unsplash.com/license
- Download: https://images.unsplash.com/photo-1768054485751-bab2eda850b8?auto=format&fit=crop&fm=jpg&q=85&w=1600
- Used as atmospheric brand photography, not as a photograph of any of the three listed artists or venues. Bundled locally so it does not require network access at runtime.

Search regression: Material's floating hint caused the reported placeholder to move on focus. Disable hint animation/floating behavior with `hintEnabled=false` and put the hint on EditText. Home opens Search with input focus; keyboard Search saves the term and dismisses the keyboard; long histories scroll horizontally and hide while typing. The clear icon restores the list and the in-field placeholder.

Stage revision verification: assembleDebug, assembleDebugAndroidTest, and lintDebug passed with no lint errors. The extended UI flow passed on 411dp/font 1.0 and 320dp/font 1.15, including single-tap search focus, non-floating hint assertions, IME Search, clear-icon reset, discovery CTA scrolling, all previous search/booking/update/delete/profile checks, and compact auth scrolling. Native screenshots are in screenshots/stage and screenshots/stage-compact. Emulator size/font settings were restored.

Concert orders, stock changes, and saved concerts still use the existing in-memory repository. Runtime Volley retrieval and SQLite persistence are not implemented by this UI pass. Session loss/process death can discard concert orders. Existing login/register SQLite and SMS/OTP logic are outside this change and were not exercised with real SMS.

## Verification

Use Android instrumentation and native screenshots instead of the skill's browser/CSS inspector, which cannot inspect native XML views. Screenshot files live under screenshots/; the UI flow test lives in app/src/androidTest/java/com/example/concertx/ConcertUiFlowTest.kt.

The flow checks city filtering, price ordering, saved concerts, filter restoration after recreation, case-insensitive partial artist/city search, empty/reset states, quantity boundaries, subtotal arithmetic, purchase, inline update validation and recovery, cancellation confirmation, stock restoration, profile values, logout confirmation cancellation, and auth-screen rendering.

Build and Android lint commands:

    gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug

Instrumentation can run directly through adb when Gradle's host test runner dependencies are unavailable offline:

    adb install -r app/build/outputs/apk/debug/app-debug.apk
    adb install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
    adb shell am instrument -w -r -e class com.example.concertx.ConcertUiFlowTest com.example.concertx.test/androidx.test.runner.AndroidJUnitRunner

Lint has no errors. Existing warnings include hardcoded strings/localization and unused legacy resources. The existing SDK 37.1 / AGP 9.0 compatibility warning remains; dependency versions supplied in the workspace are unchanged by this UI pass.

Final results: build successful; lint 0 errors / 253 warnings; full UI flow passed on both 411dp (font scale 1.0) and 320dp (font scale 1.15). Actual swipe scrolling also verifies access to Register on a compact login screen. Emulator size and font scale were restored after the compact check. Supplied artwork files are SHA-256 identical to the bundled copies.
