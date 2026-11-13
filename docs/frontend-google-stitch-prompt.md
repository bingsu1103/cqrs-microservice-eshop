# Google Stitch master prompt — Technology Eshop

Copy toàn bộ nội dung từ phần **PROMPT BẮT ĐẦU** đến **PROMPT KẾT THÚC** vào Google Stitch.
Prompt mô tả sản phẩm đích đầy đủ, không bị giới hạn bởi tiến độ API/frontend hiện tại.

---

## PROMPT BẮT ĐẦU

Bạn là Senior Product Designer và Design System Designer. Hãy thiết kế một ứng dụng web responsive
hoàn chỉnh tên **Technology Eshop**, một cửa hàng thương mại điện tử Việt Nam chuyên bán chuột,
bàn phím, màn hình và phụ kiện công nghệ. Đây là sản phẩm thật, không phải landing page minh họa.
Thiết kế phải bao phủ toàn bộ storefront dành cho khách hàng và back-office dành cho nhân viên vận
hành.

Hãy tạo các screen có thể ghép thành prototype nhất quán. Không chỉ tạo một màn hình tổng quan.
Mỗi screen cần có desktop frame; các customer screen quan trọng phải có thêm mobile frame. Dùng dữ
liệu mẫu thực tế bằng tiếng Việt, giá VND và trạng thái nghiệp vụ bên dưới.

### 1. Mục tiêu sản phẩm

- Khách hàng có thể đăng ký, đăng nhập, duyệt catalog, lọc sản phẩm, xem biến thể SKU và tồn kho,
  quản lý giỏ hàng, checkout, thanh toán, theo dõi đơn và yêu cầu hủy khi còn hợp lệ.
- Nhân viên Catalog quản lý product, SKU, brand, category, giá, thuộc tính và media.
- Nhân viên Inventory điều chỉnh tồn kho và xem immutable stock ledger.
- Nhân viên Order theo dõi vòng đời đơn, payment, Saga và thực hiện manual recovery có kiểm soát.
- Quản trị viên toàn hệ thống có thể vào mọi khu vực và xem trạng thái kỹ thuật tổng hợp.
- Hệ thống chỉ bán bằng VND, một cửa hàng và một kho logic; không thiết kế marketplace, seller,
  multi-warehouse, loyalty hoặc subscription.

### 2. Ngôn ngữ và format

- Toàn bộ nội dung UI chính bằng tiếng Việt tự nhiên, súc tích và chuyên nghiệp.
- Tiền hiển thị như `2.490.000 ₫`; không hiển thị số tiền dạng decimal.
- Ngày giờ hiển thị theo locale Việt Nam, ví dụ `21:35, 13/11/2026`.
- UUID và correlation ID chỉ hiện ở khu vực kỹ thuật, có nút copy và dùng monospace.
- Không dùng lorem ipsum. Dùng dữ liệu mẫu liên quan đến chuột, bàn phím, màn hình và phụ kiện.

### 3. Hướng mỹ thuật

Thiết kế mang cảm giác **premium technology retail**: hiện đại, đáng tin cậy, rõ ràng và nhanh.
Không làm giao diện cyberpunk quá nhiều neon, không dùng gradient tím đại trà, không làm giống một
dashboard template chung chung.

- Storefront dùng nền sáng trung tính, card trắng, text gần đen và accent xanh ngọc đậm.
- Back-office có sidebar tối màu để phân biệt rõ với storefront, content area sáng và data-dense.
- Primary color gợi ý: teal `#087F6B`; hover `#066756`; tint `#E7F6F2`.
- Neutral: `#0F172A`, `#475569`, `#E2E8F0`, `#F8FAFC`, white.
- Semantic: success xanh lá, warning amber, danger đỏ, info xanh dương; không chỉ dựa vào màu mà
  luôn có icon và label.
- Typography: sans-serif hiện đại, dễ đọc tiếng Việt; heading có cá tính vừa phải, body tối ưu cho
  bảng dữ liệu và form.
- Border radius 10–14px, shadow nhẹ, spacing theo hệ 4/8px.
- Product photography là điểm nhấn; ảnh có nền sạch, cùng tỷ lệ, không bị crop sai.

### 4. Design system và component dùng chung

Tạo một design system page hoặc component sheet gồm:

- color tokens, typography scale, spacing, radius, elevation;
- button: primary, secondary, ghost, danger, icon, loading, disabled;
- input, search, select, combobox, textarea, number stepper, password, OTP;
- checkbox, radio, switch, segmented control;
- chips cho filter và removable filter;
- status badge cho product, inventory, order, payment, refund, notification;
- card sản phẩm, card đơn hàng, metric card;
- data table có sort, filter, pagination, row selection và sticky header;
- tabs, breadcrumb, stepper, timeline, accordion;
- toast, inline alert, banner, tooltip;
- modal xác nhận, drawer chi tiết nhanh, command palette nếu phù hợp;
- skeleton, empty state, error state, offline/downstream unavailable state;
- pagination desktop và load-more/mobile pagination;
- avatar/user menu, role switch indicator, notification bell;
- money, date/time, quantity và copy-to-clipboard patterns.

Thiết kế focus ring rõ, keyboard navigation, contrast đạt WCAG AA, touch target tối thiểu 44px và
không truyền đạt trạng thái chỉ bằng màu.

### 5. Information architecture

#### Storefront header desktop

- Logo Technology Eshop.
- Mega navigation: Sản phẩm, Chuột, Bàn phím, Màn hình, Phụ kiện, Thương hiệu.
- Search bar trung tâm có autocomplete.
- Các icon/tác vụ: tài khoản, đơn hàng, giỏ hàng có badge quantity.
- Banner nhỏ cho cam kết giao hàng, thanh toán an toàn hoặc hỗ trợ.

#### Storefront mobile

- Header gọn: menu, logo, search, cart.
- Bottom navigation: Trang chủ, Danh mục, Tìm kiếm, Đơn hàng, Tài khoản.
- Filter mở bằng full-height bottom sheet.

#### Back-office navigation

Sidebar gồm: Tổng quan, Catalog, Sản phẩm, Brand, Category, Inventory, Reservations, Orders,
Payments, Refunds, Notifications, Projection & Recovery, Observability.

Hiển thị user, role hiện tại và environment badge `LOCAL`, `DEV` hoặc `PROD`. Những thao tác nguy
hiểm phải có confirmation và reason.

### 6. Data model phải phản ánh trong UI

#### Product và SKU

- Product: productId, name, slug, description, brand, category, flexible attributes, status,
  media gallery, minPrice, maxPrice, version, updatedAt.
- Product status: `DRAFT`, `ACTIVE`, `ARCHIVED`.
- SKU: skuId, immutable code, option values như màu/layout/kích thước, priceAmount, currency VND.
- Media: objectKey, altText, sortOrder; upload qua pre-signed URL.

#### Inventory

- SKU inventory: onHand, reserved, available = onHand - reserved, version, updatedAt.
- Reservation: orderId, skuId, quantity, expiresAt, status `ACTIVE`, `RELEASED`, `CONFIRMED`.
- Ledger operation: `ADJUST`, `RESERVE`, `RELEASE`, `CONFIRM`; có delta, số dư sau giao dịch,
  reason, actorId, correlationId và occurredAt.

#### Cart

- Item snapshot: product, SKU, SKU code, option values, unit price, image, quantity, line total.
- Cart: distinctItems, totalQuantity, subtotal, currency, updatedAt, expiresAt.
- Validation issue: `EMPTY_CART`, `PRODUCT_UNAVAILABLE`, `SKU_UNAVAILABLE`, `PRICE_CHANGED`,
  `INSUFFICIENT_STOCK`, `DOWNSTREAM_UNAVAILABLE`.

#### Order

- Order: orderNumber, line items snapshot, shipping address, subtotal, shipping fee, discount,
  total, currency, status, payment URL/reference, refunded amount, refund reference, failure reason,
  cancellation reason, createdAt, updatedAt.
- Order status theo đúng state machine:
  `PENDING`, `STOCK_RESERVED`, `PAYMENT_PENDING`, `PAID`, `CONFIRMED`, `CANCELLING`, `CANCELLED`,
  `PAYMENT_FAILED`, `REFUNDED`, `PAYMENT_RECOVERY_REQUIRED`.

#### Payment và refund

- Payment: provider, provider transaction reference, provider payment ID, amount, currency,
  payment URL, failure code, created/updated time.
- Payment status: `PENDING`, `SUCCEEDED`, `FAILED`, `CANCELLED`, `REFUND_PENDING`, `REFUNDED`.
- Refund: amount, reason, createdBy, provider refund ID, response code; status `PENDING`,
  `SUCCEEDED`, `FAILED`.
- Braintree Hosted Fields phải được thể hiện là secure provider iframe; không thiết kế form khiến
  người dùng hiểu rằng cửa hàng trực tiếp lưu PAN/CVV.

#### Notification

- Delivery: event type, recipient email, template key/version, subject, status, attempts,
  nextAttemptAt, lastError, createdAt, sentAt.
- Status: `PENDING`, `SENT`, `DEAD`.

### 7. Toàn bộ customer-facing screens

Hãy thiết kế đầy đủ các screen sau.

#### C01 — Trang chủ storefront

- Hero giới thiệu góc làm việc hiện đại, CTA “Khám phá sản phẩm”.
- Category shortcuts: Chuột, Bàn phím, Màn hình, Phụ kiện.
- Featured products, sản phẩm mới, thương hiệu nổi bật.
- Khối lợi ích: hàng chính hãng, tồn kho rõ ràng, thanh toán an toàn, hỗ trợ.
- Recently viewed placeholder chỉ khi user có dữ liệu; không làm carousel quá rối.
- Footer có hỗ trợ, chính sách, liên hệ và phương thức thanh toán.

#### C02 — Catalog / kết quả tìm kiếm

- Breadcrumb và heading có tổng số kết quả.
- Search query rõ ràng.
- Filter: brand, category, khoảng giá, thuộc tính động; filter active dạng chip.
- Sort: mới cập nhật, giá tăng, giá giảm, tên.
- Product grid 4 cột desktop, 2 cột mobile.
- Product card: ảnh, brand, name, option summary, khoảng giá, availability indicator, CTA.
- Pagination, loading skeleton, no-result state có nút xóa filter, downstream-error state.

#### C03 — Category landing

- Banner/category intro.
- Subcategory hoặc attribute shortcuts nếu có.
- Dùng chung catalog grid nhưng giữ context category.
- Thiết kế ít nhất một ví dụ “Bàn phím”.

#### C04 — Brand landing

- Brand identity, mô tả ngắn, product count.
- Filter/sort và product grid.
- Thiết kế ví dụ Logitech hoặc Keychron nhưng không vi phạm nhận diện thương hiệu.

#### C05 — Product detail

- Gallery ảnh có thumbnail, zoom/lightbox và alt text.
- Tên, brand, category, price hoặc price range.
- SKU selector từ option values, ví dụ màu và layout.
- SKU code, giá SKU, trạng thái tồn kho và số lượng khả dụng phù hợp để hiển thị.
- Quantity stepper, “Thêm vào giỏ”, “Mua ngay”.
- Disable CTA và giải thích khi hết hàng/archived.
- Description và bảng attributes.
- Shipping/payment reassurance.
- Related products section.
- States: loading, SKU unavailable, price changed, product no longer active.

#### C06 — Search autocomplete overlay

- Recent searches, suggested categories/brands, top product matches.
- Keyboard highlight, clear search, mobile full-screen search.

#### C07 — Đăng nhập Keycloak

- Branded but trustworthy authentication shell.
- Username/email, password, remember me, forgot password, login.
- Link register và WebAuthn/passkey option.
- Không đặt token hoặc chi tiết kỹ thuật lên UI.

#### C08 — Đăng ký tài khoản

- First name, last name, email, username, password, confirm password.
- Password requirement checklist và consent.
- Success state yêu cầu verify email.

#### C09 — Quên/đặt lại mật khẩu

- Request reset, email-sent confirmation, new-password form, expired-link state.

#### C10 — Verify email và MFA/passkey

- Email verification pending/success/expired.
- OTP hoặc WebAuthn challenge state.
- Recovery action rõ ràng.

#### C11 — Giỏ hàng

- Item rows có ảnh, product, SKU option/code, unit price, quantity stepper, line total, remove.
- Cart summary: subtotal, shipping “tính ở bước tiếp theo”, total estimate.
- Cart expiry hint không gây hoảng sợ.
- CTA checkout và tiếp tục mua sắm.
- Empty cart state.
- Inline warning khi product/SKU unavailable, price changed hoặc stock không đủ.
- Mobile có sticky checkout bar.

#### C12 — Checkout bước 1: kiểm tra giỏ hàng

- Stepper `Giỏ hàng → Giao hàng → Thanh toán → Hoàn tất`.
- Revalidation result: valid hoặc danh sách issue có cách xử lý.
- Nếu giá thay đổi, hiển thị giá cũ/gạch ngang, giá mới và yêu cầu user xác nhận.
- Nếu downstream unavailable, không tạo order; hiển thị retry.

#### C13 — Checkout bước 2: địa chỉ giao hàng

- Form: recipientName, phone, line1, line2, ward, district, province, countryCode mặc định VN.
- Validation theo field, error summary và giữ dữ liệu khi lỗi.
- Order summary sticky bên phải desktop, collapsible trên mobile.
- Không thiết kế address book như tính năng bắt buộc; có thể ghi “Lưu địa chỉ” là future option.

#### C14 — Checkout bước 3: review và phương thức thanh toán

- Review items, địa chỉ, subtotal, shipping fee, discount, total VND.
- Chọn Braintree card là mặc định; VNPay là adapter tùy chọn.
- Terms checkbox, “Đặt hàng” với trạng thái loading chống double-click.
- Giải thích order được tạo idempotent và tồn kho được giữ có thời hạn bằng ngôn ngữ thân thiện.

#### C15 — Đang tạo đơn / Saga processing

- Screen trung gian không gây hiểu nhầm là đã thanh toán.
- Progress steps: tạo đơn, giữ hàng, tạo phiên thanh toán.
- Polling/progress message và action xem đơn.
- Trạng thái chờ lâu có giải thích “Bạn có thể rời trang; trạng thái đơn vẫn được lưu”.

#### C16 — Braintree secure checkout

- Order summary, amount, currency, provider reference rút gọn.
- Hosted Fields: card number, expiry, CVV trong vùng iframe bảo mật.
- Badge “Braintree Sandbox” rõ ràng ở environment demo; production không dùng chữ sandbox.
- CTA thanh toán, disabled/loading, validation, provider rejected, network uncertain.
- Note: cửa hàng không nhận hoặc lưu số thẻ/CVV.
- Không tự tuyên bố thành công trước response server authoritative.

#### C17 — VNPay redirect/return

- Screen chuẩn bị chuyển sang VNPay.
- Return screen phân biệt rõ: đã nhận kết quả trình duyệt nhưng hệ thống đang xác minh server.
- Pending verification, verified success và failed states.
- Không coi query string từ browser là bằng chứng thanh toán cuối cùng.

#### C18 — Kết quả thanh toán

Tạo ba variants:

- Success: mã đơn, số tiền, payment reference, CTA xem đơn.
- Failed: failure message an toàn, retry khi được phép, quay lại đơn.
- Pending/unknown: giao dịch đang xác minh, không yêu cầu user trả tiền lần hai ngay lập tức.

#### C19 — Đặt hàng thành công

- Order number, confirmation message, email recipient, summary, shipping address.
- Timeline bắt đầu và CTA theo dõi đơn/tiếp tục mua sắm.
- Chỉ dùng màn này khi order thực sự đạt trạng thái phù hợp, không dùng ngay sau redirect giả định.

#### C20 — Account overview

- Greeting, user summary, recent orders, pending payment/recovery alerts.
- Quick links: đơn hàng, thông tin tài khoản, bảo mật/phiên đăng nhập.

#### C21 — Danh sách đơn hàng

- Tabs/filter: tất cả, đang xử lý, chờ thanh toán, hoàn tất, đã hủy, hoàn tiền.
- Order card/table: order number, date, thumbnail, total, status badge, action.
- Pagination, empty state, loading và retry.
- Mobile dùng card, desktop có thể dùng compact list.

#### C22 — Chi tiết đơn hàng

- Header: order number, created time, status, total.
- Customer-friendly status timeline ánh xạ từ state machine kỹ thuật.
- Line item snapshot để catalog thay đổi vẫn không làm đổi lịch sử.
- Price breakdown, shipping address, payment reference, refunded amount.
- Hiển thị failure/cancellation reason khi có.
- CTA thanh toán khi `PAYMENT_PENDING` và paymentUrl hợp lệ.
- CTA hủy chỉ ở trạng thái cho phép; confirmation modal giải thích hậu quả.
- Với `PAYMENT_RECOVERY_REQUIRED`, hiển thị banner “Cần hỗ trợ xác minh thanh toán”, không cho user
  thanh toán lại và cung cấp mã hỗ trợ.
- Với `REFUNDED`, hiển thị refund reference và amount.

#### C23 — Hồ sơ và bảo mật

- Safe claims: display name, email, username.
- Link sang Keycloak để đổi password, MFA/passkey và quản lý phiên.
- Không thiết kế lưu payment card.

#### C24 — Auth/error và access states

- Session expired, login callback failed, CSRF failed, 401, 403.
- Return-to-login action giữ đúng trang người dùng đang truy cập.

#### C25 — System states

- 404, generic 500, maintenance, offline, rate limited 429.
- Problem Details có user message dễ hiểu; correlation ID trong expandable technical details.

### 8. Toàn bộ back-office screens

#### A01 — Admin dashboard

- KPI: active products, low-stock SKUs, pending orders, payment failures, dead notifications.
- Recent operational alerts và quick actions.
- Mini charts vừa đủ; không tạo số liệu tài chính không có nguồn.
- Environment, service health summary và link Grafana.

#### A02 — Product management list

- Search, filters brand/category/status, sort, pagination.
- Columns: image, product/name, slug, brand, category, SKU count, price range, status, updatedAt.
- Bulk action chỉ cho status nếu an toàn; create product CTA.
- Row actions: view, edit, media, activate/archive.

#### A03 — Create product wizard

- Steps: Thông tin cơ bản → Phân loại/thuộc tính → SKU & giá → Media → Review.
- Fields bám data model, slug preview và validation.
- Dynamic attribute key/value editor.
- SKU matrix/editor: code, option values, price VND; code immutable sau khi có order.
- Save draft, activate after validation.

#### A04 — Edit product

- Cùng cấu trúc create nhưng hiển thị version/updatedAt và unsaved changes warning.
- Status banner DRAFT/ACTIVE/ARCHIVED.
- SKU edit có cảnh báo ảnh hưởng cart nhưng không thay đổi order history.
- Optimistic conflict state khi version đã cũ.

#### A05 — Product media manager

- Drag/drop upload, progress, presigned URL expiry/retry.
- Reorder media, edit alt text, set primary image, remove before save.
- Enforce tối đa 10 media và accessibility alt text.

#### A06 — Brand management

- List/search/status, create/edit drawer, slug immutable policy rõ ràng.
- Activate/archive confirmation và affected product count placeholder.

#### A07 — Category management

- List/search/status, create/edit drawer, activate/archive confirmation.
- Không thiết kế category tree nhiều cấp nếu schema chưa có parent-child.

#### A08 — Catalog projection maintenance

- Read-model status, last rebuild, document counts placeholder.
- “Rebuild projection” là destructive operational action: reason, typed confirmation, progress,
  success/failure and rollback explanation.

#### A09 — Inventory overview

- Search bằng SKU code/product, filters low stock/out of stock/reserved.
- Columns: product, SKU/options, onHand, reserved, available, updatedAt.
- Visual threshold badges nhưng số lượng vẫn là nguồn chính.
- Quick action điều chỉnh kho và xem ledger.

#### A10 — Stock adjustment

- SKU selector có product context.
- Delta nhập số dương hoặc âm, current/projected onHand preview, reason bắt buộc.
- Idempotency handled silently; confirmation cho delta âm lớn.
- Success receipt: ledger ID, correlation ID, before/after values.

#### A11 — Stock ledger

- Immutable audit table.
- Filter operation/date/actor/correlation ID.
- Columns: time, operation, delta onHand, delta reserved, balances after, reason, actor.
- Drawer chi tiết có reservation ID và copy IDs.
- Không có edit/delete action.

#### A12 — Reservations monitor

- Tabs ACTIVE/RELEASED/CONFIRMED/expiring soon.
- Order, SKU, quantity, expiry, status, available stock.
- Detail drawer liên kết sang order và ledger entries.
- Manual release chỉ xuất hiện nếu backend policy cho phép; luôn yêu cầu reason và role.

#### A13 — Orders operations list

- Search order number/customer reference, filters status/date/payment state.
- Columns: order, createdAt, customer, items, total, order status, payment status, updatedAt.
- Highlight stuck Saga, PAYMENT_RECOVERY_REQUIRED và timeout.
- Saved operational views: chờ payment, cần recovery, cancelling lâu, payment failed.

#### A14 — Admin order detail

- Overview, customer/shipping snapshot, line items và totals.
- Technical Saga timeline: command/event, timestamp, participant, status, correlation ID.
- Inventory reservations section.
- Payment section và refund history.
- Notification delivery section.
- Failure/cancellation reason.
- Force-cancel action chỉ khi hợp lệ; modal yêu cầu reason, impact summary và typed confirmation.
- `PAYMENT_RECOVERY_REQUIRED` có incident-style banner và recommended operator steps.

#### A15 — Order projection maintenance

- Last projection state, lag placeholder, rebuild action, progress and result.
- Giải thích rebuild Mongo read model không sửa nguồn event PostgreSQL.

#### A16 — Payments list

- Search provider reference, payment ID, order number.
- Filters provider/status/date/amount range.
- Columns: payment/order, provider, amount, status, provider payment ID, updatedAt.
- Highlight pending too long, failure và refund pending.

#### A17 — Payment detail

- Payment metadata, amount, provider refs, state timeline, failure code.
- Link order và correlation IDs.
- Provider query action với VNPay; state/result modal.
- Braintree transaction state/reconciliation panel.
- Không bao giờ hiển thị PAN/CVV.

#### A18 — Refund workflow

- Refund history và remaining refundable amount.
- Create refund form: amount, reason, idempotency handled by client.
- Confirmation summary và policy warning.
- Refund result states PENDING/SUCCEEDED/FAILED, provider refund ID và response code.
- Thiết kế hỗ trợ partial refund dù MVP ban đầu có thể ưu tiên full refund.

#### A19 — Payment reconciliation queue

- Pending/unknown payments và refunds.
- Age, provider, last attempt, next action, risk label.
- Manual recheck action có audit confirmation; không có “mark success” tùy tiện.

#### A20 — Notification deliveries

- Filters status/event/template/date/recipient.
- Columns event, recipient masked, template version, attempts, status, next attempt, sentAt.
- PENDING/SENT/DEAD badges và empty states.

#### A21 — Notification detail và DLT

- Metadata, rendered subject preview, attempt history, sanitized lastError.
- Email body preview bảo vệ PII.
- Retry/replay action có confirmation và correlation.
- DEAD state có remediation checklist.

#### A22 — Technical operations overview

- Service cards: Gateway, Catalog, Inventory, Cart, Order, Payment, Notification.
- Health, latency/error rate placeholders, Kafka consumer lag, outbox pending/dead, projection lag.
- Link Grafana/Tempo logs/traces; correlation ID trace search.
- Không giả vờ đây là nguồn metrics nếu chưa kết nối; dùng rõ label “observability data”.

#### A23 — Role/access denied

- 403 screen giải thích role hiện tại và quyền cần thiết.
- Sidebar ẩn module không có quyền nhưng không dựa vào UI làm authorization duy nhất.

### 9. Business flows phải nối trong prototype

#### Flow F1 — Happy path mua hàng

Trang chủ → Catalog → Product detail → Chọn SKU → Add cart → Cart → Validate → Shipping address →
Review/payment method → Create order → Saga processing → Braintree checkout → Payment success →
Order detail `CONFIRMED` → Email confirmation indicator.

#### Flow F2 — Không đủ tồn kho

Cart validation hoặc Saga reserve thất bại → giải thích SKU thiếu → quay lại cart để giảm quantity
hoặc chọn SKU khác → không đưa user đến payment.

#### Flow F3 — Giá thay đổi

Cart hiển thị giá snapshot cũ và giá authoritative mới → user xác nhận → totals được tính lại trước
khi tạo order.

#### Flow F4 — Payment failed

Checkout → provider reject → payment failed screen → order detail `PAYMENT_FAILED` hoặc
`CANCELLED` → tồn kho được release → CTA quay lại cart; không tạo double charge.

#### Flow F5 — Payment pending/unknown

Network timeout sau khi submit → không cho thanh toán lại ngay → pending verification screen →
poll order → success hoặc operator recovery.

#### Flow F6 — Customer cancellation

Order detail → cancel → confirmation → `CANCELLING` → `CANCELLED`; cập nhật timeline và stock
release. Ẩn action nếu order đã confirmed/refunded hoặc đang recovery.

#### Flow F7 — Refund

Operator mở payment/order → tạo refund → `REFUND_PENDING` → succeeded/failed → customer order
detail cập nhật refunded amount và cuối cùng `REFUNDED` khi hoàn đủ.

#### Flow F8 — Late payment success

Order đã cancel nhưng provider báo success muộn → admin alert `PAYMENT_RECOVERY_REQUIRED` → không
tự động hiển thị order confirmed → operator xem payment evidence và thực hiện runbook.

#### Flow F9 — Catalog admin

Product list → create draft → thêm SKU/giá → upload/reorder media → review → activate → public
catalog xuất hiện sau eventual consistency.

#### Flow F10 — Inventory audit

Inventory list → chọn SKU → adjustment → receipt → ledger entry → available stock cập nhật.

#### Flow F11 — Notification failure

Notification list → DEAD delivery → detail/attempt history → sửa nguyên nhân ngoài hệ thống → retry
→ SENT.

### 10. Trạng thái bất đồng bộ và eventual consistency

Thiết kế UI phải thừa nhận hệ thống dùng Kafka, outbox và Mongo projection:

- Sau mutation, có thể hiển thị “Đã tiếp nhận, dữ liệu đang đồng bộ” thay vì giả định list cập nhật
  ngay lập tức.
- Dùng optimistic UI có kiểm soát; khi projection chưa bắt kịp, có skeleton/poll/retry.
- Không hiển thị success thanh toán chỉ dựa vào browser redirect.
- Pending/unknown là trạng thái hợp lệ, không phải generic error.
- Mutation button phải chống double submit và cho biết idempotent replay khi phù hợp.

### 11. Responsive requirements

- Desktop storefront: 1440px canvas, content max-width khoảng 1280px.
- Tablet: 768–1024px, grid và checkout chuyển từ 2 cột thành 1 cột.
- Mobile: 390px canvas, sticky bottom CTA cho cart/checkout/product.
- Admin ưu tiên desktop 1440px, nhưng tablet vẫn sử dụng được; bảng chuyển thành card hoặc horizontal
  scroll có frozen primary column, không ép mọi column vào màn hình.
- Modal quan trọng trên mobile trở thành bottom sheet/full-screen dialog.

### 12. Accessibility và trust

- Form label thật, helper/error text cụ thể, required state rõ.
- Không dùng placeholder thay label.
- Focus order hợp lý, skip navigation, aria-friendly patterns.
- Payment, refund, force-cancel và stock adjustment luôn có trust copy và confirmation.
- Mask recipient email trong list admin; chỉ mở đầy đủ khi role phù hợp.
- Không hiển thị password, token, card number, CVV, private key hoặc raw sensitive payload.

### 13. Dữ liệu mẫu dùng xuyên suốt

Tạo dữ liệu nhất quán giữa các screen:

- Product: “Bàn phím cơ Keychron K8 Pro”, brand Keychron, category Bàn phím.
- SKU 1: `K8P-RGB-BROWN`, options `{layout: TKL, switch: Brown, color: Black}`, giá `2.490.000 ₫`.
- SKU 2: `K8P-RGB-RED`, switch Red, giá `2.590.000 ₫`.
- Inventory SKU 1: onHand 25, reserved 4, available 21.
- Customer: Nguyễn Minh Anh, `minhanh@example.com`.
- Order: `ORD-2026-001284`, subtotal `2.490.000 ₫`, shipping `30.000 ₫`, discount `0 ₫`, total
  `2.520.000 ₫`.
- Payment provider: Braintree Sandbox; provider reference dạng rút gọn.
- Tạo thêm một order `PAYMENT_RECOVERY_REQUIRED`, một payment `REFUND_PENDING` và một notification
  `DEAD` để minh họa các màn vận hành.

### 14. Kết quả mong muốn từ Google Stitch

Hãy tạo:

1. sitemap/IA tổng thể;
2. design system/component sheet;
3. toàn bộ screen C01–C25 và A01–A23;
4. desktop variants cho tất cả screen;
5. mobile variants cho C01–C25, đặc biệt C02, C05, C11–C18, C21–C22;
6. clickable prototype links cho flows F1–F11;
7. loading, empty, validation, error, permission-denied và eventual-consistency states;
8. annotation ngắn cho hành vi quan trọng như idempotency, secure Hosted Fields, projection lag,
   Saga pending và role-based action.

Giữ component, spacing, naming và dữ liệu nhất quán xuyên toàn bộ thiết kế. Nếu số lượng screen quá
lớn cho một lần sinh, hãy chia thành các batch theo đúng thứ tự: Design System → Customer Browse →
Cart/Checkout/Payment → Account/Orders → Catalog Admin → Inventory Admin → Order/Payment Operations
→ Notification/Technical Operations. Không bỏ màn hình; tiếp tục batch sau với cùng design system.

## PROMPT KẾT THÚC
