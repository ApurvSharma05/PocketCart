# Amazon Now feasibility on <test-device>

Android 13, API 33, 1080 × 2400 at 480 dpi. Tested Amazon India 32.21.0.300 via authorized USB ADB and UI Automator. After reconnecting USB, Amazon held focus without a SecurePay change by the developer. No raw hierarchy or screenshot retained. Scrolled and inspected multiple product sheets. No shared cart or address edits.

| Question | Status | Observations |
|---|---|---|
| Names | Verified | Visible buttons say View details for followed by title. Hidden and clipped rows also exist. |
| Prices | Partially verified | Product sheet showed ₹95 and ₹100 plus a unit price. Require confirmation. |
| Variants | Partially verified | Sheet showed 200 g. Other pack formats need tests. |
| Add, plus, minus | Verified | Separate sheets exposed Add to Cart or Increase quantity and Decrease quantity. No cart control was pressed. |
| Product association | Partially verified | Individual sheets gave a title with Add or quantity controls. Listing title button had no accessible paired Add. Avoid positioned Add controls. |
| Now foreground | Partially verified | MainActivity with Amazon Now Logo and WebView. Logo disappears on detail sheet. Require recent Now context there. |
| Overlay | Verified | Android showed a 168 px accessibility overlay. It opened Pocket Cart, remained on scroll and disappeared outside Amazon. |
| Shared count | Partially verified | Footer reported items and amount. Positive state detected by the installed app. Absence cannot prove empty. |
| Location | Partially verified | Header offers address text. No evidence of final destination. Use manual comparison and avoid collecting full addresses. |
| Product opening | Requires physical testing | Details tap worked. No validated product URI. |
| Assisted transfer | Unsupported | No verified safe automatic transfer. Use guided manual checks. |
| Share links | Partially verified | Share product label appeared after loading. Payload unverified. |

Do not infer Amazon state from regular shopping. Accessibility labels may change with locale, scrolling or updates. Keep manual paths available.


## Automatic move follow-up
Partially verified. The search form offers a Show all results control, a query-specific heading and View details for buttons. A returned result can be checked against the detail sheet. The cart preview exposed name, pack and quantity in a common row with Decrease quantity and Increase quantity. An unavailable row contributed to the footer total, so count alone is insufficient. View/Change identifies the location button. Its text is compared in memory and never logged. The approved batch uses these observations. Actions through AccessibilityService still need live validation and manual emptiness confirmation. No verified empty-cart indicator or atomic transfer exists.
Verified the accessibility search-only flow on three saved items. Amazon WebView acknowledged clicks without activating search, so navigation uses gestures inside verified node bounds for the search box, query results command and product image area. Cart writes remain limited to labeled Android actions and are unverified. No gestures are issued for cart changes.
