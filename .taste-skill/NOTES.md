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

Historical revision: the stage photo and its shading drawable were removed from the project and APK in the search/profile cleanup below. The credit is retained here only as the history of the previously used asset.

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

## Ticket zones extension

- Added Festival, Tribune, and VIP selection on the concert detail screen. Native vector diagrams and the accessible chip choices share one selection state; selection survives activity recreation.
- Arena/stadium venues use a rounded stadium bowl; other venues use a rectangular concert-hall floor plan. These are illustrative zone schematics, not official venue plans or individually numbered seat assignments.
- All zones retain the concert's API price and share its existing total stock. No zone capacities or price multipliers are invented. The purchase action requires both a valid quantity and a selected zone.
- SQLite schema version 3 adds the nullable Zone column to the original Transaction table. Existing required fields stay intact. Upgrades from versions 1 and 2 preserve accounts and orders; old orders display General admission. Quantity update/cancellation preserve the selected zone and the existing stock accounting.
- Selected zones appear in the wallet, order sheet, checkout total label, and purchase confirmation. Existing authentication, OTP/SMS, Volley catalogue caching, search, venue Google Maps, and profile features are retained.
- Verification: build successful, lint 0 errors (warnings remain). Five tests for zone selection, database persistence/migration, and collapsing detail passed; wallet/profile actions and the complete discovery/search/purchase/update/delete flow also passed. Zone selection and purchase passed again on 320dp/font scale 1.15. Emulator display settings were restored.
- UI screenshots: screenshots/ticket-zones and screenshots/ticket-zones-compact. Preview: screenshots/zone-layouts-preview.png.

## Zone selection visual revision

The user requested a redesign based on researched ticketing interfaces. References inspected:

- Ticketmaster interactive maps by Helen Te: https://helenteportfolio.com/maps
- Ticketmaster's map interaction guidance: https://help.ticketmaster.com/hc/en-us/articles/9786899270545-What-is-the-interactive-seat-map-and-how-do-I-use-it
- Event Mobile App by Lance Mack: https://www.behance.net/gallery/159821395/Event-Mobile-App

Adapted the use of sector shapes, architectural aisles, visible stage orientation, and a separate selected-option summary. No reference images are embedded in the app. The native map now uses a segmented stadium bowl or side/rear concert-hall seating banks, row texture, a thrust stage, and gold selection highlights on the existing midnight palette. Rows are illustrative texture, not separately reservable seats or availability states.

Zone choices are accessible full-width radio cards with descriptions, replacing the small chips. The map and radio selection remain synchronized. Aspect-ratio measurement preserves diagram and text proportions across screen widths. Existing zone storage, price, total stock, quantity validation, and order logic are unchanged.

Verification: build and lint passed without errors; native zone selection/persistence/purchase tests passed on normal and compact 320dp screens with font scale 1.15. Screenshot review confirmed non-truncated option descriptions. Display overrides were restored. Screenshots: screenshots/zones-redesign and screenshots/zones-redesign-compact. Preview: screenshots/zones-redesign-preview.png.

## Purchase session repair and lighter zone rendering

The emulator's saved session referred to a user absent from its SQLite Users table. The foreign key correctly rejected the purchase. Login, home entry, detail entry, and the purchase action now validate the saved user against SQLite and redirect expired sessions to login. Existing account and order data are preserved. Disabled purchase buttons also explain whether a zone or quantity is needed.

VenueZoneView caches a bounded raster of the native diagram, refreshed only for size, layout, selection, or font-scale changes. Ordinary redraws use one bitmap draw. Seat texture is precomputed and batched; hit regions and label typeface are reused. Both diagram variants and accessible radio alternatives remain interactive. Screenshots: screenshots/zones-cached-stadium.png and screenshots/zones-cached-hall.png.

Verification: debug APK and instrumentation APK assembled, lint completed without errors, and 8 emulator instrumentation tests passed. Coverage includes missing/restored accounts, account deletion before checkout, SQLite persistence and migrations, both map layouts, zone taps and recreation, purchase/stock/update/delete flows, search, and collapsing-header accessibility. Both cached-map screenshots were visually inspected. No timing benchmark or physical-device frame-rate claim is made. The updated APK was installed in place; login is required after the expired session and isolated test sessions are cleared.

## Search and profile collection cleanup

Checked the assignment DOCX Home Section and Profile Section and the materials/criteria PDF. Saved concerts are an additional feature with no required location. The mandatory Home catalogue, transaction actions, read-only username/email/phone and logout remain.

Followed the existing accent-ladder direction and midnight/ivory/gold brand. Profile answers: which shows did I save, where are my tickets, and what are my account details? The compact artist-poster collection is the product-specific element. The ticket wallet action and two booking totals stay in the header, saved concerts have open/remove/Undo actions and an Explore empty state, and account details use aligned label/value rows. Removed the Home Saved filter. Saved IDs are stored in per-user local preferences so collections survive process restarts.

Search has a plain ivory header and a quiet filled search field; its non-floating placeholder, clear action, filters, keyboard behavior and result states remain. Deleted stage_live.jpg and the now-unused bg_stage_shade.xml. Checked the built APK contains neither resource.

Verification: build and lint passed. The updated search/save/open/remove/Undo/recreation/booking/update/delete/profile/logout flow passed on 411dp/font 1.0 and 320dp/font 1.15. Wallet/profile navigation and collapsing-header tests also passed. Native emulator screenshots were inspected instead of the skill's web-only inspector. Both saved collection and bottom profile actions remain readable at compact width; the final actions clear the floating dock at the end of the scroll. Test scrolling explicitly targets content to avoid sending gestures/clicks into the overlaid navigation. Emulator display and font settings were restored. Screenshots: profile-saved.png, search-plain.png, profile-actions.png and their compact variants.

## Standalone saved collection for larger libraries

Replaced the embedded profile list with a fixed-height shortcut and count. Home also has a labeled Saved action, so the collection is not accessible only through Profile. The three required bottom-navigation sections remain intact.

SavedConcertsActivity has a fixed search/sort header above a full-height RecyclerView, with no enclosing ScrollView. ListAdapter/DiffUtil recycle off-screen rows and update changed rows instead of laying out the entire collection in Profile. Search covers title, artist, city and venue; sort choices are concert date, artist name, lowest price and highest price. Query and sorting survive recreation. Search/sort changes scroll to the first result after the new list commits; returning from a detail preserves the existing view. Remove/Undo, empty collection exploration, and no-match reset remain available. Home/Profile and collection system-bar icon contrast is reapplied when resumed.

Kept the existing accent-ladder direction and brand. The collection's question is which saved show to find/open next; the profile's job is account information and short links, with no growing concert list. All large-library test data is isolated to temporary test users and removed afterward.

Verification: debug build and lint passed. The 120-concert collection test passed on normal 411dp and compact 320dp/font 1.15, covering bounded attached row count, long scrolling, search, sort, activity recreation, detail navigation, remove/Undo, empty search reset, per-user separation, and both entry points. The updated full search/booking/update/delete/profile/logout flow passed separately. Native screenshots in screenshots/saved-collection and screenshots/saved-collection-compact were inspected; no web inspector applies to this Android XML UI. Display/font overrides were restored. The checked APK was installed in place without clearing app data.

Latest navigation preference: removed the Saved action from the Home header and its click listener. The standalone collection is now opened through Profile only. The existing large-collection test retains its Profile entry check; the former Home shortcut check was removed.
