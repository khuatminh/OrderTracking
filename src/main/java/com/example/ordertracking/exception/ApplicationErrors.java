package com.example.ordertracking.exception;

public final class ApplicationErrors {

    public static final ApplicationException CART_NOT_FOUND =
            new ApplicationException(404001, 404, "Không tìm thấy giỏ hàng");

    public static final ApplicationException CART_ITEM_NOT_FOUND =
            new ApplicationException(404002, 404, "Không tìm thấy sản phẩm trong giỏ hàng");

    public static final ApplicationException CART_EMPTY =
            new ApplicationException(400001, 400, "Giỏ hàng đang trống");

    public static final ApplicationException CART_SELECTION_REQUIRED =
            new ApplicationException(400002, 400, "Vui lòng chọn ít nhất một sản phẩm để thanh toán");

    public static final ApplicationException CART_ITEM_UNAVAILABLE =
            new ApplicationException(409001, 409,
                    "Sản phẩm không còn khả dụng hoặc số lượng vượt quá tồn kho");

    public static final ApplicationException CART_NOT_READY =
            new ApplicationException(409002, 409,
                    "Giỏ hàng có sản phẩm không khả dụng hoặc không đủ tồn kho");

    public static final ApplicationException ORDER_NOT_FOUND =
            new ApplicationException(404003, 404, "Không tìm thấy đơn hàng");

    public static final ApplicationException PRODUCT_NOT_FOUND =
            new ApplicationException(404004, 404, "Không tìm thấy sản phẩm");

    public static final ApplicationException CATEGORY_NOT_FOUND =
            new ApplicationException(404005, 404, "Không tìm thấy danh mục");

    public static final ApplicationException PRODUCT_SKU_EXISTS =
            new ApplicationException(409003, 409, "Mã SKU đã tồn tại");

    public static final ApplicationException DATA_VERSION_CONFLICT =
            new ApplicationException(409004, 409,
                    "Dữ liệu đã được người khác cập nhật, vui lòng tải lại trang");

    public static final ApplicationException SEARCH_KEYWORD_REQUIRED =
            new ApplicationException(400003, 400, "Vui lòng nhập từ khóa tìm kiếm");

    public static final ApplicationException ORDER_STATUS_INVALID =
            new ApplicationException(409005, 409,
                    "Trạng thái đơn hàng không cho phép thao tác này");

    public static final ApplicationException SHIPMENT_NOT_FOUND =
            new ApplicationException(404006, 404, "Không tìm thấy kiện hàng");

    public static final ApplicationException SHIPMENT_STATUS_INVALID =
            new ApplicationException(409006, 409,
                    "Trạng thái kiện hàng không cho phép thao tác này");

    public static final ApplicationException NO_ACTIVE_CARRIER =
            new ApplicationException(409007, 409, "Chưa có đơn vị vận chuyển nào đang hoạt động");

    public static final ApplicationException FAILED_REASON_REQUIRED =
            new ApplicationException(400004, 400, "Vui lòng nhập lý do giao thất bại");

    public static final ApplicationException DELIVERY_PROOF_INVALID =
            new ApplicationException(400005, 400,
                    "Ảnh đồng kiểm và chữ ký phải là file PNG hoặc JPEG, tối đa 5MB");

    public static final ApplicationException DATE_RANGE_INVALID =
            new ApplicationException(400006, 400,
                    "Khoảng ngày không hợp lệ: from phải trước hoặc bằng to và tối đa 366 ngày");

    public static final ApplicationException ACCOUNT_EXISTS =
            new ApplicationException(409008, 409, "Email hoặc số điện thoại đã được đăng ký");

    /** Cùng một thông báo cho "không có tài khoản" và "sai mật khẩu" để không lộ tài khoản nào tồn tại. */
    public static final ApplicationException LOGIN_FAILED =
            new ApplicationException(401001, 401, "Sai tài khoản hoặc mật khẩu");

    public static final ApplicationException LOGIN_ROLE_MISMATCH =
            new ApplicationException(403001, 403, "Tài khoản không có quyền đăng nhập với vai trò này");

    public static final ApplicationException RESET_TOKEN_INVALID =
            new ApplicationException(400007, 400, "Mã đặt lại mật khẩu không hợp lệ hoặc đã hết hạn");

    public static final ApplicationException VARIANT_NOT_FOUND =
            new ApplicationException(404007, 404, "Không tìm thấy phiên bản sản phẩm");

    public static final ApplicationException CART_QUANTITY_LIMIT =
            new ApplicationException(400008, 400, "Số lượng trong giỏ tối đa là 10000 cho mỗi sản phẩm");

    private ApplicationErrors() {
    }

    public static final ApplicationException RETURN_NOT_FOUND =
            new ApplicationException(404008, 404, "Không tìm thấy yêu cầu trả hàng");

    public static final ApplicationException CARRIER_NOT_FOUND =
            new ApplicationException(404009, 404, "Không tìm thấy đơn vị vận chuyển");

    public static final ApplicationException RETURN_NOT_ALLOWED =
            new ApplicationException(409009, 409, "Chỉ đơn đã giao và chưa yêu cầu trả hàng mới được trả");

    public static final ApplicationException RETURN_STATUS_INVALID =
            new ApplicationException(409010, 409, "Trạng thái trả hàng không cho phép thao tác này");

    public static final ApplicationException CARRIER_EXISTS =
            new ApplicationException(409011, 409, "Mã đơn vị vận chuyển đã tồn tại");

    public static final ApplicationException REVIEW_NOT_ALLOWED =
            new ApplicationException(409012, 409, "Chỉ đánh giá được sản phẩm đã nhận và mỗi sản phẩm một lần");

    public static final ApplicationException PAYMENT_METHOD_DISABLED =
            new ApplicationException(409013, 409, "Phương thức thanh toán đang tạm ngừng");

    public static final ApplicationException PASSWORD_WRONG =
            new ApplicationException(400009, 400, "Mật khẩu hiện tại không đúng");

    public static final ApplicationException WEBHOOK_SIGNATURE_INVALID =
            new ApplicationException(401002, 401, "Chữ ký webhook không hợp lệ");

    public static final ApplicationException WEBHOOK_PAYMENT_MISMATCH =
            new ApplicationException(409014, 409, "Không có giao dịch chờ thanh toán khớp với dữ liệu gửi lên");
}
