# Google Stitch screen audit

- Project: [Technology Eshop canvas](https://stitch.google.com/projects/15023344260231604883)
- Project ID: `15023344260231604883`
- Audited: 2026-11-13
- Source of truth: [`frontend-google-stitch-prompt.md`](./frontend-google-stitch-prompt.md)

Only a real Stitch screen with its own screen ID is marked **Generated**. A state shown inside another
screen is not counted as a separate screen.

## Customer screens

| ID | Screen | Stitch screen ID | Status |
|---|---|---|---|
| C01 | Trang chủ storefront | `af35d5598c28468d985586a533f7b30a` | Generated, implemented |
| C02 | Catalog / kết quả tìm kiếm | `25ad2959f7674fe8b3e547afa90b58ad` | Generated, implemented |
| C03 | Category landing: Bàn phím | `38c9af7d2a4a406e89a3ad4a9df84df2` | Generated, implemented |
| C04 | Brand landing: Keychron | `7e13892da9bd449b953cc9cbf08d71a9` | Generated, implemented |
| C05 | Product detail | `5d910a2d776148399dd912e67a156599` | Generated, implemented |
| C06 | Search autocomplete overlay | `a0f09f49d404448fb9c6d3545fb7a68f` | Generated, implemented |
| C07 | Đăng nhập Keycloak | `0a9db0e9c3644a05a852a1a2fe708fa9` | Generated; shared Keycloak login theme implemented |
| C08 | Đăng ký tài khoản | `b4b4ad9448544a49935d1e940a2c5ead` | Generated; shared Keycloak login theme implemented |
| C09 | Quên và đặt lại mật khẩu | `224b269131c44ab89229a0d755a8d521` | Generated; shared Keycloak login theme implemented |
| C10 | Xác minh email và MFA/passkey | `2610ce9036cf457891f21f39891f3bdc` | Generated; shared Keycloak login theme implemented |
| C11 | Giỏ hàng | `b7b684e569964d3da0d6cd1e78a81e08` | Generated, implemented |
| C12 | Checkout: kiểm tra giỏ hàng | `7548de62e76544ee96f6ab43f8b40fed` | Generated, implemented |
| C13 | Checkout: địa chỉ giao hàng | `bc8ad25488434325b9df5604d391d883` | Generated, implemented |
| C14 | Checkout: review và payment method | `b224b9a0d92f43a8aa2af70947527157` | Generated, implemented |
| C15 | Đang tạo đơn / Saga processing | `9bdec30e8b3c4b9e962131eb47dd8786` | Generated, implemented |
| C16 | Braintree secure checkout | `967cbffbfd3d4e91bdcf49e37a976458` | Generated, implemented |
| C17 | VNPay redirect / return verification | `f9421140834f41a69b6de0ca016a4a46` | Generated; safe browser-return verification implemented |
| C18 | Kết quả thanh toán | `e163386df3004f459f62f741019207d8` | Generated, implemented |
| C19 | Đặt hàng thành công | `83e4cffb17d6497484d8a696e59049c3` | Generated, implemented |
| C20 | Tổng quan tài khoản | `ee2aafb2c4c24dfc97c74b822a7ed988` | Generated, implemented |
| C21 | Danh sách đơn hàng | `e439f1ff8a8f410c92bcfbfa32c2917b` | Generated, implemented |
| C22 | Chi tiết đơn hàng | `afbef1addef0418fa5e4fc4863b2561a` | Generated, implemented |
| C23 | Hồ sơ và bảo mật | `5e2320abeff9410f87b46aea21024570` | Generated, implemented with truthful Keycloak boundary |
| C24 | Auth/error và access states | `ddea54fc2a084d6fb378ebf3f3f3d723` | Generated, implemented |
| C25 | System states | `176c5607123f4920ac1329f0ed37ef89` | Generated, implemented |

## Back-office screens

| ID | Screen | Stitch screen ID | Status |
|---|---|---|---|
| A01 | Admin dashboard | `4d7b07ce69c54140b33e231b7de1df1b` | Generated, implemented |
| A02 | Product management list | `3235b7f9d29c4e668ff22e5fb63f6e38` | Generated, implemented |
| A03 | Create product wizard | `464a68b20d494e9798691c1eafd54009` | Generated, implemented |
| A04 | Edit product | `3366c081da5e4154844a2edf7b76de65` | Generated; ACTIVE hydrate implemented, admin detail API gap noted |
| A05 | Product media manager | `4567464b3b44477fa8b7dc2e65bbb19e` | Generated, implemented |
| A06 | Brand management | `57d6736b3d144e55995b457faff6f1e7` | Generated, implemented |
| A07 | Category management | `06f6a3320cce4e499793aa65c8924179` | Generated, implemented |
| A08 | Catalog projection maintenance | `2d63a82635eb428e803224725a10ea2a` | Generated, implemented |
| A09 | Inventory overview | `384a313989434c67b4039bf2e03cc249` | Generated, paged inventory read model implemented |
| A10 | Stock adjustment | `8f98baf758384e8190325ba3e0b02d36` | Generated, implemented |
| A11 | Stock ledger | `764fd3f709a346f3bff3ecfca9abb065` | Generated, implemented |
| A12 | Reservations monitor | `5571a68d791c4ddab6f9abc00bacd061` | Generated, filter/list and audited manual release implemented |
| A13 | Orders operations list | `8f8d0365c6ff4b61b04fd1fe25fcdf36` | Generated, admin read model implemented |
| A14 | Admin order detail | `0b7e3c6270594cefa24e71a331ceb5e0` | Generated, detail and force-cancel recovery implemented |
| A15 | Order projection maintenance | `aaed9166e21b4c05bcd48b8f8b4427e4` | Generated, implemented |
| A16 | Payments list | `b71367ca0ba643b2b403817fa6628659` | Generated, filterable payment read model implemented |
| A17 | Payment detail / provider verification | `fdfb635acc574a56af1481c721cbdf11` | Generated, detail/refund history and VNPay provider query implemented |
| A18 | Refund workflow | `04d64add620546c595982d308cf77394` | Generated, refundable balance validation and refund command implemented |
| A19 | Payment reconciliation queue | `af119828e2be41bf847b7a06fd9ccbc5` | Generated, stale pending queue implemented |
| A20 | Notification deliveries | `e379d1893a0a40f08e10e7c59d6def98` | Generated, redacted list/stats read model implemented |
| A21 | Notification delivery detail | `116fb2885ed44faab416bf9aba9a3418` | Generated, redacted detail and DEAD-only retry implemented |
| A22 | Technical operations overview | `624bcaf3665747918b4ba02f75fde615` | Generated; secured operations aggregate API gap implemented |
| A23 | Back-office authorization states | `0708bd3dce1e445b8873f067aa23905f` | Generated; fail-closed route gate implemented |

## Implementation mapping

- Stitch is a visual specification, not source code to paste unchanged.
- Shared storefront shell, status badges, product cards, skeleton/empty/error states and form fields
  are implemented once and reused across screens.
- `C06` is a header overlay component, not a standalone application route.
- Keycloak owns `C07–C10`; the storefront supplies branding, callback and error surfaces.
- Payment browser returns never establish final success; server-authoritative payment/order state does.
- Braintree Hosted Fields remain provider iframes. The frontend and backend do not receive PAN/CVV.
