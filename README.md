# Pocket Cart

A personal Android cart for Amazon Now India. No extra account or Internet permission. Optional accessibility can search Amazon Now and add reviewed products. Items, preferred label, checklist state and bubble position stay in private app preferences. Android backup is disabled. Uninstalling deletes local data.

## Use

1. Tap Set my address. Save a recognizable label that you can compare with the full Amazon address.
2. Tap Add product or Type a product name. Only name and quantity are required. Use the same spelling and pack to merge duplicates. The most recent entered price applies to merged units. Unpriced rows are excluded from the estimate.
3. Optional floating cart settings opens Android Accessibility. Enable Pocket Cart under downloaded services only if comfortable granting screen access. Disable there to revoke. No separate display-over-apps permission is used.
4. On recognized Amazon Now screens drag the green button or tap it to open Pocket Cart. Tap + Add beside the product you want. Each tap saves one locally, even when the shared cart has items. Use Edit details first to correct the size or price. Use − and + to adjust the quantity. Tap View my cart for only the products you saved. Listings may omit pack and price. Open a product detail sheet for additional candidates. If detection fails use manual entry or share plain text to Pocket Cart. No link is opened automatically.
5. Amazon’s native Add changes the shared cart. Use the green button to save locally.

## Add all to Amazon (experimental)

1. Open the top of Amazon Now home with the delivery location visible. Tap the green cart, then Move to Amazon. Set your local address label if needed.
2. An occupied cart blocks moving. Check matches only can search without adding. If the shared cart is empty, choose Check products. Amazon may retain these searches.
3. Keep Amazon in the foreground while Pocket Cart searches each name. Review the proposed packs and prices. Check that Amazon is empty and your address matches. A missing badge does not establish emptiness.
4. Tap Add all to Amazon once to authorize the batch. Review expires after 90 seconds. The service searches again, checks names and sizes, adds one unit and verifies cart rows before increasing quantities. Stop cancels further actions. Amazon changes already submitted remain.
5. Review the actual cart, availability and address manually in Amazon. Only you place the order. If interrupted, inspect Amazon before trying again. No automatic resume, removal, replacement, checkout or payment.

Only exact matches on supported English screens are eligible. A different layout, missing item, ambiguous pack, changed price, extra row, unavailable pack, cart too long to verify, timeout or location change may stop the move. The service cannot lock the shared account or detect every race. Some items can be added before a stop. See TEST_RESULTS.md for unverified live behavior.

## Manual fallback

Open Pocket Cart from a fresh Now listing to use any visible count. A positive count blocks starting. Missing information always needs manual verification. If occupied, wait. No shared products are moved or removed. Address changes require checking availability again.

Tap Move to Amazon and choose Manual. Start only after checking the live cart is empty and the address matches. Copy name and open Amazon copies the displayed name and size to the system clipboard. Paste it into Now search, choose the matching pack and add the quantity yourself. Tap the floating button again, then I added this item. Check the running list before continuing. Back to my list leaves your saved items intact. Nothing is removed from Amazon. Reopen Pocket Cart to compare every product, variant, quantity and address. If anything unexpected appears, stop. A shared account can change at any moment. Check again just before placing the order yourself. Return to the checklist and tap I placed the order to choose whether to clear the local list. Editing the cart or label exits the checklist.

## Build and install

Open this folder in Android Studio or use PowerShell with JDK 21, SDK platform 35 and Build Tools 35.0.0. Gradle 8.11.1 is pinned with a checksum. The scripts recognize this laptop’s local tools and support JAVA_HOME and ANDROID_HOME. The first build requires network access for dependencies.

```powershell
.\build.ps1
.\install.ps1
```

With multiple devices specify -Serial on install.ps1. Use -Adb to override the platform-tools executable. The debug APK is app/build/outputs/apk/debug/app-debug.apk. Run .\gradlew.bat testDebugUnitTest for JVM tests. The app targets API 35 and requires API 26 or later.

See FEASIBILITY.md and TEST_RESULTS.md for coverage. The service only receives events for Amazon India. It checks for known English labels, may miss other layouts, and uses bounded taps on identified search and product controls. Cart actions use labeled accessibility controls only. Recognition cannot guarantee separation of Amazon’s server-side cart, live availability, or the final delivery address.




Recipient check. This personal build requires AllowedUser at the start of the current recipient field for an automatic move. Missing or different names block it. Pocket Cart cannot set the recipient or control checkout. Check the full name and address on the final Amazon screen.
