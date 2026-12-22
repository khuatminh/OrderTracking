# Chi tiết API và dữ liệu demo

Phần auth dùng HTTP Basic và user/role trong database.

## Các file chính

- `config/SecurityConfig.java`: BCrypt, bật HTTP Basic, yêu cầu đăng nhập; `/api/admin/**` cần role ADMIN.
- `config/CustomUserDetailService.java`: tìm user, đọc password hash và danh sách quyền; bỏ tài khoản và quyền đã xóa mềm.
- `repository/UserRepository.java`: truy vấn user theo username.
- `controller/AuthController.java`: API `GET /api/auth/me` để thử xác thực.
- `security/SecurityUtils.java`: lấy username hiện tại từ `SecurityContextHolder`; các controller không cần nhận tham số `Authentication`.
- `mapper/CartItemMapper.java`: MapStruct chuyển CartItem và các giá trị đã tính sang CartItemResponse.
- `mapper/OrderMapper.java`: MapStruct tạo Order/OrderItem từ dữ liệu đã kiểm tra và chuyển Order sang OrderResponse.

Spring tự sử dụng `UserDetailsService` và `PasswordEncoder` đã khai báo để kiểm tra username/password. Tên role trong database dùng `USER`, `ADMIN` hoặc `ROLE_USER`, `ROLE_ADMIN`.

## Thử bằng Postman

1. Đã seed vào `shop_db` hai tài khoản demo bên dưới. Có thể chạy lại `seed.sql` để bổ sung dữ liệu còn thiếu; script không ghi đè dữ liệu đã có.
2. Chạy `./mvnw spring-boot:run` với cấu hình MySQL hiện có.
3. Gửi `GET http://localhost:8080/api/auth/me`.
4. Chọn Authorization → Basic Auth, nhập username và mật khẩu gốc.
5. Đúng thông tin: HTTP 200 và JSON chứa `data.username`; sai hoặc thiếu thông tin: HTTP 401.

| Username | Mật khẩu | Role |
|---|---|---|
| `admin_demo` | `Admin123!` | ADMIN |
| `user_demo` | `User123!` | USER |

`seed.sql` chỉ tạo 2 role, 2 user và 2 liên kết user-role. Mật khẩu được lưu dưới dạng BCrypt. Cấu hình datasource đã trỏ tới `shop_db`, nơi có các bảng của project.

Xác thực chỉ dùng HTTP Basic (chưa dùng JWT). Rule: `/api/admin/**` cần ADMIN, `/api/shipper/**` cần SHIPPER. Đăng ký và quên mật khẩu: xem mục "Đăng ký / Đăng nhập / Quên mật khẩu" bên dưới.

Response lỗi xác thực dùng `BaseResponse` qua `AuthenticationEntryPoint` (401) và `AccessDeniedHandler` (403). HTTP Basic vẫn trả header `WWW-Authenticate` khi xác thực thất bại. Không có cơ chế tự tạo role/tài khoản khi khởi động; dữ liệu demo được thêm bằng SQL.

## 6 API màn hình Giỏ hàng & Kiểm tra tồn kho

Thiết kế tham chiếu: [màn hình đầu tiên trong Figma](https://www.figma.com/design/6dg5a6qbFCTKg62JoVzE7C/Tracking-Order--Copy-?node-id=1-3077).

Code gồm `CartController`, interface `service/CartService`, class xử lý `service/impl/CartServiceImpl`, các repository JPA và DTO. Controller trả `ResponseEntity<BaseResponse<T>>` để đặt HTTP status và bọc dữ liệu; service trả DTO. DTO dùng `public class` và Lombok để tạo getter, setter, constructor. `RestExceptionHandler` chuyển exception sang cùng cấu trúc `BaseResponse`.

Project dùng MapStruct 1.6.3 với mapper là Spring bean, inject qua constructor vào service. `pom.xml` cấu hình annotation processor cho Lombok, MapStruct và `lombok-mapstruct-binding`. Các implementation được sinh trong `target/generated-sources/annotations` khi build; sửa interface mapper thay vì sửa code được sinh.

Các phép tính tiền, đánh giá tồn kho, kiểm tra người dùng và khóa database nằm trong service. Mapper nhận các giá trị đã tính để điền DTO. Khi tạo Order và OrderItem, mapper chỉ gán các trường được khai báo rõ, để ID được JPA sinh mới. Thêm field vào DTO mà chưa có mapping sẽ gây lỗi compile nhờ `unmappedTargetPolicy = ERROR`.

Response thành công gồm `meta` và `data`; `meta` chứa `code`, `message`. `BaseResponse.ofSuccess(data)` tạo body có `meta.code` 200; `BaseResponse.ofCreated(data)` tạo body có `meta.code` 201 cho checkout. HTTP status thực tế được đặt bằng `ResponseEntity`. Ví dụ `GET /api/auth/me`:

```json
{
  "meta": {
    "code": 200,
    "message": "Thành công"
  },
  "data": {
    "username": "user_demo"
  }
}
```

Các trường giỏ hàng và đơn hàng nằm trong `data`, ví dụ `data.items`, `data.canCheckout`, `data.totalAmount`, `data.id`. Response lỗi có `meta.code`, `meta.message`, `data: null`; lỗi validation có thêm `meta.errors` là danh sách `{field, message}`. FE đọc `meta.code` để phân biệt lỗi và `meta.message` để hiển thị.

`ApplicationException` chứa `code`, `httpStatus`, `message`. Các lỗi nghiệp vụ được khai báo bằng `public static final` trong `ApplicationErrors`, ví dụ:

```java
if (request.getItemIds() == null || request.getItemIds().isEmpty()) {
    throw ApplicationErrors.CART_SELECTION_REQUIRED;
}

return cartItemRepository.findByIdAndCartIdAndDeletedFalse(itemId, cart.getId())
        .orElseThrow(() -> ApplicationErrors.CART_ITEM_NOT_FOUND);
```

| Lỗi nghiệp vụ | HTTP status | `meta.code` |
|---|---|---|
| Không tìm thấy giỏ | 404 | 404001 |
| ID được chọn không tồn tại, đã xóa hoặc không thuộc giỏ hiện tại | 404 | 404002 |
| Service checkout được gọi mà không có lựa chọn | 400 | 400002 |
| Cập nhật số lượng vượt tồn kho hoặc món không khả dụng | 409 | 409001 |
| Các món được chọn chưa thể checkout | 409 | 409002 |

Ví dụ không tìm thấy món trong giỏ, HTTP 404:

```json
{
  "meta": {
    "code": 404002,
    "message": "Không tìm thấy sản phẩm trong giỏ hàng"
  },
  "data": null
}
```

Validation trả HTTP 400, `meta.code` 400 và các thông báo trong `meta.errors`. Lỗi hệ thống ngoài dự kiến được ghi log và trả HTTP 500 với thông báo chung.

Chọn Basic Auth trong Postman: `user_demo` / `User123!`.

| Method | Đường dẫn | Chức năng |
|---|---|---|
| GET | `/api/cart` | Xem giỏ, giá, tồn kho và tổng tiền |
| PATCH | `/api/cart/items/{itemId}` | Đặt số lượng mới, trả giỏ đã tính lại |
| DELETE | `/api/cart/items/{itemId}` | Xóa mềm một món, trả giỏ đã tính lại |
| POST | `/api/cart/calculate` | Tính tiền và kiểm tra tồn kho chỉ cho các dòng được chọn |
| POST | `/api/cart/validate` | Không có body: kiểm tra cả giỏ; có `itemIds`: kiểm tra lựa chọn |
| POST | `/api/cart/checkout` | Tạo đơn PENDING và trừ kho chỉ cho các dòng được chọn |

Mọi thao tác đều lấy giỏ theo người đang đăng nhập. Client không truyền user ID hoặc tổng tiền. Không thể sửa hoặc xóa món của tài khoản khác.

Các hàm của `CartService` tự lấy username qua `SecurityUtils.getCurrentUsername()` từ `SecurityContextHolder`. Controller gọi `getCart()`, `updateQuantity(itemId, quantity)`, `removeItem(itemId)` và `checkout(request)` mà không truyền username.

Khi tick hoặc bỏ tick sản phẩm, FE gửi `POST /api/cart/calculate` với body:

```json
{
  "itemIds": [
    "00000000-0000-4000-8000-000000000601",
    "00000000-0000-4000-8000-000000000602"
  ]
}
```

`itemIds` là ID của dòng `CartItem` lấy từ `GET /api/cart`, không phải product ID hoặc variant ID. Response vẫn là `BaseResponse<CartResponse>`, nhưng `data.items`, các số tiền và `data.canCheckout` chỉ áp dụng cho lựa chọn. Số lượng và giá được đọc từ DB; client chỉ gửi các ID. Với dữ liệu demo ban đầu, chọn hai dòng trên cho subtotal 19.736.000đ, giảm 986.800đ, ship 30.000đ, tổng 18.779.200đ; món hết hàng không được chọn không chặn checkout.

`{"itemIds":[]}` trả tổng 0, phí ship 0 và `canCheckout: false`. Danh sách bị thiếu/null hoặc chứa ID trống trả 400. ID không tồn tại, đã xóa hoặc thuộc giỏ khác trả 404 cho toàn bộ lựa chọn. ID trùng được tính một lần.

Checkout bắt buộc gửi `itemIds` cùng thông tin nhận hàng. Muốn mua toàn bộ giỏ, FE gửi tất cả ID đang chọn; thiếu danh sách hoặc danh sách rỗng trả HTTP 400 với lỗi validation ở `meta.errors`. Checkout tính lại tiền và kiểm tra tồn kho trong transaction; kết quả calculate trước đó không giữ giá hoặc giữ hàng. Sau checkout, chỉ các dòng được chọn bị xóa mềm; các dòng còn lại vẫn ở trong giỏ.

### Quy ước tiền và tồn kho

- Tiền lưu và trả về bằng `Long`, đơn vị **VND**, không có phần thập phân.
- Giảm giá demo là **5% subtotal**, làm tròn tới đồng gần nhất theo HALF_UP.
- Phí vận chuyển demo **30.000đ** nếu lựa chọn có món; lựa chọn rỗng có phí 0. `GET /api/cart` vẫn tính trên cả giỏ.
- Đổi phí và tỷ lệ giảm tại `SHIPPING_FEE`, `DISCOUNT_RATE` trong `CartServiceImpl`.
- Stock status gồm `IN_STOCK`, `LIMITED_STOCK` (còn từ 1 đến 5), `OUT_OF_STOCK` và `UNAVAILABLE`.
- `canCheckout` chỉ true khi lựa chọn có món, sản phẩm còn hoạt động và đủ hàng cho tổng số lượng được chọn của từng biến thể, kể cả khi nhiều dòng giỏ dùng chung biến thể.
- Validate chỉ kiểm tra; không giữ chỗ tồn kho giữa hai request. Checkout kiểm tra lại dưới khóa database và trừ hàng trong cùng transaction. Chưa có hệ thống reservation, thanh toán hoặc gọi hãng vận chuyển.
- Mỗi dòng giỏ tạo một order item riêng, lấy số lượng trực tiếp từ dòng giỏ. Nếu một biến thể có nhiều dòng inventory, tồn khả dụng là tổng các dòng đang hoạt động.

### Dữ liệu demo của màn hình

Đã chạy `seed-cart.sql` trên `shop_db`: 1 danh mục, 3 sản phẩm, 5 biến thể, 5 dòng tồn kho và giỏ của `user_demo` với 3 món. Script có thể chạy lại; cập nhật tên và mô tả demo bằng tiếng Việt, không đặt lại giá, tồn kho hay trạng thái đã thay đổi. Hai biến thể bổ sung là vòng bi loại B (1.450.000đ, tồn ban đầu 15) và dây cáp 10 mét (390.000đ, tồn ban đầu 10). Chạy `seed.sql` trước nếu dùng database khác.

| SKU | Giá VND | Số lượng trong giỏ | Tồn kho |
|---|---:|---:|---:|
| IND-7729-PX | 1.240.500 | 12 | 20 |
| HUB-990-MOD | 4.850.000 | 1 | 2 |
| CAB-441-EXT | 215.750 | 5 | 0 |

Các mức giá là dữ liệu demo VND. `thumbnail` lấy từ `products.product_thumb`; seed để trống để bạn bổ sung URL ảnh sau.

Giỏ ban đầu: subtotal **20.814.750đ**, giảm **1.040.738đ**, ship **30.000đ**, tổng **19.804.012đ**. `canCheckout` là false do món thứ ba hết hàng.

### Thử theo thứ tự trong Postman

1. `GET /api/cart`: lấy danh sách cùng ID của từng món.
2. `PATCH /api/cart/items/00000000-0000-4000-8000-000000000601` với Body → raw → JSON:

```json
{"quantity": 2}
```

Số lượng hợp lệ từ 1 đến 10000. Số lượng vượt tồn kho hoặc sản phẩm không còn khả dụng trả 409; request sai trả 400. Muốn xóa món dùng DELETE thay vì quantity bằng 0.

3. Gửi `POST /api/cart/calculate` với `itemIds` gồm dòng 601 và 602 như ví dụ trên. Không cần xóa dòng 603 đang hết hàng.
4. Có thể gọi `POST /api/cart/validate` với cùng body để kiểm tra lựa chọn; không gửi body thì endpoint vẫn kiểm tra toàn bộ giỏ.
5. `POST /api/cart/checkout` với body có cùng các ID được chọn:

```json
{
  "itemIds": [
    "00000000-0000-4000-8000-000000000601",
    "00000000-0000-4000-8000-000000000602"
  ],
  "recipientName": "Nguyễn Minh",
  "recipientPhone": "0901234567",
  "shippingAddress": "123 Nguyễn Trãi, Hà Nội"
}
```

Thành công trả HTTP 201, ID đơn, trạng thái `PENDING` và các số tiền VND trong `data`. Sau bước PATCH đặt số lượng dòng 601 thành 2, tổng của lựa chọn trên là 6.994.450đ. Lựa chọn rỗng trả 400; thiếu hàng hoặc sản phẩm ngừng hoạt động trả 409; chọn lại dòng đã mua trả 404. Tất cả thay đổi đơn hàng, tồn kho và giỏ được commit hoặc rollback cùng nhau.

Sau checkout ví dụ trên, GET giỏ vẫn trả dòng 603 chưa được chọn. Seed không tự thêm lại các món đã xóa hoặc mua; dùng `POST /api/cart/items` (mục "Thêm vào giỏ hàng" bên dưới) để thêm lại.

## Kiểm tra

Chạy `./mvnw test`. Test dùng H2 trong bộ nhớ và tự tạo dữ liệu thử, không kết nối MySQL đang phát triển.

## Chi tiết đơn hàng

`GET /api/orders/{orderId}` trả sản phẩm, giá đã chốt, thông tin người nhận và thanh toán. API yêu cầu đăng nhập và chỉ trả đơn của chính người dùng hiện tại.

Hành trình đơn nằm ở API riêng `GET /api/orders/{orderId}/tracking` (xem mục bên dưới); response chi tiết vẫn không có trường `tracking`. Dùng `ResponseEntity<BaseResponse<T>>`, MapStruct và các bảng sẵn có; không cần migration database.

Xem [docs giải thích API, luồng xử lý và cách gọi](order-detail-tracking.md). Phần dashboard/quản lý đơn Admin để triển khai sau.

Dữ liệu mẫu: chạy `seed.sql` rồi [seed-order-tracking.sql](seed-order-tracking.sql). Đăng nhập `user_demo` / `User123!`; đơn đang giao có ID `70000000-0000-4000-8000-000000000701`. Dữ liệu shipment/tracking có sẵn trong seed được giữ lại, API chi tiết không đọc các bảng này.

Import [collection Postman với 8 request mẫu](order-tracking.postman_collection.json). Các trạng thái mẫu và lệnh curl nằm trong [docs API](order-detail-tracking.md).

## 6 API màn hình Quản lý sản phẩm (CMS) & Tồn kho

Tất cả nằm dưới `/api/admin/products`, chỉ tài khoản có role `ADMIN` gọi được (401 nếu chưa đăng nhập, 403 nếu không phải admin). Response đều bọc trong `BaseResponse`.

| # | Comment Figma | Endpoint |
|---|---|---|
| 1 | Thêm mới sản phẩm | `POST /api/admin/products` → 201 |
| 2 | Tính toán tổng sản phẩm tồn kho | `GET /api/admin/products/stats` |
| 3 | Lấy danh sách sản phẩm | `GET /api/admin/products?categoryId=&page=0&size=10` |
| 4 | Lấy chi tiết sản phẩm | `GET /api/admin/products/{productId}` |
| 5 | Sửa thông tin sản phẩm | `PUT /api/admin/products/{productId}` |
| 6 | Search sản phẩm | `GET /api/admin/products/search?keyword=&page=0&size=10` |

Body của POST và PUT (form "Chi tiết sản phẩm"):

```json
{
  "name": "Nike Air Max Velocity",
  "sku": "NK-AM-2024-RD",
  "categoryId": "<id danh mục>",
  "price": 2450000,
  "stock": 124,
  "description": "Dòng giày thể thao mới nhất 2024...",
  "thumbnail": "https://cdn.example.com/nike.png"
}
```

- Một sản phẩm trên màn hình = một `Product`. Thêm mới tạo kèm một biến thể "Mặc định" và một dòng `inventory`. SKU, giá và tồn kho trong form là của biến thể chính, tức biến thể còn hoạt động được tạo sớm nhất.
- Cột số lượng ở danh sách và `totalStock` là tổng tồn của mọi biến thể. `stockStatus` là `OUT_OF_STOCK` khi bằng 0, `LOW_STOCK` khi từ 1 đến 10, còn lại là `IN_STOCK`.
- `stats` trả `totalInventoryValue` (tổng giá × tồn, VND), `totalProducts`, `totalStock`, `lowStockProducts`, `outOfStockProducts`.
- Search khớp tên hoặc SKU, không phân biệt hoa thường. `keyword` rỗng trả 400. Danh sách phân trang có `items`, `page`, `size`, `totalElements`, `totalPages`; `size` tối đa 100.
- Lỗi: SKU trùng trả 409 (`409003`, kể cả khi hai request tạo cùng SKU đồng thời hoặc SKU thuộc biến thể đã xóa mềm), sửa từ dữ liệu cũ trả 409 (`409004`), không tìm thấy sản phẩm trả 404 (`404004`), không tìm thấy danh mục trả 404 (`404005`), body sai trả 400 kèm `meta.errors`.
- Sản phẩm, biến thể và dòng tồn kho đã xóa mềm không được tính.

### Sửa sản phẩm: optimistic locking

Cần chạy `migration-products-version.sql` một lần để thêm cột `products.version` (`BIGINT NOT NULL DEFAULT 0`). Script chạy lại an toàn.

1. Khi mở form, `GET /api/admin/products/{id}` trả thêm `data.version`.
2. Khi bấm "Lưu thay đổi", `PUT` gửi lại đúng giá trị đó: `{ ...các trường như POST..., "version": 3 }`. Thiếu `version` trả 400.
3. Nếu từ lúc mở form đã có người khác lưu sản phẩm này, `version` gửi lên sẽ cũ hơn trong DB. Khi đó API trả **409** (`409004`, "Dữ liệu đã được người khác cập nhật, vui lòng tải lại trang") và không ghi gì. FE nên tải lại chi tiết rồi cho admin sửa lại.
4. Lưu thành công thì `version` tăng 1 và trả về trong `data.version`, kể cả khi chỉ đổi giá, SKU hay tồn kho. FE dùng giá trị mới này cho lần lưu tiếp theo.
5. Hai lần lưu đúng cùng một thời điểm từ cùng một `version`: cả hai đều qua bước so sánh, nhưng `UPDATE ... WHERE version = ?` ở DB chỉ cho một lần thành công, lần còn lại cũng nhận 409.

`version` chỉ phát hiện việc **admin khác** sửa. Khách checkout chỉ trừ tồn kho, không đổi `version`. Nếu khách mua trong lúc admin đang mở form thì giá trị tồn kho admin nhập vẫn được lưu đè; đây là quyết định có chủ ý, coi số admin nhập là số kiểm kê thực tế. Checkout luôn khóa dòng tồn kho nên không bao giờ bán quá số đang có.

### Dữ liệu demo của màn hình Quản lý sản phẩm

Chạy `seed-products.sql` sau `seed.sql`:

```bash
mysql -uroot -p --default-character-set=utf8mb4 < seed-products.sql
```

Script thêm 5 danh mục, 16 sản phẩm (1 sản phẩm đã xóa mềm), 18 biến thể, 18 dòng tồn kho và 3 ảnh phụ, với id bắt đầu bằng `80000000-`. Dữ liệu phủ đủ các trường hợp:

- còn hàng: Nike, Folio, Keychron;
- sắp hết hàng: Sony còn 8, Montblanc còn 3, Converse còn 1, Thảm yoga còn đúng 10;
- hết hàng: Nordic Watch, Parker;
- nhiều biến thể: Adidas có 2 size, tổng 8; Găng tay có M = 11 và L = 0, tổng 11;
- một biến thể có 2 dòng tồn kho: Keychron, 30 + 15;
- chưa có dòng tồn kho nào: JBL Flip 6, được tính là hết hàng;
- đã xóa mềm: Ray-Ban, không xuất hiện trên CMS.

Chạy lại an toàn nhờ `ON DUPLICATE KEY UPDATE id = id`: bản ghi trùng id hoặc trùng `sku` được giữ nguyên, không ghi đè.

## Xác nhận / Từ chối đơn hàng (Admin)

Màn hình Figma "Xác nhận Đơn hàng (Admin/Seller)". Chỉ role `ADMIN` gọi được (401 nếu chưa đăng nhập, 403 nếu không phải admin). Không có body. Response là `BaseResponse<OrderResponse>`, giống response checkout.

| Method | Đường dẫn | Chức năng |
|---|---|---|
| PATCH | `/api/admin/orders/{orderId}/confirm` | `PENDING` → `CONFIRMED`, không đụng tồn kho |
| PATCH | `/api/admin/orders/{orderId}/reject` | `PENDING` → `REJECTED`, hoàn tồn kho, cập nhật payment |

**State machine** nằm trong `entity/OrderStatus.java`: mỗi trạng thái khai báo các trạng thái được phép chuyển tới. Chuyển sai luồng (ví dụ từ chối đơn đã xác nhận, hoặc từ chối hai lần) trả **409** `409005`. Không tìm thấy đơn hoặc đơn đã xóa mềm trả 404 `404003`.

- **Xác nhận** chỉ đổi trạng thái vì tồn kho đã bị trừ lúc checkout.
- **Từ chối** làm ngược lại checkout trong cùng một transaction:
  - cộng lại số lượng của từng `order_item` vào tồn kho. Checkout có thể trừ từ nhiều dòng inventory, nên phần hoàn được cộng hết vào dòng đầu tiên; tổng tồn vẫn đúng. Nếu dòng inventory cũ đã bị xóa mềm thì tạo dòng mới;
  - payment `PAID` (đã chuyển khoản) → `REFUND_PENDING`; payment `PENDING` (COD chưa thu) → `CANCELLED`.
- **Chống bấm cùng lúc**: service đọc đơn bằng `SELECT ... FOR UPDATE` (`OrderRepository.findForUpdate`). Hai admin bấm "Xác nhận" và "Từ chối" cùng lúc thì request sau phải chờ. Khi được chạy, nó thấy trạng thái đã đổi và nhận 409. Nhờ vậy kho không bao giờ bị hoàn hai lần.

Thử nhanh với dữ liệu seed: đơn `70000000-0000-4000-8000-000000000702` đang `PENDING`, đăng nhập Basic Auth `admin_demo` / `Admin123!`:

```bash
curl -u admin_demo:Admin123! -X PATCH http://localhost:8081/api/admin/orders/70000000-0000-4000-8000-000000000702/confirm
```

## Hành trình đơn hàng (Tracking)

Màn hình Figma "Chi tiết & Theo dõi hành trình đơn hàng". `GET /api/orders/{orderId}/tracking`, yêu cầu đăng nhập và chỉ trả đơn của chính người dùng (đơn của người khác hoặc không tồn tại trả 404 `404003`).

| Trường trong `data` | Lấy từ |
|---|---|
| `orderId`, `orderStatus` | `orders` |
| `trackingNumber`, `shipmentStatus`, `shippedAt`, `deliveredAt`, `estimatedDeliveryAt` | shipment **mới nhất** của đơn (`shipments`, bỏ dòng xóa mềm) |
| `carrierName`, `carrierCode`, `carrierPhone` | `carriers`, nạp chung query với shipment bằng `@EntityGraph` |
| `daysRemaining` | số ngày từ hôm nay tới `estimatedDeliveryAt`, không âm; `null` nếu đã giao hoặc chưa có ngày dự kiến |
| `currentLocation` | `location` của mốc mới nhất có ghi vị trí |
| `timeline[]` | `tracking_logs` của shipment, **mới nhất ở đầu**: `status`, `location`, `note`, `actor` (= `created_by`), `occurredAt`; mốc cuối luôn là `ORDER_PLACED` lấy từ `orders.created_at` |

- Đơn chưa có shipment (`PENDING`, `CONFIRMED`) vẫn trả 200: các trường shipment là `null`, timeline chỉ có `ORDER_PLACED`.
- Mỗi đơn có tối đa **một** shipment (`shipments.order_id` là UNIQUE); giao thất bại thì đơn bị hủy, không giao lại.
- Luôn chạy đúng **3 query** (order, shipment + carrier, logs) dù timeline dài bao nhiêu. `OrderTrackingApiTests` kiểm tra điều này.

Thử với seed: đăng nhập `user_demo` / `User123!`, đơn `70000000-0000-4000-8000-000000000701` đang giao (3 mốc + ORDER_PLACED), `...0703` đã giao, `...0704` đã hủy vì giao thất bại, `...0702` chưa có shipment.

```bash
curl -u user_demo:User123! http://localhost:8081/api/orders/70000000-0000-4000-8000-000000000701/tracking
```

## API Shipper (Lấy hàng, Cập nhật trạng thái, Xác nhận giao)

Màn hình Figma "Xác nhận Giao/Nhận (Shipper & Customer)" và "Cập nhật trạng thái giao hàng (Shipper)". Mọi API dưới `/api/shipper/**` cần role `SHIPPER` (401 nếu chưa đăng nhập, 403 với USER/ADMIN).

**Chạy `migration-shipper.sql` một lần** (sau `seed.sql`). Script thêm vào `shipments` các cột `shipper_id`, `proof_photo_url`, `signature_url`, đồng thời thêm role `SHIPPER` và tài khoản `shipper_demo` / `Shipper123!`. Chạy lại an toàn.

**Sau đó chạy `migration-single-shipment.sql`** để thêm UNIQUE trên `shipments.order_id`. Nếu DB còn đơn có nhiều shipment (dữ liệu cũ), script chỉ liệt kê các đơn đó và không thêm ràng buộc.

| Method | Đường dẫn | Chức năng |
|---|---|---|
| GET | `/api/shipper/orders/pending` | Hàng đợi: đơn `CONFIRMED` chờ lấy hàng, cũ nhất trước, kèm `totalQuantity` |
| POST | `/api/shipper/orders/{orderId}/pickup` | Quét mã đơn → tạo shipment `PICKED_UP` gán cho mình, đơn → `SHIPPING` (201) |
| GET | `/api/shipper/shipments` | Các kiện mình đang giữ (`PICKED_UP`, `IN_TRANSIT`, `AT_SORT_FACILITY`) kèm thông tin người nhận |
| PATCH | `/api/shipper/shipments/{id}/status` | `{"status","location","note"}`: `IN_TRANSIT`, `AT_SORT_FACILITY` hoặc `FAILED` (bắt buộc `note` = lý do) |
| POST | `/api/shipper/shipments/{id}/deliver` | `multipart/form-data`: `photo`, `signature` (PNG/JPEG ≤ 5MB), `location` tùy chọn → `DELIVERED` |

Luồng trạng thái:

```
Đơn:      PENDING ─confirm→ CONFIRMED ─pickup→ SHIPPING ─deliver→ DELIVERED
                                                   │
                                                   └─ FAILED → CANCELLED  (hoàn kho + payment, không giao lại)
Shipment: PICKED_UP → IN_TRANSIT ⇄ AT_SORT_FACILITY → DELIVERED | FAILED
```

- **Nhận kiện**: khóa dòng order (`SELECT ... FOR UPDATE`). Hai shipper quét cùng một đơn thì chỉ một người nhận được, người kia nhận 409 `409005`. Carrier được tự chọn: đơn vị đang hoạt động, thêm sớm nhất. Không có carrier nào hoạt động thì trả 409 `409007`. Mã vận đơn có dạng `SHP-yyyyMMdd-XXXXXXXX`, ngày giao dự kiến là sau 3 ngày.
- **Giao thất bại** (`FAILED`, bắt buộc lý do): mỗi đơn chỉ giao một lần nên đơn chuyển `CANCELLED`, hàng được cộng trả về kho, payment `PAID` → `REFUND_PENDING`, `PENDING` → `CANCELLED` (giống admin từ chối).
- Mỗi thao tác ghi một dòng `tracking_logs`, với `created_by` là shipper. Khách xem ngay được qua `GET /api/orders/{id}/tracking`.
- `PICKED_UP` chỉ tạo được qua pickup; `DELIVERED` chỉ qua `/deliver` vì cần bằng chứng. Gửi 2 trạng thái này vào `/status` trả 409 `409006`. Kiện của shipper khác trả 404 `404006`.
- **Hoàn tất giao**: shipment và đơn chuyển sang `DELIVERED`, lưu `deliveredAt`. Payment COD đang `PENDING` chuyển sang `PAID` (shipper đã thu tiền).
- **Upload file**: loại file được kiểm tra bằng **magic bytes** (vài byte đầu của file), không tin `Content-Type` do client gửi. File sai hoặc thiếu trả 400 `400005`. File được lưu tại `app.upload-dir` (mặc định `./uploads/shipments/{shipmentId}/`), DB lưu URL `/uploads/...`. Nếu transaction rollback sau khi đã ghi file, file bị xóa (`TransactionSynchronization`), nên không có file mồ côi. Hiện chưa có endpoint để tải/xem ảnh.

Thử với seed: admin xác nhận đơn `...0702` (xem mục Xác nhận đơn), rồi:

```bash
curl -u shipper_demo:Shipper123! -X POST http://localhost:8081/api/shipper/orders/70000000-0000-4000-8000-000000000702/pickup
```

```bash
curl -u shipper_demo:Shipper123! -X POST http://localhost:8081/api/shipper/shipments/<shipmentId>/deliver -F photo=@photo.jpg -F signature=@signature.png
```

## Thống kê Dashboard (Admin)

Màn hình Figma "Bảng điều khiển & Quản lý đơn hàng (Admin)", và ô "Thống kê ngày hôm nay" ở màn Xác nhận đơn. Chỉ role `ADMIN` gọi được.

`GET /api/admin/dashboard/stats?from=yyyy-MM-dd&to=yyyy-MM-dd` (tính cả 2 đầu):

- bỏ trống cả hai: **từ đầu tháng tới hôm nay** (MTD, ô "Total Revenue (MTD)");
- `from=to=<hôm nay>`: thống kê trong ngày;
- `from` sau `to` hoặc khoảng dài hơn 366 ngày trả 400 `400006`; sai định dạng ngày trả 400.

| Trường trong `data` | Ý nghĩa |
|---|---|
| `totalOrders`, `ordersByStatus` | Số đơn tạo trong kỳ, theo từng trạng thái. Luôn đủ mọi trạng thái (không có đơn thì = 0) để FE không phải kiểm tra key |
| `revenue` | Tổng `totalAmount` các đơn `DELIVERED` tạo trong kỳ (VND) |
| `previousRevenue`, `revenueGrowthPercent` | Doanh thu của **kỳ liền trước cùng số ngày** và % thay đổi (1 chữ số thập phân). `null` khi kỳ trước = 0, vì không chia cho 0 được |
| `totalShipments`, `failedShipments`, `failureRatePercent` | Shipment tạo trong kỳ, số `FAILED` và tỉ lệ lỗi |
| `carriers[]` | "Carrier Distribution": `carrierName`, `shipments`, `failedShipments`, `percent`; nhiều shipment nhất ở đầu |

Cách tính:

- Chỉ dùng **3 query `GROUP BY`** (đơn theo trạng thái kỳ này, kỳ trước, shipment theo carrier), không nạp từng đơn lên bộ nhớ. Số query không đổi dù có bao nhiêu đơn; `AdminDashboardApiTests` kiểm tra điều này.
- Khoảng thời gian là nửa mở `[00:00 ngày from, 00:00 ngày sau to)`, nên đơn tạo lúc 23:59:59 ngày cuối vẫn được tính.
- Phần trăm dùng `BigDecimal`, làm tròn `HALF_UP` 1 chữ số. Bỏ qua dữ liệu đã xóa mềm. Mọi số liệu tính theo **ngày tạo** đơn/shipment.

```bash
curl -u admin_demo:Admin123! "http://localhost:8081/api/admin/dashboard/stats"
```

## Đăng ký / Đăng nhập / Quên mật khẩu

Màn hình Figma "Đăng nhập / Đăng ký - Đa phân quyền". 4 API dưới đây **không cần đăng nhập**. **Chạy `migration-auth.sql` một lần**: script tạo bảng `password_reset_tokens` và unique index cho `users.username`.

| Method | Đường dẫn | Body | Kết quả |
|---|---|---|---|
| POST | `/api/auth/register` | `name, email, phone, dob, password` | 201, tài khoản khách hàng (`USER`) |
| POST | `/api/auth/login` | `login` (username/email/SĐT), `password`, `role` (tùy chọn) | 200, `username`, `name`, `roles` |
| POST | `/api/auth/forgot-password` | `email` | 200, luôn cùng một thông báo |
| POST | `/api/auth/reset-password` | `token`, `newPassword` | 200, đổi mật khẩu |

**Đăng ký**
- Email (chuyển chữ thường) đồng thời là username, tối đa 50 ký tự. SĐT gồm 10-11 số, bắt đầu bằng 0. Mật khẩu 8-72 ký tự, có chữ và số; giới hạn 72 vì BCrypt chỉ dùng 72 byte đầu.
- Tự đăng ký luôn là `USER`; tài khoản SHIPPER/ADMIN không tự đăng ký được.
- Email hoặc SĐT đã có trả 409 `409008`. Hai request đăng ký cùng email cùng lúc đều qua được bước kiểm tra `exists`; khi đó **unique index** ở DB chặn request thứ hai và service đổi lỗi DB thành 409 (`RegisterConcurrencyTests`).

**Đăng nhập**
- `POST /api/auth/login` chỉ **kiểm tra** tài khoản + mật khẩu và trả `username`, `name`, `roles`; **không phát token**. Các request sau vẫn gửi **HTTP Basic** bằng `username` trả về + mật khẩu (Basic Auth chỉ tra theo username, không nhận email/SĐT).
- `login` nhận username, email hoặc SĐT. Sai mật khẩu và không có tài khoản trả **cùng** lỗi 401 `401001`. Khi không tìm thấy tài khoản, service vẫn so với một hash giả, để thời gian phản hồi không cho đoán được email nào tồn tại.
- `role` là tab vai trò trên màn đăng nhập (`USER`, `SHIPPER`, `ADMIN`). Tài khoản không có vai trò đó trả 403 `403001`.
- Chưa có JWT/refresh token hay giới hạn số lần đăng nhập sai. API chạy stateless: không tạo session, mỗi request phải tự gửi Basic Auth.

**Quên / đặt lại mật khẩu**
- Mã là 32 byte ngẫu nhiên (`SecureRandom`), hết hạn sau 15 phút và dùng 1 lần. Xin mã mới thì mã cũ mất hiệu lực. DB **chỉ lưu SHA-256** của mã.
- `forgot-password` trả cùng một response dù email có tồn tại hay không.
- Mã sai, đã dùng hoặc hết hạn trả 400 `400007`. Dòng token bị khóa khi dùng, nên một mã không đổi được mật khẩu hai lần.
- Email gửi qua SMTP khi đặt `SPRING_MAIL_*`; không cấu hình thì `LoggingPasswordResetNotifier` in mã ra log (mức WARN) để thử khi dev.

```bash
curl -X POST http://localhost:8081/api/auth/login -H "Content-Type: application/json" -d '{"login":"user_demo","password":"User123!"}'
```

## Thêm vào giỏ hàng

Nút "Thêm vào giỏ hàng" trên màn Figma "Chi tiết Sản phẩm". Yêu cầu đăng nhập.

`POST /api/cart/items` với body `{"productVariantId": "<id biến thể>", "quantity": 2}` (số lượng từ 1 đến 10000). Response giống `GET /api/cart`: cả giỏ đã tính lại tiền và tồn kho.

- **Upsert**: chưa có giỏ thì tạo giỏ. Biến thể đã có trong giỏ thì **cộng dồn** vào dòng cũ, chưa có thì tạo dòng mới.
- Tổng số lượng sau khi cộng vượt tồn kho, hoặc sản phẩm đã ngừng bán, trả 409 `409001`. Giỏ giữ nguyên vì transaction rollback.
- Cộng dồn vượt 10000 trả 400 `400008`. Biến thể không tồn tại hoặc đã xóa trả 404 `404007`.
- **Chống bấm 2 lần cùng lúc**: service khóa dòng `users` của người đang đăng nhập (`SELECT ... FOR UPDATE`) trước khi tìm/tạo giỏ. Các lần "Thêm vào giỏ" của **cùng một người** chạy lần lượt, nên không sinh 2 giỏ hay 2 dòng cho cùng một biến thể. Người khác không bị chặn. `AddToCartTransactionTests` cho 4 thread cùng thêm 1 sản phẩm và kiểm tra kết quả là 1 giỏ, 1 dòng, số lượng 4.

```bash
curl -u user_demo:User123! -X POST http://localhost:8081/api/cart/items -H "Content-Type: application/json" -d '{"productVariantId":"<id>","quantity":1}'
```

## Dữ liệu demo đầy đủ (`seed-full.sql`)

Seed nhiều dữ liệu cho **tất cả** các bảng để thử mọi màn hình. Thứ tự chạy trên một DB mới:

```bash
mysql -u root -p --default-character-set=utf8mb4 < seed.sql
```

```bash
mysql -u root -p --default-character-set=utf8mb4 < migration-shipper.sql
mysql -u root -p --default-character-set=utf8mb4 < migration-single-shipment.sql
```

```bash
mysql -u root -p --default-character-set=utf8mb4 < migration-auth.sql
```

```bash
mysql -u root -p --default-character-set=utf8mb4 < seed-full.sql
```

(`migration-products-version.sql` và các seed cũ `seed-cart.sql`, `seed-order-tracking.sql`, `seed-products.sql` vẫn chạy được như trước; `seed-full.sql` chỉ **thêm** dữ liệu, không xóa hay sửa dữ liệu cũ.)

**Tài khoản** (mật khẩu chung `Demo123!`, đăng nhập Basic Auth bằng username):

| Username | Vai trò | Ghi chú |
|---|---|---|
| `admin01`, `admin02` | ADMIN | |
| `shipper01` … `shipper06` | SHIPPER | mỗi người đang giữ vài kiện; `shipper_demo` (`Shipper123!`) cũng được gán kiện |
| `khach01` … `khach38` | USER | có đơn, giỏ hàng, mã giảm giá |
| `khach39`, `khach40` | USER | đã xóa mềm → đăng nhập bị 401 |

**Nội dung** (khoảng 2.900 dòng):

| Bảng | Số dòng | Có gì để thử |
|---|---:|---|
| categories / products / product_variants | 8 / 48 / ~176 | 8 danh mục, sản phẩm nhiều size/màu; 2 sản phẩm đã ngừng bán |
| product_images / inventory | ~87 / ~188 | tồn kho đủ mọi mức: hết hàng, sắp hết, nhiều; vài biến thể nằm ở 2 kho |
| carriers | 6 | 5 đang hoạt động, 1 tạm dừng |
| coupons / user_coupons | 10 / ~131 | % và tiền cố định; mã hết hạn, chưa tới hạn, đã tắt |
| carts / cart_items | 32 / ~101 | có món vượt tồn kho, món ngừng bán, dòng đã xóa |
| orders / order_items / payments | 320 / ~581 / 320 | rải trong 150 ngày, dày hơn gần đây; đủ trạng thái `PENDING`, `CONFIRMED`, `SHIPPING`, `DELIVERED`, `REJECTED`, `CANCELLED`; payment COD / chuyển khoản / ví với trạng thái khớp đơn |
| shipments / tracking_logs | ~251 / ~973 | mỗi đơn tối đa 1 kiện, timeline đầy đủ; một số đơn `CANCELLED` có kiện `FAILED` (giao thất bại) |
| password_reset_tokens | 6 | token đã dùng, đã hết hạn và **1 token còn hạn** cho `khach01`: `demo-reset-khach01` (hết hạn sau 1 ngày kể từ lúc chạy seed) |

Dữ liệu đã được kiểm tra nhất quán: tổng tiền đơn = tiền hàng − giảm giá + phí ship; payment = tổng tiền đơn; đơn `SHIPPING` luôn có kiện đang giao, đơn `DELIVERED` luôn có kiện đã giao; mọi mốc thời gian nằm trong quá khứ và đúng thứ tự.

- Thời gian tính **tương đối theo `NOW()` lúc chạy seed**, nên dashboard tháng này và hôm nay luôn có số liệu.
- Chạy lại an toàn: ID cố định (`a00000..`), bản ghi đã có được giữ nguyên.
- Ảnh sản phẩm là ảnh placeholder từ `picsum.photos`; ảnh đồng kiểm/chữ ký của kiện đã giao chỉ là đường dẫn mẫu, không có file thật.
- Muốn đổi số lượng hay dữ liệu: sửa và chạy lại `python3 docs/sql/gen_seed_full.py seed-full.sql`, đừng sửa tay file SQL.

## Postman: test toàn bộ API

Collection dạng Postman v3 nằm ở [postman/OrderTracking - Toàn bộ API](<postman/OrderTracking - Toàn bộ API>) (11 folder). Cần dữ liệu từ `seed-full.sql`; mật khẩu chung `Demo123!`; `baseUrl` mặc định `http://localhost:8081`.

Chạy **theo thứ tự folder 00 → 10**: các request tự truyền ID cho nhau qua biến collection, ví dụ `variantId → cartItemId → orderId → shipmentId`. Có 2 cách chạy:
- gửi từng request để xem response;
- bấm **Run collection** để chạy hết và xem tab Test Results.

| Folder | Nội dung | Tài khoản |
|---|---|---|
| 00 | Tự chọn sản phẩm + biến thể còn hàng | `admin01` |
| 01 | Đăng ký, đăng nhập (email/SĐT/tab vai trò), quên mật khẩu, các lỗi 400/401/403/409 | không đăng nhập |
| 02 | Thêm vào giỏ, cộng dồn, đổi số lượng, vượt tồn kho, tính tiền, checkout | `khach03` |
| 03 | Đơn của tôi, chi tiết, hành trình chưa giao, đơn của người khác → 404 | `khach03` |
| 04 | Admin xác nhận đơn, xác nhận lần 2 → 409 | `admin01` |
| 05 | Shipper: chờ lấy hàng, nhận đơn, shipper khác tranh → 409, cập nhật trạng thái, hoàn tất giao có upload ảnh | `shipper01`, `shipper02` |
| 06 | Khách xem hành trình sau khi giao | `khach03` |
| 07 | Đặt đơn → kho bị trừ → admin từ chối → kho được hoàn lại | khách + admin |
| 08 | Dashboard (tháng này, hôm nay, theo quý), CMS sản phẩm (tạo, sửa có version, CSV) | `admin01` |
| 09 | Đặt lại mật khẩu bằng token demo — **đổi mật khẩu thật của `khach01`** thành `MoiMoi456` | không đăng nhập |
| 10 | Không đăng nhập, sai mật khẩu, tài khoản đã xóa, Bearer, sai vai trò | |

- Request "Hoàn tất giao" gửi 2 file trong `docs/postman/` (`photo-demo.jpg`, `signature-demo.png`). Nếu Postman báo không tìm thấy file, mở tab **Body** và chọn lại 2 file đó (hoặc đặt *Settings → Working directory* là thư mục `docs/postman`).
- Mỗi lần chạy sẽ tạo thêm dữ liệu: 1 tài khoản mới (folder 01), 2 đơn (folder 02, 07) và 1 sản phẩm (folder 08).
- Đổi tài khoản thử bằng biến `customerUser`, `adminUser`, `shipperUser` trong tab Variables của collection.
