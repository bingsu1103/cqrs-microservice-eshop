# Frontend implementation plan — Next.js storefront và back-office

Ngày lập: 2026-11-13. Cập nhật kiểm chứng: 2026-11-15.

Trạng thái: **IMPLEMENTED / RUNTIME VERIFIED** cho storefront, account, checkout và back-office
trên môi trường local. Braintree Sandbox Hosted Fields đã nối đầy đủ nhưng provider E2E vẫn cần ba
credential sandbox thật trong local environment; không được thay bằng fake provider hoặc secret commit.

## 0. Snapshot hoàn thành và API coverage — 2026-11-15

- 47 App Router route được production build; public catalog, cart, checkout, account và toàn bộ nhóm
  admin Catalog, Inventory, Orders, Payments, Notifications, Operations/Observability đều có screen.
- Browser chỉ gọi BFF. API client có timeout, CSRF, idempotency key, Problem Details, correlation ID,
  Zod response parsing và không retry mutation mù.
- TanStack Query, query-key factory, invalidation, skeleton/loading/error/empty state, React Hook Form,
  role-aware protected route và module navigation đã được áp dụng.
- Inventory dùng bảng phân trang Catalog-driven, merge batch stock theo SKU; SKU chưa khởi tạo hiển
  thị tồn kho 0 và điều chỉnh lần đầu tạo ledger. Không yêu cầu người dùng tự gõ UUID.
- Customer order tabs lọc và phân trang từ backend; cart hỗ trợ xóa từng dòng và xóa toàn bộ; badge
  giỏ hàng đọc từ API thật.
- Checkout chỉ hiển thị Braintree Sandbox vì Payment Service dùng một provider cấu hình toàn cục.
  VNPay adapter/callback vẫn được giữ để có thể bật lại bằng cấu hình, nhưng không còn là lựa chọn UI giả.
- Static asset của output standalone được đóng gói tự động sau build; lệnh start nạp `.env.local` nếu
  tồn tại. Issuer Keycloak của BFF và Gateway phải dùng cùng hostname (`localhost`) để JWT hợp lệ.
- Smoke test bằng session `demo-admin` xác nhận HTTP 200 cho operations overview, admin catalog
  products/brands/categories, inventory list/batch/reservations, orders, payments/reconciliation,
  notifications/stats, cart và customer orders.
- Các endpoint không có screen theo chủ đích: Inventory reservation create/release/confirm nội bộ do
  Saga/service gọi; VNPay IPN là callback của provider; public product-by-ID không dùng vì UI định tuyến
  theo slug. Đây không phải API người dùng/admin bị bỏ sót.
- Gate hiện tại: frontend 44 tests, coverage 89.24% statements và 90.12% lines, lint/typecheck/build
  đạt; backend reactor test đạt với PostgreSQL, MongoDB, Kafka, Redis và LocalStack Testcontainers thật.

Phần dưới giữ lại các quyết định kiến trúc làm chuẩn bảo trì. Các câu mô tả "chưa có" trong audit ban
đầu là baseline lịch sử trước khi triển khai, không phải trạng thái hiện tại.

## 1. Kết luận audit hiện trạng

Frontend hiện tại là một foundation tốt nhưng chưa phải một frontend implementation plan hoàn chỉnh.

Đã có và đã được kiểm thử:

- Next.js 16 App Router, React 19 và TypeScript strict;
- BFF Authorization Code + PKCE, Redis server session, HttpOnly cookie, refresh/logout;
- CSRF cho mutation, fixed-target BFF proxy và CSP/security headers;
- Braintree Hosted Fields sandbox page;
- lint, typecheck, Vitest coverage và production build gate.

Chưa có:

- TanStack Query, SSR prefetch/dehydrate/hydrate và query-key convention;
- cache ownership rõ giữa Next.js, TanStack Query, browser và BFF;
- API modules theo `api/{service-name}`;
- runtime validator cho request/response;
- form architecture và reusable controlled/uncontrolled fields;
- protected page/role route đầy đủ; `proxy.ts` hiện chủ yếu thiết lập security headers;
- product/category metadata, canonical, sitemap, robots, Open Graph và JSON-LD;
- design system, skeleton library, error/empty/loading state dùng chung;
- quy trình kiểm duyệt và chuẩn hóa code/UI xuất từ Google Stitch;
- customer/admin pages ngoài home, auth error và Braintree checkout.

Tài liệu này là plan thực thi cho toàn bộ screen trong
`docs/frontend-google-stitch-prompt.md`, không giới hạn bởi tiến độ backend hiện tại.

## 2. Nguyên tắc kiến trúc bắt buộc

1. Browser chỉ gọi Next.js BFF; không nhận hoặc tự quản lý access/refresh token.
2. Server Component có thể gọi Gateway bằng server-only transport sau khi xác minh session; không
   gọi HTTP vòng lại chính BFF của nó.
3. Backend và BFF vẫn là security boundary. Protected UI/ẩn nút không thay thế authorization.
4. TypeScript type không phải runtime validation. Mọi payload đi qua network phải được parse bằng
   schema.
5. TanStack Query chỉ quản lý server state phía client; không dùng thay local UI state hoặc form state.
6. Next.js cache chỉ dành cho public/shared data đã phân loại rõ. Không shared-cache cart, session,
   order, payment hoặc dữ liệu admin.
7. Không để Next cache và TanStack Query cùng làm owner không rõ ràng cho một dữ liệu mutable.
8. Mutation quan trọng dùng idempotency key ổn định trong suốt một logical attempt.
9. Output Stitch là visual specification và reference implementation, không merge nguyên khối vào
   production source.
10. Mỗi pattern loading, error, empty, form field, table và confirmation chỉ có một primitive chuẩn;
    feature được phép compose nhưng không copy lại logic nền.

## 3. Technology decisions

### 3.1 Thư viện dự kiến

| Mục tiêu | Lựa chọn |
|---|---|
| Server state | `@tanstack/react-query` v5 |
| Query lint rules | `@tanstack/eslint-plugin-query` |
| Runtime schema | Zod |
| Form | React Hook Form + `@hookform/resolvers/zod` |
| API mock dev/test | MSW; không đi vào production runtime |
| UI primitives | Radix primitives hoặc equivalent accessible primitives |
| Variant styling | Tailwind CSS + CSS variables + CVA; chốt qua một spike trước migration |
| Unit/component test | Vitest + Testing Library |
| Browser E2E | Playwright |
| Accessibility automation | axe trong component/E2E critical paths |

Không thêm Axios chỉ để có “interceptor”. Native `fetch` tích hợp tự nhiên với Next.js caching,
AbortSignal và Server Components. Interceptor sẽ là một middleware pipeline có type bao quanh
`fetch`.

### 3.2 Server Component và Client Component

- Mặc định là Server Component.
- Chỉ thêm `"use client"` cho interaction, browser API, TanStack hooks, form và provider.
- Không biến toàn bộ page/layout thành Client Component chỉ vì một button.
- Tách interactive island nhỏ, giữ catalog/product HTML chính trong server output để SEO tốt.

## 4. Cấu trúc thư mục đích

```text
apps/storefront-web/src/
├── app/
│   ├── (storefront)/
│   │   ├── page.tsx
│   │   ├── products/
│   │   ├── categories/[slug]/
│   │   ├── brands/[slug]/
│   │   └── search/
│   ├── (account)/
│   │   ├── account/
│   │   └── orders/
│   ├── (checkout)/
│   │   ├── cart/
│   │   ├── checkout/
│   │   └── payment/
│   ├── (admin)/admin/
│   │   ├── catalog/
│   │   ├── inventory/
│   │   ├── orders/
│   │   ├── payments/
│   │   ├── notifications/
│   │   └── operations/
│   ├── api/auth/
│   ├── api/bff/[...path]/
│   ├── robots.ts
│   ├── sitemap.ts
│   ├── manifest.ts
│   ├── opengraph-image.tsx
│   ├── error.tsx
│   ├── global-error.tsx
│   └── not-found.tsx
├── api/
│   ├── core/
│   │   ├── api-client.ts
│   │   ├── browser-transport.ts
│   │   ├── server-transport.ts
│   │   ├── interceptors.ts
│   │   ├── api-error.ts
│   │   ├── problem-details.schema.ts
│   │   ├── pagination.schema.ts
│   │   └── idempotency.ts
│   ├── auth/
│   ├── catalog/
│   ├── inventory/
│   ├── cart/
│   ├── order/
│   ├── payment/
│   └── notification/
├── features/
│   ├── catalog/
│   ├── cart/
│   ├── checkout/
│   ├── orders/
│   ├── payments/
│   └── admin-*/
├── components/
│   ├── ui/
│   ├── forms/
│   ├── feedback/
│   ├── skeletons/
│   ├── tables/
│   └── layout/
├── hooks/
├── lib/
│   ├── auth/
│   ├── cache/
│   ├── format/
│   ├── seo/
│   └── testing/
├── providers/
└── test/
    ├── fixtures/
    ├── factories/
    └── msw/
```

### 4.1 Quy ước mỗi `api/{service-name}`

```text
api/catalog/
├── catalog.schemas.ts       # Zod request/response schemas
├── catalog.types.ts         # z.input/z.output inferred types
├── catalog.endpoints.ts     # path builder, không fetch
├── catalog.keys.ts          # query-key factory
├── catalog.options.ts       # queryOptions/infiniteQueryOptions
├── catalog.mutations.ts     # mutation options + invalidation policy
├── catalog.server.ts        # server-only cached/uncached access
├── catalog.client.ts        # browser BFF access
├── catalog.mappers.ts       # chỉ khi UI view-model khác transport DTO
└── index.ts                 # public exports có kiểm soát
```

Không import sâu xuyên module. Không đặt React component trong `api/`. API module không biết UI.

## 5. API client và interceptor pipeline

### 5.1 Hai transport, một contract

- `browserTransport`: gọi relative `/api/bff/api/v1/...`, dùng cookie session tự động.
- `serverTransport`: server-only, lấy session đã verify và gọi Gateway bằng bearer token.
- Cả hai dùng chung endpoint builder, Zod schema, error model và response parser.

### 5.2 Request interceptors

Thứ tự pipeline:

1. chuẩn hóa base URL/path và cấm absolute URL từ browser module;
2. gắn `Accept: application/json`;
3. chỉ gắn `Content-Type` khi thực sự có JSON body;
4. cấp `Idempotency-Key` cho checkout, inventory adjustment và refund;
5. lấy/gắn CSRF token cho browser mutation;
6. gắn client request ID nếu cần; BFF tiếp tục cấp correlation ID authoritative;
7. áp timeout bằng `AbortSignal.timeout` hoặc combine signal;
8. redaction policy cho log; tuyệt đối không log token, cookie, nonce thẻ hoặc PII body.

### 5.3 Response interceptors

1. nhận correlation ID, rate-limit và retry headers;
2. parse JSON theo content type;
3. parse success bằng endpoint Zod response schema;
4. parse error theo Problem Details schema;
5. map thành typed `ApiError` gồm status, code, detail, correlationId, retryAfter;
6. `401`: không retry loop; điều hướng login với safe `returnTo` ở browser;
7. `403`: trả access-denied state;
8. `409/412`: map optimistic conflict hoặc idempotency conflict;
9. `422/400`: map field/server validation;
10. `429`: tôn trọng `Retry-After`;
11. `5xx/network/timeout`: retry policy chỉ áp cho safe query; mutation mặc định không tự retry.

Token refresh tiếp tục nằm trong BFF `requireFreshSession`; browser interceptor không được đọc hoặc
refresh OAuth token.

## 6. Runtime validation và TypeScript

- Zod là nguồn type phía frontend: `type Product = z.output<typeof productSchema>`.
- Search params dùng schema coercion và default rõ ràng.
- UUID, ISO instant, VND integer, pagination và enum có reusable schema.
- Response schema strict ở field nghiệp vụ quan trọng; có chiến lược `.passthrough()` có chủ đích
  khi cần backward-compatible additive fields.
- Không dùng `as SomeResponse` sau `response.json()`.
- Không dùng `any`; boundary không biết type bắt đầu bằng `unknown` rồi parse.
- Form schema có thể reuse primitive nhưng không ép transport DTO thành UI form shape nếu UX khác.
- Mapper chuyển form model → request DTO; mapper phải có unit test.

## 7. Form architecture

- React Hook Form + Zod resolver cho form nhiều trường.
- Native `input`, `textarea`, checkbox đơn giản dùng `register` theo hướng uncontrolled để giảm
  re-render.
- `Controller`/`useController` chỉ dùng cho component thực sự controlled: combobox, custom select,
  date picker, rich media selector, currency input hoặc SKU matrix cell đặc biệt.
- Không vừa `register` vừa `Controller` cùng một input.
- Luôn có `defaultValues`; dữ liệu edit tải sau dùng `reset`/reactive values có kiểm soát.
- `FormProvider` dùng khi form nhiều section sâu.
- `useFieldArray` cho SKU, attributes, media; tránh unregister/re-register sai khi reorder.
- Shared form primitives: `FormField`, `FormLabel`, `FormDescription`, `FormMessage`,
  `FormSection`, `SubmitButton`, `UnsavedChangesGuard`.
- Server error được map về field hoặc root error; focus field lỗi đầu tiên.
- Checkout, product wizard và refund phải chống double submit.

## 8. TanStack Query architecture

### 8.1 Provider và SSR

- Tạo `QueryClient` mới cho mỗi server request; không dùng singleton trên server.
- Browser dùng một stable QueryClient.
- Default `staleTime` lớn hơn 0 để tránh refetch ngay sau hydration.
- Server Component prefetch query cần cho first paint, `dehydrate` rồi bọc vùng client bằng
  `HydrationBoundary`.
- Prefetch song song để tránh request waterfall.
- Chỉ dehydrate query an toàn cần cho client; không serialize token hoặc dữ liệu admin không cần thiết.

### 8.2 Query-key factory

Ví dụ:

```ts
catalogKeys.all
catalogKeys.products()
catalogKeys.productList(filters)
catalogKeys.product(idOrSlug)
cartKeys.current()
orderKeys.list(filters)
orderKeys.detail(orderId)
```

Key phải deterministic và chứa toàn bộ filter ảnh hưởng response. Không viết raw array rải rác trong
component.

### 8.3 Retry và invalidation

- GET: tối đa 2 lần cho network/5xx; không retry 400/401/403/404.
- Mutation: không tự retry, trừ workflow được chứng minh idempotent và giữ nguyên key.
- Add/update/remove cart: invalidate/refetch `cartKeys.current()`; có thể optimistic update với
  rollback.
- Checkout: không optimistic tạo order; invalidate cart và orders sau response authoritative.
- Cancel order: invalidate order detail/list và poll trạng thái transition.
- Payment submit: không tự retry khi response không chắc chắn; poll order/payment authoritative.
- Admin catalog mutation: invalidate admin list/detail; public catalog dựa thêm vào Next cache tag.
- Inventory adjustment: invalidate inventory item và ledger.
- Refund: invalidate payment, refund history và order detail.

### 8.4 Polling

- Chỉ poll order khi status transitional: `PENDING`, `STOCK_RESERVED`, `PAYMENT_PENDING`,
  `CANCELLING`, `PAYMENT_RECOVERY_REQUIRED`.
- Dừng poll khi terminal, tab background hoặc quá deadline UX; cho phép manual refresh.
- Dùng backoff; không poll mọi order card.

## 9. Cache ownership matrix

| Data | Next server cache | TanStack cache | Chính sách |
|---|---|---|---|
| Brand/category active | Có | Có khi interactive | Next 10–30 phút; client stale 10 phút |
| Public product list | Có | Có | Next 1–5 phút/tag; client stale 1–2 phút |
| Public product detail | Có | Có | Next 5 phút/tag theo product; client stale 2–5 phút |
| Inventory availability | Không cache dài | Có | stale 5–10 giây, refetch khi chọn SKU |
| Session | Không shared-cache | Có hoặc provider nhẹ | luôn request-time/no-store |
| Cart | Không | Có | stale 10–15 giây; mutation invalidate ngay |
| Customer orders | Không | Có | stale 15–30 giây |
| Transitional order detail | Không | Có + polling | stale 0–5 giây |
| Payment/refund | Không | Có | no shared cache; authoritative refetch |
| Admin data | Không shared-cache | Có | stale ngắn theo màn; role/session scoped |

Khi bật Next.js Cache Components:

- chỉ dùng `use cache`, `cacheLife` và `cacheTag` trong public server data functions;
- đọc cookies/headers bên ngoài cached scope;
- không dùng cache cho dữ liệu user-specific;
- mutation Catalog dùng tag invalidation theo contract BFF/server action đã thiết kế;
- test self-hosted Node/Docker behavior trước khi coi cache là release-ready.

## 10. Protected routes và authorization

### 10.1 Route policy

| Nhóm | Policy |
|---|---|
| Home/catalog/product/brand/category/search | Public |
| Cart/checkout/payment/account/orders | Authenticated customer |
| `/admin/catalog/**` | `CATALOG_MANAGER` hoặc `ESHOP_ADMIN` |
| `/admin/inventory/**` | `INVENTORY_MANAGER` hoặc `ESHOP_ADMIN` |
| `/admin/orders/**`, `/admin/payments/**` | `ORDER_MANAGER` hoặc `ESHOP_ADMIN` |
| `/admin/notifications/**`, operations | policy riêng hoặc `ESHOP_ADMIN` |

### 10.2 Ba lớp bảo vệ

1. `proxy.ts`: optimistic redirect bằng sự hiện diện/tính hợp lệ cơ bản của opaque session cookie;
   không gọi Redis/Gateway chậm ở đây.
2. Server DAL: `requireSession()` và `requireRole()` đọc session authoritative từ Redis, chạy gần
   page/data access; không chỉ kiểm tra trong shared layout vì partial rendering.
3. BFF/Gateway/backend: tiếp tục xác thực JWT, role và ownership cho mọi request.

UI ẩn action không đủ quyền, nhưng backend vẫn là quyết định cuối. Redirect login luôn dùng safe local
`returnTo`; 403 có screen riêng, không biến thành 404 một cách tùy tiện.

## 11. SEO plan

### 11.1 Indexable routes

- home, product list, product detail, category và brand;
- metadata tĩnh ở root, `generateMetadata` cho product/category/brand;
- title template, description, canonical URL, Open Graph, Twitter image;
- `robots.ts`, `sitemap.ts`, favicon/icon/apple icon, manifest;
- JSON-LD: `Organization`, `WebSite`, `BreadcrumbList`, `Product` và `Offer` khi có dữ liệu đủ;
- `next/image`, width/height, alt text, responsive `sizes`, remote image allowlist cho MinIO/S3;
- semantic heading, breadcrumb và internal links crawlable.

### 11.2 Noindex routes

Cart, checkout, payment, account, orders, auth/error và toàn bộ admin phải `noindex, nofollow` phù hợp.
Không đưa query/filter vô hạn vào sitemap. Canonical hóa product/category/brand và sanitize metadata
từ dữ liệu catalog.

## 12. Design system, Stitch và reusable UI

### 12.1 Quy trình nhận output Stitch

1. Đặt output thô vào khu vực review tạm, không import trực tiếp vào app route production.
2. Lập visual diff so với master prompt: token, typography, spacing, navigation, terminology, state.
3. Chọn một canonical variant khi các screen Stitch không nhất quán.
4. Trích token thành CSS variables/Tailwind theme.
5. Trích primitive accessible trước: button, input, dialog, table, tabs, badge, skeleton.
6. Trích composite pattern: product card, order card, price summary, status timeline.
7. Thay mock state/fetch của Stitch bằng feature + API architecture chuẩn.
8. Xóa duplicate component/style; cấm screen-specific button/input nếu primitive đã tồn tại.
9. Test responsive, keyboard, focus, screen reader, dark/light nếu sản phẩm chọn hỗ trợ.
10. Chụp visual regression cho canonical screens trước khi tiếp tục batch kế tiếp.

### 12.2 Skeleton architecture

```text
components/skeletons/
├── skeleton.tsx             # primitive
├── text-skeleton.tsx
├── image-skeleton.tsx
├── table-skeleton.tsx
├── form-skeleton.tsx
└── page-shell-skeleton.tsx

features/catalog/components/product-grid-skeleton.tsx
features/orders/components/order-list-skeleton.tsx
features/admin-inventory/components/inventory-table-skeleton.tsx
```

Feature skeleton compose primitive và giữ cùng layout final để giảm CLS. Không tạo animation khác
nhau ở từng màn. Tôn trọng `prefers-reduced-motion`.

### 12.3 Feedback states

Mỗi data surface bắt buộc có: initial loading, background refetch, empty, filtered-empty, validation
error, permission error, rate limit, downstream unavailable, retry và stale/eventual consistency.
`error.tsx` xử lý segment failure; lỗi dự kiến được render inline thay vì throw toàn page.

## 13. Backend contract gaps cho full target UI

Các screen vẫn nằm trong target design, nhưng frontend không được giả vờ production-ready trước khi
có contract:

- inventory overview/list và reservation monitor chưa có list API;
- admin order list/detail/Saga timeline chưa có admin query API;
- payment list/detail/refund history/reconciliation queue chưa có query API đầy đủ;
- notification delivery/DLT chưa có admin REST API;
- admin dashboard chưa có aggregation API;
- customer profile/address book ngoài safe Keycloak claims chưa có customer domain/API;
- service health/lag/outbox/projection metrics cần observability source.

Giải pháp trong giai đoạn UI:

- định nghĩa draft schema/contract riêng và đánh dấu `PLANNED`;
- dùng MSW fixture chỉ trong dev/test;
- không bundle mock handler vào production;
- contract phải được backend duyệt trước khi đóng screen;
- screen chỉ đạt `INTEGRATED` khi chạy với API thật và authorization thật.

## 14. Testing strategy

### 14.1 Unit

- Zod schemas, endpoint/path builder, query keys, mappers, money/date formatter;
- interceptor order, timeout, retry classification, error mapping và redaction;
- protected route policy và safe returnTo;
- form validation và request mapping.

### 14.2 Component/integration

- MSW cho success/400/401/403/409/422/429/500/timeout;
- Query provider wrapper và deterministic QueryClient mỗi test;
- product filters, cart optimistic rollback, checkout double-submit, order polling stop;
- accessible form errors/dialog/table/skeleton.

### 14.3 E2E

- browse → product → cart → checkout → payment → confirmed;
- insufficient stock, price change, payment reject, payment unknown;
- customer không đọc/cancel order khác;
- mỗi admin role chỉ thấy/thực hiện đúng capability;
- catalog create/edit/media, inventory adjustment/ledger, force cancel, refund, notification retry;
- SEO smoke: title, canonical, robots, sitemap và structured data;
- visual regression cho screen Stitch canonical.

### 14.4 Quality gates

- ESLint, TypeScript strict, TanStack Query lint, unit/component coverage;
- production build, bundle budget, Lighthouse/performance baseline;
- axe critical paths, Playwright critical journeys;
- không có token/secret/PII trong client bundle, localStorage hoặc logs.

## 15. Kế hoạch triển khai theo phase

### F0 — Contract và architecture baseline, 2–3 ngày

- chốt route map, role matrix, API gaps và screen-to-endpoint matrix;
- tạo ADR frontend data/cache/form/Stitch assimilation;
- chốt styling/accessibility primitives qua spike;
- định nghĩa status: `DESIGNED`, `CODED`, `MOCKED`, `INTEGRATED`, `VERIFIED`.

Exit: không còn quyết định lớn về cache owner, auth boundary hoặc folder ownership.

### F1 — Foundation và design tokens, 3–5 ngày

- thêm dependencies có pin version;
- providers, QueryClient factory, ESLint Query rules;
- CSS tokens/theme, UI primitives đầu tiên;
- shared formatters, status mapping, feedback và skeleton primitives.

Exit: Story/demo page thể hiện component states và không có duplicate primitive.

### F2 — API core, schemas và test harness, 5–7 ngày

- core transports/interceptors/errors/Problem Details;
- Zod common schemas và modules theo service;
- MSW, factories, API contract tests;
- CSRF/idempotency/401/429/timeout behavior.

Exit: API layer dùng được mà không phụ thuộc component; browser không thấy bearer token.

### F3 — Public storefront và SEO, 7–10 ngày

- home, catalog, search, category, brand, product detail;
- server prefetch/hydration, public cache/tag policy;
- metadata, JSON-LD, sitemap, robots, image optimization;
- responsive skeleton/empty/error states.

Exit: crawlable HTML, Lighthouse baseline, public Catalog chạy API thật.

### F4 — Session, cart và checkout, 7–10 ngày

- protected route foundation và auth UI normalization;
- cart queries/mutations, validation issue UX;
- checkout forms, controlled/uncontrolled field policy;
- address/review/create-order, double-submit/idempotency.

Exit: cart/checkout chạy API thật; 401/CSRF/price-change/stock-fail có test.

### F5 — Payment, order và account, 7–10 ngày

- Braintree page refactor vào shared architecture;
- VNPay pending/return states;
- order list/detail/timeline/cancel, polling theo status;
- payment unknown/recovery/refund customer states;
- account/profile shell.

Exit: happy/failure paths không tuyên bố payment success sai và không double charge từ UI retry.

### F6 — Catalog admin, 7–10 ngày

- product list/create/edit wizard, SKU field array, media manager;
- brand/category management;
- projection rebuild guard;
- role protection và optimistic conflict UX.

Exit: Catalog manager critical path chạy API thật, accessible và visual-consistent với Stitch.

### F7 — Inventory admin, 5–8 ngày

- inventory overview, adjustment form, ledger, reservation monitor;
- audit/correlation detail và confirmation flows;
- tích hợp API thật khi backend gaps được đóng.

Exit: adjustment/ledger verified; list/monitor không còn production mock.

### F8 — Order/Payment/Notification operations, 10–15 ngày

- admin orders + Saga timeline/recovery;
- payments/refunds/reconciliation;
- notification delivery/DLT;
- technical operations links/metrics.

Exit: role-aware operational workflows chạy contract thật và có audit-safe UX.

### F9 — Hardening và release, 5–7 ngày

- full E2E/visual/a11y/performance/security tests;
- bundle/caching analysis, request waterfall audit;
- remove dead Stitch code, mocks và duplicate styles;
- documentation/runbook và release evidence.

Exit: frontend release gate xanh trên clean checkout; không còn production mock hoặc screen chỉ đẹp
nhưng không nối business flow.

Ước lượng một developer part-time/full-focus xen kẽ: khoảng 8–12 tuần, phụ thuộc tốc độ đóng các
backend contract gaps và số vòng sửa thiết kế Stitch.

## 16. Definition of Done cho một screen

Một screen chỉ hoàn tất khi:

- bám design system canonical và responsive;
- có loading/skeleton, empty, error, permission và retry state phù hợp;
- request/response được runtime-validate;
- query key/cache/invalidation đúng policy;
- form accessible, không double submit, server error map đúng;
- protected route/role/ownership được kiểm tra ở đúng lớp;
- không lộ secret/token/PII;
- unit/component test và critical E2E tương ứng pass;
- SEO metadata/structured data đúng nếu là public indexable page;
- chạy API thật hoặc được ghi rõ `MOCKED`, không gọi nhầm mock là integrated.

## 17. Thứ tự thực hiện ngay tiếp theo

1. F0: tạo screen-to-endpoint/role/contract-gap matrix.
2. Viết ADR cache ownership và API transport/interceptor.
3. Chốt dependency/style spike trước khi import code Stitch.
4. Dựng F1 Query provider + UI/skeleton primitives.
5. Dựng F2 API core và bắt đầu Catalog module đầu tiên.

## 18. Tài liệu kỹ thuật chuẩn dùng khi triển khai

- [Next.js Authentication](https://nextjs.org/docs/app/guides/authentication)
- [Next.js Cache Components migration](https://nextjs.org/docs/app/guides/migrating-to-cache-components)
- [Next.js `use cache`](https://nextjs.org/docs/app/api-reference/directives/use-cache)
- [Next.js Metadata files](https://nextjs.org/docs/app/api-reference/file-conventions/metadata)
- [TanStack Query Advanced Server Rendering](https://tanstack.com/query/latest/docs/framework/react/guides/advanced-ssr)
- [React Hook Form useController](https://react-hook-form.com/docs/usecontroller)

