# API Chi tiết đơn hàng

Tài liệu này mô tả API chi tiết đơn. Hành trình đơn đã có API riêng `GET /api/orders/{orderId}/tracking`, xem mục "Hành trình đơn hàng (Tracking)" trong README; response chi tiết vẫn không có trường `tracking`.

## 1. Request

```http
GET /api/orders/{orderId}
Accept: application/json
```

API không có body. `orderId` là `data.id` do API checkout trả về, hoặc ID của đơn mẫu bên dưới.

Dự án đang dùng HTTP Basic. Trong Postman chọn **Authorization → Basic Auth** và nhập tài khoản sở hữu đơn.

```bash
curl --user 'user_demo:User123!' \
  'http://localhost:8080/api/orders/70000000-0000-4000-8000-000000000701'
```

## 2. Response

Controller trả `ResponseEntity<BaseResponse<OrderDetailResponse>>`. Ví dụ rút gọn, với các ID sản phẩm được viết ngắn để dễ đọc:

```json
{
  "meta": {
    "code": 200,
    "message": "Thành công"
  },
  "data": {
    "id": "70000000-0000-4000-8000-000000000701",
    "status": "SHIPPING",
    "createdAt": "2026-10-27T09:00:00",
    "currency": "VND",
    "subtotalAmount": 3270000,
    "discountAmount": 163500,
    "shippingFee": 30000,
    "totalAmount": 3136500,
    "recipientName": "Nguyễn Minh Demo",
    "recipientPhone": "0900000002",
    "shippingAddress": "123 Nguyễn Trãi, Thanh Xuân, Hà Nội",
    "totalQuantity": 3,
    "items": [
      {
        "id": "item-1",
        "productId": "product-1",
        "productVariantId": "variant-1",
        "productName": "Giày chạy bộ Pro Runner X1",
        "variantName": "Pro Runner X1 - Đỏ - 42",
        "sku": "TRACK-DEMO-RUN-RED-42",
        "thumbnail": null,
        "color": "Đỏ",
        "size": "42",
        "quantity": 1,
        "unitPrice": 1290000,
        "lineTotal": 1290000
      },
      {
        "id": "item-2",
        "productId": "product-2",
        "productVariantId": "variant-2",
        "productName": "Đồng hồ Classic Minimalist",
        "variantName": "Classic Minimalist - Bạc",
        "sku": "TRACK-DEMO-WATCH-SILVER",
        "thumbnail": null,
        "color": "Bạc",
        "size": "Tiêu chuẩn",
        "quantity": 2,
        "unitPrice": 990000,
        "lineTotal": 1980000
      }
    ],
    "payments": [
      {
        "id": "payment-1",
        "paymentMethod": "BANK_TRANSFER",
        "amount": 3136500,
        "status": "PAID",
        "paidAt": "2026-10-27T09:05:00"
      }
    ]
  }
}
```

`status` là trạng thái nghiệp vụ của đơn, vẫn được giữ. Không còn ETA, vị trí, timeline hoặc danh sách vận đơn trong response.

## 3. Ý nghĩa các trường

| Trường | Ý nghĩa |
| --- | --- |
| `id`, `status`, `createdAt` | ID, trạng thái và thời gian tạo đơn. |
| `currency` | VND, thống nhất với checkout. |
| `subtotalAmount` | Tiền sản phẩm trước giảm giá và phí giao hàng. |
| `discountAmount` | Tổng tiền giảm giá đã chốt. |
| `shippingFee` | Phí giao hàng đã chốt. |
| `totalAmount` | Tổng tiền của đơn đã lưu trong database. |
| `recipientName`, `recipientPhone`, `shippingAddress` | Thông tin người nhận được lưu khi đặt hàng. |
| `totalQuantity` | Tổng số lượng sản phẩm; khác với số dòng `items.length`. |
| `items[]` | Các dòng sản phẩm chưa bị xóa mềm. |
| `items[].unitPrice` | Đơn giá lấy từ OrderItem, không lấy giá bán hiện tại. |
| `items[].lineTotal` | `unitPrice × quantity`. |
| `payments[]` | Các bản ghi thanh toán chưa bị xóa mềm, mới tạo trước. |

GET không tính lại giảm giá, phí giao hàng hoặc tổng tiền. Tên, ảnh, SKU, màu và size vẫn lấy từ catalog hiện tại vì schema chưa có snapshot mô tả sản phẩm.

Chưa có payment hoặc item thì trả list rỗng `[]`. API không trả password hoặc transaction reference nội bộ của payment.

## 4. Code xử lý như thế nào?

1. `OrderController` nhận `orderId` và gọi `OrderQueryService`.
2. Service lấy username qua `SecurityUtils.getCurrentUsername()`, đọc từ `SecurityContextHolder`.
3. Repository tìm đơn theo ID, username và điều kiện chưa xóa mềm cả đơn lẫn người dùng.
4. Service lấy order items và payments. Dùng vòng lặp `for` để map từng entity thành DTO và cộng tổng số lượng.
5. `OrderDetailMapper` dùng MapStruct tạo response; controller bọc bằng `BaseResponse` và trả HTTP 200.

Điều kiện tìm đơn:

```java
findByIdAndUserUsernameAndDeletedFalseAndUserDeletedFalse(orderId, username)
```

Gửi ID của người khác cũng nhận 404. Role ADMIN không tự bỏ qua điều kiện sở hữu trong API dành cho khách này.

DTO trong `dto/order` là class có Lombok `@Getter`, `@Setter`, `@NoArgsConstructor`, `@AllArgsConstructor`. Service dùng `@Transactional(readOnly = true)` để đọc và map trong transaction; GET không ghi dữ liệu.

## 5. Query và N+1

API chi tiết hiện có 3 query nghiệp vụ: tìm order, lấy items kèm variant/product và lấy payments. Không đọc shipment hoặc tracking log, kể cả khi database đã có dữ liệu đó.

`OrderItemRepository` dùng `@EntityGraph({"productVariant", "productVariant.product"})`, nên mapper đọc tên, ảnh, SKU không phát sinh một query riêng cho từng sản phẩm. Kiểm thử đã so sánh 1 với 10 sản phẩm và giữ số query là 3.

Số query này không bao gồm phần xác thực tài khoản/role của HTTP Basic.

## 6. Lỗi

| HTTP | `meta.code` | Ý nghĩa |
| --- | --- | --- |
| 401 | 401 | Chưa đăng nhập hoặc xác thực không hợp lệ. |
| 404 | 404003 | Không có đơn, đơn thuộc người khác, đơn hoặc người dùng đã xóa mềm. |
| 500 | 500 | Lỗi ngoài dự kiến, qua handler chung. |

```json
{
  "meta": {
    "code": 404003,
    "message": "Không tìm thấy đơn hàng"
  },
  "data": null
}
```

FE đọc `meta.code` để phân loại lỗi và `meta.message` để hiển thị.

## 7. Dữ liệu mẫu và Postman

Chạy `seed.sql` rồi `seed-order-tracking.sql` trong thư mục gốc project. Nếu dùng MySQL CLI, thay `YOUR_DB_USER` bằng tài khoản database của bạn:

```bash
mysql --default-character-set=utf8mb4 -u YOUR_DB_USER -p shop_db < seed.sql
mysql --default-character-set=utf8mb4 -u YOUR_DB_USER -p shop_db < seed-order-tracking.sql
```

Basic Auth mặc định: **`user_demo` / `User123!`**. Seed không đổi mật khẩu hoặc reset bản ghi đã tồn tại; nếu đã đổi mật khẩu thì dùng mật khẩu hiện tại.

| Order ID | Trạng thái | Tổng tiền VND |
| --- | --- | ---: |
| `70000000-0000-4000-8000-000000000701` | SHIPPING | 3.136.500 |
| `70000000-0000-4000-8000-000000000702` | PENDING | 1.255.500 |
| `70000000-0000-4000-8000-000000000703` | DELIVERED | 970.500 |
| `70000000-0000-4000-8000-000000000704` | CANCELLED (giao thất bại) | 1.255.500 |

Import [collection Postman](order-tracking.postman_collection.json): 8 request gồm kiểm tra đăng nhập, chi tiết 4 đơn và các trường hợp 401/404. Sửa biến `baseUrl` nếu backend chạy cổng khác. Collection không còn request tracking.

Bộ seed cũ có thêm dữ liệu vận chuyển. Các bản ghi này được giữ để dùng lại sau; API chi tiết hiện không đọc hoặc trả chúng. Không cần migration hoặc xóa bảng/cột trong database.

## 8. Kiểm thử

`OrderApiTests` kiểm tra quyền sở hữu, dữ liệu xóa mềm, giá đã chốt, số lượng query, GET không ghi dữ liệu, response chi tiết không có tracking. `OrderTrackingApiTests` kiểm tra API hành trình.

`OrderTrackingSampleDataTests` kiểm tra tài khoản Basic Auth, dữ liệu mẫu, request chi tiết và chạy seed nhiều lần không nhân đôi hay reset đơn.

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-21.jdk/Contents/Home mvn -B test
```

Test dùng H2, không thao tác vào MySQL phát triển. Sau khi đổi code, khởi động lại backend đang chạy để Postman nhận response mới.
