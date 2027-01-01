# Test results

test Android phone (<test-device>), Android 13 API 33, 1080 × 2400, 480 dpi. Amazon India 32.21.0.300. USB ADB. Results span incremental debug builds.

## Automated

Gradle testDebugUnitTest and assembleDebug passed. 14 JVM tests, zero failures or skips. Cases cover add and duplicate normalization, price precision, variant and identifier separation, quantity limits, increment/decrement/removal, missing prices, title/pack/price candidates, count parsing, occupied and unknown carts, address and quantity changes, and final review decisions. These are synthetic checks, not server observations.

## Physical phone

- Passed installation and foreground launch. Empty cart and address setup visible. Add button height corrected from 72 to 144 visible pixels.
- Added synthetic milk at ₹32.50. Two increments and one decrement yielded ₹65 for two. ADB force-stop followed by a cold launch retained both. Duplicate merged to three at ₹97.50. Different pack label produced a second row at ₹130 total. The second injected label displayed as 1 instead of the intended 1L. The distinct-row check passed. Verify typed pack text before saving.
- Saved a temporary preferred label. Occupied cart choice showed the specified blocking message. Leaving the address unchecked blocked progression and requested a new availability check.
- Observed Now listing, scrolled, opened product sheets and inspected accessible names, pack, prices, quantity controls, Share and the occupied footer. No native cart control was pressed.
- User enabled accessibility. Overlay appeared and stayed visible during scroll. Opening the picker, choosing a product and saving locally produced a name matching a visible listing. One sample, not a general accuracy estimate. Positive shared count produced a warning and checkout stopped. All test products and temporary label removed.
- Fixed stale overlay above Pocket Cart. Verified absence over the panel and launcher. Dragged overlay, returned to Amazon and confirmed position persisted. Occasional missing overlay during navigation. Scroll or return to Now if needed.
- No app crash observed. Force-stop recovery tested, not an induced crash.

## Unverified

Phone reboot, OEM process killing, accessibility revocation during use, other devices or locales, full coverage of sensitive transitions, actual Amazon share payload and links, precise multi-variant capture, image extraction, and real checkout. Separate overlay permission is not requested. A plain-text share launch was attempted but the resulting form was not verified. No live addresses, payments, orders or Amazon cart edits tested. Concurrent changes are simulated. Pocket Cart cannot continuously monitor or lock Amazon checkout.

## First release
After adding bounded retries, the overlay remained visible on the tested product sheet, opened the cart with the picker, and reappeared on return to the listing. Verified zero local products. Debug signature verified with apksigner. Installed and built APK SHA-256 matched 298459519AA24CC7AD22B63C9918A764987A674F9C9ECA7F28514235A04FF4CD.


## Updated Add and Move flow
14 JVM tests passed including local saving while occupied, missing pack handling and transfer progress bounds. On the phone with an occupied Amazon Now cart, the floating button opened a product list. Fixed a zero-width button issue and verified 444 × 156 px Add buttons. A single tap created one local row. Plus increased its quantity to two. View my cart filtered the list. Move to Amazon opened the blocking dialog. Removed the test row and verified zero local items. The actual empty-cart transfer and clipboard-to-search flow were not exercised against the live occupied account.

The installed APK matched SHA-256 915E7FC664321155F0B69A249778AC9AA6EA792FD3659DC1D2E481AA7B47A14F. Signature verified.

## Latest release — automatic batch adding (experimental)

25 local JVM tests passed (14 CartTest, 11 MoveTest), including a simulated two-product batch with a quantity increase, resolving an unknown pack, same-count substitution, ambiguous matches, price and location changes, late additions, out-of-stock state, read-only preview while occupied and no repeated Add when an update is delayed.

On the physical device, ADB navigation verified the Amazon Now search and results for Amul Fresh Paneer, and the cart preview exposed row quantities. The search can appear in recent searches. The existing shared cart was occupied. No live cart write was attempted. The phone then locked. ADB installed the new build and returned OK for launch. The service was bound. The actual service search, review dialog, Stop control and live transfer have not been validated on an unlocked device. No claim of end-to-end success. No purchase, payment, address change or live item edits.

Debug signature verified and installed APK hash matched 383875CDA04F06E98CC40D24D080137FF63DDD8697A977077EF7A607E29E69A3.

## Latest physical test — search only, 28 December 2026

Passed on <test-device> using Check matches only. The final run took approximately 42 seconds. Pocket Cart submitted three saved queries and opened four detail sheets. It distinguished the requested 1 L pack from a 500 ml pack sharing its title. The next two items each matched once. The search returned to Now home and reached the preview completion state. Test diagnostics include stages, booleans and counts, not product names or addresses. Searches may appear in Amazon history.

Before and after, the Amazon footer (five items and displayed total) matched exactly. All three local rows matched exactly. No shared cart write, quantity change or checkout was performed. This compares the Amazon summary, not the entire server-side cart. Actual automatic adding, quantity changes, Stop during a write and checkout remain untested.

26 JVM tests passed, zero failures. The installed debug APK passed signature verification. SHA-256 matched 8016A1A3E4E3F3E3565CE2425623B3A5CF9BD5F2D730CA5750E208630F98E612.
Recipient guard update. 27 JVM tests passed, including approved, wrong, missing, ambiguous and partial recipient names. Opened the installed panel over an occupied Amazon Now cart with a mismatched recipient. Both warning rows rendered. No transfer or address selection. Installed APK SHA-256 matched 089925E8AF1199F53C58BCBB87FD4FD1711B1A77C8338C9611CBB5DAC9039998.
