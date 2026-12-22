# OrderTracking — Mua sắm & theo dõi đơn hàng

Ứng dụng thương mại điện tử từ giỏ hàng đến giao hàng tận tay, cho ba vai trò: **khách hàng**, **admin** và **shipper**. Backend Spring Boot + MySQL, giao diện web responsive dựng theo [thiết kế Figma](https://www.figma.com/design/6dg5a6qbFCTKg62JoVzE7C/Tracking-Order--Copy-).

**Demo:** https://order.khuatminh.com — mật khẩu chung `Demo123!`

| Vai trò | Tài khoản |
|---|---|
| Khách hàng | `khach01` |
| Admin | `admin01` |
| Shipper | `shipper01` |

Đây là dữ liệu demo công khai, đừng nhập thông tin thật.

## Tính năng

- **Khách hàng:** đăng ký, đăng nhập bằng username/email/SĐT, quên và đổi mật khẩu; xem và tìm sản phẩm, tồn kho theo biến thể, đánh giá; giỏ hàng, đặt hàng (COD, chuyển khoản, ví điện tử); đơn của tôi, hành trình đơn, mua lại, yêu cầu trả hàng.
- **Admin:** dashboard doanh thu; xác nhận/từ chối đơn (kể cả hàng loạt); quản lý sản phẩm, ảnh, tồn kho, xuất CSV; xử lý trả hàng và hoàn tiền; cấu hình đơn vị vận chuyển và phương thức thanh toán.
- **Shipper:** nhận đơn, cập nhật hành trình, xác nhận giao bằng ảnh đồng kiểm và chữ ký.
- **Hệ thống:** webhook thanh toán ký HMAC, email báo trạng thái chạy theo lịch, soft delete và audit trên mọi bảng.

## Công nghệ

Java 21 · Spring Boot 4.1 (Web MVC, Data JPA, Security, Validation, Mail) · Hibernate · MySQL 8.4 · MapStruct · Lombok · JUnit 5 + H2 · HTML/CSS/JavaScript thuần (ES modules, không cần build) · Docker Compose · Cloudflare Tunnel · Oracle Cloud (ARM64).

## Kiến trúc

```mermaid
flowchart LR
  B[Trình duyệt] -->|HTTPS| CF[Cloudflare]
  CF -->|Tunnel| APP[Spring Boot: REST API + web tĩnh]
  PG[Cổng thanh toán] -->|Webhook HMAC| CF
  APP --> DB[(MySQL 8.4)]
  APP --> FS[(Ảnh upload)]
  APP -. job định kỳ .-> SMTP[SMTP]
```

`controller → service → repository`, DTO tách khỏi entity, mọi response cùng dạng `{ meta: { code, message, errors }, data }`.

### Vòng đời đơn hàng

```mermaid
stateDiagram-v2
  [*] --> PENDING
  PENDING --> CONFIRMED: admin xác nhận / đã thanh toán
  PENDING --> REJECTED: admin từ chối (hoàn kho)
  CONFIRMED --> SHIPPING: shipper nhận đơn
  SHIPPING --> DELIVERED: ảnh + chữ ký
  SHIPPING --> CANCELLED: giao thất bại (hoàn kho)
```

## Điểm kỹ thuật đáng chú ý

- **Không bán âm kho:** khóa bi quan (`SELECT ... FOR UPDATE`) trên tồn kho khi checkout; trừ kho và tạo đơn trong một transaction.
- **Không nhận trùng đơn:** khóa dòng đơn hàng khi xác nhận hoặc shipper nhận; người đến sau nhận `409`.
- **Sửa sản phẩm đồng thời:** optimistic locking (`@Version`), không ghi đè thay đổi của người khác.
- **Webhook thanh toán:** kiểm chữ ký HMAC-SHA256 so sánh constant-time, đối chiếu số tiền, gửi lại nhiều lần không đổi kết quả.
- **Bảo mật:** BCrypt, phân quyền theo vai trò, kiểm chủ sở hữu đơn, upload kiểm magic bytes, quên mật khẩu không tiết lộ email tồn tại.
- **166 test tự động**, gồm test đồng thời cho checkout, xác nhận đơn, nhận đơn, đăng ký và SKU.

## Chạy bằng Docker

```bash
cp .env.example .env   # điền DB_PASSWORD và PAYMENT_WEBHOOK_SECRET
```

```bash
docker compose up -d --build
```

Mở http://localhost:8090. Lần chạy đầu (volume trống) MySQL tự tạo bảng và nạp dữ liệu demo. Đặt lại dữ liệu demo: `docker compose down -v` rồi chạy lại (xóa toàn bộ dữ liệu và ảnh upload).

## Chạy khi phát triển

Cần JDK 21+ và MySQL 8 có database `shop_db`. Tạo bảng bằng [db/schema.sql](db/schema.sql), nạp `seed.sql` → `migration-shipper.sql` → `migration-single-shipment.sql` → `migration-auth.sql` → `seed-full.sql`.

```bash
SPRING_DATASOURCE_PASSWORD=mat_khau_cua_ban ./mvnw spring-boot:run
```

Mở http://localhost:8081. Test dùng H2, không cần MySQL:

```bash
./mvnw test
```

| Biến môi trường | Ý nghĩa |
|---|---|
| `SPRING_DATASOURCE_URL` / `USERNAME` / `PASSWORD` | Kết nối MySQL |
| `SERVER_PORT` | Mặc định `8081` |
| `APP_UPLOAD_DIR` | Thư mục ảnh upload |
| `PAYMENT_WEBHOOK_SECRET` | Khóa ký webhook; để trống thì webhook bị từ chối |
| `SPRING_MAIL_HOST` / `PORT` / `USERNAME` / `PASSWORD`, `MAIL_FROM` | Gửi email thật; không đặt thì chỉ ghi log |

## API

Xác thực bằng HTTP Basic. `/api/admin/**` cần `ADMIN`, `/api/shipper/**` cần `SHIPPER`.

| Nhóm | Endpoint |
|---|---|
| Auth | `POST /api/auth/{register,login,forgot-password,reset-password}` · `GET /api/auth/me` · `PUT /api/auth/password` |
| Catalog (công khai) | `GET /api/categories` · `GET /api/products` · `GET /api/products/{id}` · `.../inventory` · `.../reviews` · `POST .../reviews` (cần đăng nhập) · `GET /api/payment-methods` |
| Giỏ hàng | `GET /api/cart` · `POST /api/cart/items` · `PATCH/DELETE /api/cart/items/{id}` · `POST /api/cart/{calculate,validate,checkout}` |
| Đơn hàng | `GET /api/orders` · `GET /api/orders/{id}` · `.../tracking` · `POST .../returns` |
| Thanh toán | `POST /api/payments/webhook` (header `X-Signature`) |
| Admin: đơn | `GET /api/admin/orders` · `PATCH .../{id}/{confirm,reject}` · `GET /api/admin/dashboard/stats` |
| Admin: sản phẩm | `GET/POST /api/admin/products` · `GET/PUT/DELETE .../{id}` · `GET .../{stats,search,export-csv}` · `POST /api/admin/uploads` |
| Admin: trả hàng | `GET /api/admin/returns` · `GET .../stats` · `PATCH .../{id}` |
| Admin: cấu hình | `GET/POST /api/admin/carriers` · `PATCH .../{id}` · `PATCH /api/admin/payment-methods/{code}` |
| Shipper | `GET /api/shipper/summary` · `GET .../orders/pending` · `POST .../orders/{id}/pickup` · `GET .../shipments` · `PATCH .../shipments/{id}/status` · `POST .../shipments/{id}/deliver` |

Chi tiết từng API, quy ước và dữ liệu demo: [docs/api-details.md](docs/api-details.md). Postman collection: [docs/postman](docs/postman).

## Database

23 bảng, khóa chính UUID `varchar(36)`, có `created_at`, `created_by`, `updated_at`, `updated_by`, `deleted`. Script đầy đủ: [db/schema.sql](db/schema.sql).

<details><summary>Sơ đồ ERD</summary>

```mermaid
erDiagram
    carriers ||--o{ shipments : "carrier_id"
    carts ||--o{ cart_items : "cart_id"
    categories ||--o{ products : "category_id"
    coupons ||--o{ orders : "coupon_id"
    coupons ||--o{ user_coupons : "coupon_id"
    orders ||--o{ order_items : "order_id"
    orders ||--o{ order_notifications : "order_id"
    orders ||--o{ payments : "order_id"
    orders ||--o{ return_requests : "order_id"
    orders ||--o{ shipments : "order_id"
    product_variants ||--o{ cart_items : "product_variant_id"
    product_variants ||--o{ inventory : "product_variant_id"
    product_variants ||--o{ order_items : "product_variant_id"
    products ||--o{ product_images : "product_id"
    products ||--o{ product_variants : "product_id"
    products ||--o{ reviews : "product_id"
    roles ||--o{ user_roles : "role_id"
    shipments ||--o{ tracking_logs : "shipment_id"
    users ||--o{ carts : "user_id"
    users ||--o{ orders : "user_id"
    users ||--o{ password_reset_tokens : "user_id"
    users ||--o{ reviews : "user_id"
    users ||--o{ shipments : "shipper_id"
    users ||--o{ user_coupons : "user_id"
    users ||--o{ user_roles : "user_id"
    payment_methods
```

</details>

## Giới hạn hiện tại

- Chưa giới hạn số lần đăng nhập sai; chưa có JWT.
- Phí ship cố định 30.000đ, giảm giá cố định 5%.
- Chưa tích hợp cổng thanh toán thật, đăng nhập Google/Facebook, bản đồ trực tiếp, tự gán đơn vị vận chuyển.
- Doanh thu trên dashboard chưa trừ đơn đã hoàn tiền.
- Admin vẫn xác nhận được đơn trả online chưa thanh toán.

## Viết vào CV

> **OrderTracking — Hệ thống đặt hàng & theo dõi giao vận** (Java 21, Spring Boot, MySQL, Docker, Cloudflare Tunnel) — https://order.khuatminh.com
> - Thiết kế REST API (50+ endpoint) và CSDL 23 bảng cho ba vai trò khách hàng, admin, shipper.
> - Chống bán vượt tồn kho và nhận trùng đơn bằng pessimistic/optimistic locking; kiểm chứng bằng test đồng thời (166 test tự động).
> - Tích hợp webhook thanh toán xác thực HMAC-SHA256 (idempotent) và job gửi email theo trạng thái đơn.
> - Dựng giao diện responsive từ Figma bằng JavaScript thuần; đóng gói Docker multi-stage, triển khai trên Oracle Cloud ARM64.

Trước khi đưa vào CV, chỉ giữ những phần bạn giải thích được khi phỏng vấn.
