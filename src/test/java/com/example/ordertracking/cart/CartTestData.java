package com.example.ordertracking.cart;

import com.example.ordertracking.entity.Cart;
import com.example.ordertracking.entity.CartItem;
import com.example.ordertracking.entity.Category;
import com.example.ordertracking.entity.Inventory;
import com.example.ordertracking.entity.Product;
import com.example.ordertracking.entity.ProductVariant;
import com.example.ordertracking.entity.User;
import jakarta.persistence.EntityManager;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.util.UUID;

final class CartTestData {
    static final String PASSWORD = "Password123!";
    private final EntityManager em;
    private final PasswordEncoder encoder;

    CartTestData(EntityManager em, PasswordEncoder encoder) {
        this.em = em;
        this.encoder = encoder;
    }

    User user(String username) {
        User user = new User();
        user.setUsername(username);
        user.setPasswordHash(encoder.encode(PASSWORD));
        user.setName(username);
        user.setEmail(username + "@example.com");
        user.setPhone("0901234567");
        user.setDob(LocalDate.of(2000, 1, 1));
        em.persist(user);
        return user;
    }

    ProductVariant variant(String sku, long price, int quantity) {
        Category category = new Category();
        category.setName("Industrial equipment");
        em.persist(category);
        Product product = new Product();
        product.setName(sku);
        product.setCategory(category);
        em.persist(product);
        ProductVariant variant = new ProductVariant();
        variant.setName(sku);
        variant.setSku(sku);
        variant.setPrice(price);
        variant.setProduct(product);
        em.persist(variant);
        inventory(variant, quantity);
        return variant;
    }

    Inventory inventory(ProductVariant variant, int quantity) {
        Inventory inventory = new Inventory();
        inventory.setProductVariant(variant);
        inventory.setQuantityInStock(quantity);
        em.persist(inventory);
        return inventory;
    }

    Cart cart(User user) {
        Cart cart = new Cart();
        cart.setUser(user);
        em.persist(cart);
        return cart;
    }

    CartItem item(Cart cart, ProductVariant variant, int quantity) {
        CartItem item = new CartItem();
        item.setId(UUID.randomUUID().toString());
        item.setCart(cart);
        item.setProductVariant(variant);
        item.setQuantity(quantity);
        em.persist(item);
        return item;
    }
}
