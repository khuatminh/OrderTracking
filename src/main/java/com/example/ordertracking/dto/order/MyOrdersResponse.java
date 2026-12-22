package com.example.ordertracking.dto.order;

import com.example.ordertracking.dto.PageResponse;
import java.util.Map;

/** counts: số đơn theo trạng thái (không phụ thuộc bộ lọc), dùng cho các tab và ô thống kê. */
public record MyOrdersResponse(PageResponse<OrderSummaryResponse> orders, Map<String, Long> counts) {
}
