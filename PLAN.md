# Pocket Cart implementation plan

Build a private Kotlin cart for one Android device. Keep all Amazon interactions under the shopper’s control. Use the parent Git repository.

## 1. Physical feasibility
- [x] Locate tools and check USB visibility with adb devices -l.
- [x] Verify authorized model, Android release, API, wm size, wm density and package via pm path.
- [x] On user-confirmed Now listings only, locally summarize UI Automator nodes without retaining raw dumps, addresses or screenshots. Compare product groups before and after scrolling. Record all twelve findings in FEASIBILITY.md. Never tap Amazon cart actions.
## 2. Cart
- [x] Configure Gradle Kotlin DSL and wrapper, app module and Android manifest. Test Cart.kt merge by identity and variant, quantity bounds, removal, unknown prices and exact paise totals in CartTest.kt.
- [x] Implement private persistence, disable backup and verify restart. Build MainActivity.kt with cart, entry and local address label.
## 3. Integration
- [x] Choose the least privileged approach supported by phase 1. Test visible item association, missing data and foreground transitions. Require selection on ambiguity and retain manual entry.
- [ ] Permission revocation during use remains untested. See TEST_RESULTS.md.

## 4. Checkout
- [x] Test checkout functions in Cart.kt against empty, occupied, unknown and changed carts, wrong location and new inventory checks in CartTest.kt. Require manual verification and final review. Never write to Amazon. Offer local clearing only after order confirmation.
## 5. Delivery
- [x] Run .\gradlew.bat testDebugUnitTest assembleDebug. Provide build.ps1 and install.ps1, verify APK install and launch via ADB. Exercise synthetic products, process restart and overlay on phone where permitted. Record outcomes and limits in TEST_RESULTS.md and README.md.


## 6. Optional automatic move
- [x] Inspect Now search and cart preview without changing the live cart.
- [x] Add read-only matching, explicit batch approval, exact product and cart checks, cancellation and manual checkout.
- [x] Verify automatic search on an unlocked phone. Live writes remain outside this test.

