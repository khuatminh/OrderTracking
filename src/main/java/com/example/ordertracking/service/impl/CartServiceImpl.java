package com.example.ordertracking.service.impl;

import com.example.ordertracking.entity.Payment;
import com.example.ordertracking.entity.PaymentMethod;
import com.example.ordertracking.repository.PaymentRepository;
import com.example.ordertracking.repository.PaymentMethodSettingRepository;
import com.example.ordertracking.service.CartService;

import com.example.ordertracking.dto.cart.AddCartItemRequest;
import com.example.ordertracking.dto.cart.CartItemResponse;
import com.example.ordertracking.entity.User;
import com.example.ordertracking.repository.ProductVariantRepository;
import com.example.ordertracking.repository.UserRepository;
import java.util.UUID;
import com.example.ordertracking.dto.cart.CartResponse;
import com.example.ordertracking.dto.cart.CartSelectionRequest;
import com.example.ordertracking.dto.cart.CheckoutRequest;
import com.example.ordertracking.dto.cart.OrderResponse;
import com.example.ordertracking.entity.Cart;
import com.example.ordertracking.entity.CartItem;
import com.example.ordertracking.entity.Inventory;
import com.example.ordertracking.entity.Order;
import com.example.ordertracking.entity.OrderItem;
import com.example.ordertracking.entity.Product;
import com.example.ordertracking.entity.ProductVariant;
import com.example.ordertracking.exception.ApplicationErrors;
import com.example.ordertracking.exception.ApplicationException;
import com.example.ordertracking.mapper.CartItemMapper;
import com.example.ordertracking.mapper.OrderMapper;
import com.example.ordertracking.repository.CartItemRepository;
import com.example.ordertracking.repository.CartRepository;
import com.example.ordertracking.repository.InventoryRepository;
import com.example.ordertracking.repository.OrderItemRepository;
import com.example.ordertracking.repository.OrderRepository;
import com.example.ordertracking.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional
public class CartServiceImpl implements CartService {
    private static final long SHIPPING_FEE = 30_000L;
    private static final BigDecimal DISCOUNT_RATE = new BigDecimal("0.05");
    private static final int MAX_LINE_QUANTITY = 10_000;

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final InventoryRepository inventoryRepository;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final ProductVariantRepository productVariantRepository;
    private final UserRepository userRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentMethodSettingRepository paymentMethodRepository;
    private final CartItemMapper cartItemMapper;
    private final OrderMapper orderMapper;

    @Override
    public CartResponse getCart() {
        Cart cart = findCurrentCart().orElse(null);
        List<CartItem> items;
        if (cart == null) {
            items = new ArrayList<>();
        } else {
            items = cartItemRepository.findByCartIdAndDeletedFalseOrderByProductVariantIdAscIdAsc(cart.getId());
        }

        return buildSummary(cart, items, loadStock(items));
    }

    @Override
    @Transactional(readOnly = true)
    public CartResponse calculate(CartSelectionRequest request) {
        if (request.getItemIds() == null) {
            throw ApplicationErrors.CART_SELECTION_REQUIRED;
        }
        Cart cart = findCurrentCart().orElse(null);
        if (cart == null && !request.getItemIds().isEmpty()) {
            throw ApplicationErrors.CART_NOT_FOUND;
        }
        List<CartItem> items = selectItems(cart, request.getItemIds());
        CartResponse response = buildSummary(cart, items, loadStock(items));
        if (items.isEmpty()) {
            response.setErrors(List.of("Vui lòng chọn sản phẩm để thanh toán"));
        }
        return response;
    }

    private CartResponse buildSummary(Cart cart, List<CartItem> items,
            Map<String, List<Inventory>> stock) {
        List<CartItemResponse> lines = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        long subtotal =0;
        Map<String, Long> requestedByVariant = new LinkedHashMap<>();
        for (CartItem cartItem : items) {
            requestedByVariant.merge(cartItem.getProductVariant().getId(), (long) cartItem.getQuantity(), Long::sum);
        }
        for (CartItem cartItem : items) {
            ProductVariant productVariant = cartItem.getProductVariant();
            Product product = productVariant.getProduct();
            long stockQuantity = 0;
            for (Inventory inventory : stock.get(productVariant.getId())) {
                stockQuantity += inventory.getQuantityInStock();
            }
            long quantity = cartItem.getQuantity();
            long unitPrice = productVariant.getPrice();
            boolean isActive = !productVariant.getDeleted() && !product.getDeleted();
            long requested = requestedByVariant.get(productVariant.getId());
            boolean isAvailable = isActive &&  quantity > 0  && requested <= stockQuantity;
            String stockStatus;
            if (!isActive) {
                stockStatus = "UNAVAILABLE";
            } else if (stockQuantity <= 0) {
                stockStatus = "OUT_OF_STOCK";
            } else if (stockQuantity <= 5) {
                stockStatus = "LIMITED_STOCK";
            } else {
                stockStatus = "IN_STOCK";
            }
            long lineTotal = unitPrice * quantity;
            subtotal+= lineTotal;
            if (!isAvailable) {
                errors.add("Sản phẩm " + productVariant.getSku() + " không khả dụng hoặc không đủ tồn kho");
            }
            lines.add(cartItemMapper.toResponse(cartItem, lineTotal, stockQuantity, stockStatus, isAvailable));

        }
        if (items.isEmpty()) {
            errors.add("Giỏ hàng đang trống");

        }
        long discount = BigDecimal.valueOf(subtotal).multiply(DISCOUNT_RATE).setScale(0, RoundingMode.HALF_UP).longValueExact();
        long shipping = 0;
        if (!items.isEmpty()) {
            shipping = SHIPPING_FEE;
        }
        long total = subtotal - discount + shipping;
        return new CartResponse(cart == null ? null : cart.getId(),
                "VND", lines, subtotal, discount, shipping, total, errors.isEmpty(), errors);
    }


    @Override
    public CartResponse addItem(AddCartItemRequest request) {
        User user = userRepository.findForUpdate(SecurityUtils.getCurrentUsername())
                .orElseThrow(() -> ApplicationErrors.CART_NOT_FOUND);
        ProductVariant variant = productVariantRepository.findById(request.getProductVariantId())
                .filter(v -> !v.getDeleted())
                .orElseThrow(() -> ApplicationErrors.VARIANT_NOT_FOUND);

        Cart cart = cartRepository.findTopByUserUsernameAndUserDeletedFalseAndDeletedFalseOrderByIdAsc(user.getUsername())
                .orElseGet(() -> {
                    Cart created = new Cart();
                    created.setUser(user);
                    return cartRepository.save(created);
                });

        CartItem item = cartItemRepository
                .findFirstByCartIdAndProductVariantIdAndDeletedFalseOrderByIdAsc(cart.getId(), variant.getId())
                .orElse(null);
        if (item == null) {
            item = new CartItem();
            item.setId(UUID.randomUUID().toString());
            item.setCart(cart);
            item.setProductVariant(variant);
            item.setQuantity(request.getQuantity());
            cartItemRepository.save(item);
        } else {
            int merged = item.getQuantity() + request.getQuantity();
            if (merged > MAX_LINE_QUANTITY) {
                throw ApplicationErrors.CART_QUANTITY_LIMIT;
            }
            item.setQuantity(merged);
        }
        return requireAvailable(item.getId());
    }

    @Override
    public CartResponse updateQuantity(String itemId, int quantity) {
        Cart cart = requireCartForUpdate();
        CartItem item = requireItem(cart, itemId);
        item.setQuantity(quantity);
        return requireAvailable(itemId);
    }

    /**
     * Tính lại giỏ; nếu dòng vừa sửa không đủ hàng / sản phẩm ngừng bán thì ném 409,
     * transaction rollback nên giỏ giữ nguyên như trước khi gọi.
     */
    private CartResponse requireAvailable(String itemId) {
        CartResponse response = getCart();
        for (CartItemResponse line : response.getItems()) {
            if (line.getId().equals(itemId) && !line.isAvailable()) {
                throw ApplicationErrors.CART_ITEM_UNAVAILABLE;
            }
        }
        return response;
    }

    @Override
    public CartResponse removeItem(String itemId) {
        Cart cart = requireCartForUpdate();
        CartItem item = requireItem(cart, itemId);
        item.setDeleted(true);
        return getCart();
    }

    @Override
    public OrderResponse checkout(CheckoutRequest request) {
        if (request.getItemIds() == null || request.getItemIds().isEmpty()) {
            throw ApplicationErrors.CART_SELECTION_REQUIRED;
        }
        Cart cart = requireCartForUpdate();
        List<CartItem> items = selectItems(cart, request.getItemIds());
        Map<String, List<Inventory>> stock = loadStock(items, true);
        CartResponse summary = buildSummary(cart, items, stock);

        if (!summary.isCanCheckout()) {
            throw new ApplicationException(ApplicationErrors.CART_NOT_READY.getCode(),
                    ApplicationErrors.CART_NOT_READY.getHttpStatus(),
                    String.join("; ", summary.getErrors()));
        }

        PaymentMethod method = request.getPaymentMethod() == null ? PaymentMethod.COD : request.getPaymentMethod();
        if (paymentMethodRepository.findByCode(method.name()).filter(m -> !m.getEnabled()).isPresent()) {
            throw ApplicationErrors.PAYMENT_METHOD_DISABLED;
        }

        Order order = orderMapper.toOrder(request, summary, cart.getUser());
        orderRepository.save(order);
        Payment payment = new Payment();
        payment.setOrder(order);
        payment.setPaymentMethod(method.name());
        payment.setAmount(order.getTotalAmount());
        payment.setStatus("PENDING");
        paymentRepository.save(payment);

        for (CartItem item : items) {
            String variantId = item.getProductVariant().getId();
            int quantity = item.getQuantity();
            OrderItem orderItem = orderMapper.toOrderItem(item, order);
            orderItemRepository.save(orderItem);

            int remaining = quantity;
            for (Inventory inventory : stock.get(variantId)) {
                if (inventory.getQuantityInStock() <= 0) {
                    continue;
                }
                int used = Math.min(remaining, inventory.getQuantityInStock());
                inventory.setQuantityInStock(inventory.getQuantityInStock() - used);
                remaining -= used;
                if (remaining == 0) {
                    break;
                }
            }
            if (remaining > 0) {
                throw ApplicationErrors.CART_NOT_READY;
            }
            item.setDeleted(true);
        }

        return orderMapper.toResponse(order);
    }

    private Optional<Cart> findCurrentCart() {
        String username = SecurityUtils.getCurrentUsername();
        return cartRepository.findFirstByUserUsernameAndUserDeletedFalseAndDeletedFalseOrderByIdAsc(username);
    }

    private Cart requireCartForUpdate() {
        String username = SecurityUtils.getCurrentUsername();
        return cartRepository.findTopByUserUsernameAndUserDeletedFalseAndDeletedFalseOrderByIdAsc(username)
                .orElseThrow(() -> ApplicationErrors.CART_NOT_FOUND);
    }

    private List<CartItem>  selectItems(Cart cart, List<String> itemIds) {
        if (itemIds == null || itemIds.stream().anyMatch(id -> id == null || id.isBlank())) {
            throw ApplicationErrors.CART_SELECTION_REQUIRED;
        }
        List<String> uniqueIds = new ArrayList<>(new LinkedHashSet<>(itemIds));
        if (uniqueIds.isEmpty()) {
            return new ArrayList<>();
        }
        List<CartItem> items = cartItemRepository.findByCartIdAndIdInAndDeletedFalseOrderByProductVariantIdAscIdAsc(cart.getId(), uniqueIds);
        if (items.size() != uniqueIds.size()) {
            throw ApplicationErrors.CART_ITEM_NOT_FOUND;
        }
        return items;
    }

    private CartItem requireItem(Cart cart, String itemId) {
        return cartItemRepository.findByIdAndCartIdAndDeletedFalse(itemId, cart.getId())
                .orElseThrow(() -> ApplicationErrors.CART_ITEM_NOT_FOUND);
    }

    private Map<String, List<Inventory>> loadStock(List<CartItem> items) {
        return loadStock(items, false);
    }

    private Map<String, List<Inventory>> loadStock(List<CartItem> items, boolean forUpdate) {
        Map<String, List<Inventory>> stock = new LinkedHashMap<>();
        for (CartItem item : items) {
            String id = item.getProductVariant().getId();
            if (stock.get(id) == null) {
                stock.put(id, new ArrayList<>());
            }
        }
        if (stock.isEmpty()) {
            return stock;
        }

        List<String> variantIds = new ArrayList<>(stock.keySet());
        List<Inventory> inventories = forUpdate
                ? inventoryRepository.findStockForUpdate(variantIds)
                : inventoryRepository.findByProductVariantIdInAndDeletedFalseOrderByIdAsc(variantIds);
        for (Inventory inventory : inventories) {
            stock.get(inventory.getProductVariant().getId()).add(inventory);
        }
        return stock;
    }

}
