package com.ecommerce;

import com.ecommerce.dao.*;
import com.ecommerce.exception.*;
import com.ecommerce.model.*;
import com.ecommerce.service.*;
import com.ecommerce.util.PasswordUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Automated JUnit 5 test suite covering all 15 required functional test scenarios,
 * including BCrypt authentication, stock validation, JDBC transaction rollback,
 * and service-layer role-based authorization.
 */
@ExtendWith(MockitoExtension.class)
class EcommerceSystemTest {

    @Mock private UserDAO userDAO;
    @Mock private ProductDAO productDAO;
    @Mock private CategoryDAO categoryDAO;
    @Mock private CartDAO cartDAO;
    @Mock private OrderDAO orderDAO;
    @Mock private Connection mockConnection;

    private AuthService authService;
    private ProductService productService;
    private CartService cartService;
    private OrderService orderService;
    private AdminService adminService;

    private User customer;
    private User admin;
    private Product laptop;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userDAO);
        productService = new ProductService(productDAO, categoryDAO);
        cartService = new CartService(cartDAO, productDAO);
        orderService = new OrderService(cartDAO, productDAO, orderDAO, () -> mockConnection);
        adminService = new AdminService(productDAO, categoryDAO, orderDAO, userDAO);

        customer = new User(10, "Aarav Sharma", "aarav@example.com",
                PasswordUtil.hashPassword("SecurePass123"), "9876543210",
                "12 MG Road, Bengaluru", User.Role.CUSTOMER, true, LocalDateTime.now());

        admin = new User(1, "Store Admin", "admin@shopsphere.local",
                PasswordUtil.hashPassword("AdminPass999"), "9000000000",
                "Headquarters", User.Role.ADMIN, true, LocalDateTime.now());

        laptop = new Product(101, 1, "Electronics", "Keychron K2 Mechanical Keyboard",
                "Wireless mechanical keyboard", new BigDecimal("7499.00"),
                10, "images/keyboard.png", true, LocalDateTime.now(), LocalDateTime.now());
    }

    @Test
    @DisplayName("TC-01: Customer registration hashes password with BCrypt and saves user")
    void testCustomerRegistration() throws Exception {
        when(userDAO.existsByEmail("newuser@example.com")).thenReturn(false);
        when(userDAO.create(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(42);
            return u;
        });

        User created = authService.registerCustomer("New User", "newuser@example.com", "Password123", "9876543210", "Chennai");
        assertEquals(42, created.getId());
        assertEquals(User.Role.CUSTOMER, created.getRole());
        assertNotEquals("Password123", created.getPasswordHash());
        assertTrue(PasswordUtil.verifyPassword("Password123", created.getPasswordHash()));
    }

    @Test
    @DisplayName("TC-02: Customer login succeeds with valid email and password")
    void testCustomerLoginSuccess() throws Exception {
        when(userDAO.findByEmail("aarav@example.com")).thenReturn(Optional.of(customer));
        User loggedIn = authService.login("aarav@example.com", "SecurePass123");
        assertEquals(customer.getId(), loggedIn.getId());
        assertEquals(User.Role.CUSTOMER, loggedIn.getRole());
    }

    @Test
    @DisplayName("TC-03: Invalid login throws AuthenticationException")
    void testInvalidLogin() throws Exception {
        when(userDAO.findByEmail("aarav@example.com")).thenReturn(Optional.of(customer));
        assertThrows(AuthenticationException.class,
                () -> authService.login("aarav@example.com", "WrongPassword1"));
    }

    @Test
    @DisplayName("TC-04: Duplicate email registration throws ValidationException")
    void testDuplicateRegistration() throws Exception {
        when(userDAO.existsByEmail("aarav@example.com")).thenReturn(true);
        assertThrows(ValidationException.class,
                () -> authService.registerCustomer("Duplicate", "aarav@example.com", "Password123", null, null));
    }

    @Test
    @DisplayName("TC-05: Product search returns matching active products")
    void testProductSearch() throws Exception {
        when(productDAO.searchActive("Keychron", 1)).thenReturn(List.of(laptop));
        List<Product> results = productService.searchProducts("Keychron", 1);
        assertEquals(1, results.size());
        assertEquals("Keychron K2 Mechanical Keyboard", results.get(0).getName());
    }

    @Test
    @DisplayName("TC-06: Add to cart succeeds when stock is sufficient")
    void testAddToCart() throws Exception {
        Cart cart = new Cart(5, customer.getId(), LocalDateTime.now(), LocalDateTime.now());
        when(productDAO.findById(101)).thenReturn(Optional.of(laptop));
        when(cartDAO.getOrCreateCart(customer.getId())).thenReturn(cart);
        when(cartDAO.findCartItem(5, 101)).thenReturn(Optional.empty());

        cartService.addToCart(customer, 101, 2);
        verify(cartDAO).upsertCartItem(5, 101, 2);
    }

    @Test
    @DisplayName("TC-07: Update cart quantity updates item when within available stock")
    void testUpdateCartQuantity() throws Exception {
        Cart cart = new Cart(5, customer.getId(), LocalDateTime.now(), LocalDateTime.now());
        when(productDAO.findById(101)).thenReturn(Optional.of(laptop));
        when(cartDAO.getOrCreateCart(customer.getId())).thenReturn(cart);

        cartService.updateItemQuantity(customer, 101, 4);
        verify(cartDAO).upsertCartItem(5, 101, 4);
    }

    @Test
    @DisplayName("TC-08: Remove cart item deletes item from cart_items")
    void testRemoveCartItem() throws Exception {
        Cart cart = new Cart(5, customer.getId(), LocalDateTime.now(), LocalDateTime.now());
        when(cartDAO.getOrCreateCart(customer.getId())).thenReturn(cart);

        cartService.removeItem(customer, 101);
        verify(cartDAO).removeCartItem(5, 101);
    }

    @Test
    @DisplayName("TC-09: Successful checkout creates order, deducts stock, clears cart, and commits")
    void testSuccessfulCheckout() throws Exception {
        Cart cart = new Cart(5, customer.getId(), LocalDateTime.now(), LocalDateTime.now());
        cart.setItems(List.of(new CartItem(1, 5, 101, laptop.getName(), laptop.getPrice(), 10, 2, LocalDateTime.now())));

        when(cartDAO.getOrCreateCart(mockConnection, customer.getId())).thenReturn(cart);
        when(productDAO.findByIdForUpdate(mockConnection, 101)).thenReturn(Optional.of(laptop));
        when(orderDAO.createOrder(eq(mockConnection), any(Order.class))).thenAnswer(inv -> {
            Order o = inv.getArgument(1);
            o.setId(500);
            return o;
        });
        when(productDAO.deductStock(mockConnection, 101, 2)).thenReturn(true);

        Order order = orderService.checkout(customer, "12 MG Road, Bengaluru", "UPI");

        assertEquals(500, order.getId());
        assertEquals(new BigDecimal("14998.00"), order.getTotalAmount());
        verify(mockConnection).setAutoCommit(false);
        verify(orderDAO).createOrderItem(eq(mockConnection), any(OrderItem.class));
        verify(productDAO).deductStock(mockConnection, 101, 2);
        verify(cartDAO).clearCart(mockConnection, 5);
        verify(mockConnection).commit();
        verify(mockConnection, never()).rollback();
    }

    @Test
    @DisplayName("TC-10: Insufficient stock throws InsufficientStockException and prevents overselling")
    void testInsufficientStock() throws Exception {
        when(productDAO.findById(101)).thenReturn(Optional.of(laptop));
        Cart cart = new Cart(5, customer.getId(), LocalDateTime.now(), LocalDateTime.now());
        when(cartDAO.getOrCreateCart(customer.getId())).thenReturn(cart);
        when(cartDAO.findCartItem(5, 101)).thenReturn(Optional.empty());

        assertThrows(InsufficientStockException.class,
                () -> cartService.addToCart(customer, 101, 25));
    }

    @Test
    @DisplayName("TC-11: Failed checkout rolls back entire JDBC transaction")
    void testFailedCheckoutTriggersRollback() throws Exception {
        Cart cart = new Cart(5, customer.getId(), LocalDateTime.now(), LocalDateTime.now());
        cart.setItems(List.of(new CartItem(1, 5, 101, laptop.getName(), laptop.getPrice(), 10, 2, LocalDateTime.now())));

        when(cartDAO.getOrCreateCart(mockConnection, customer.getId())).thenReturn(cart);
        when(productDAO.findByIdForUpdate(mockConnection, 101)).thenReturn(Optional.of(laptop));
        when(orderDAO.createOrder(eq(mockConnection), any(Order.class))).thenThrow(new SQLException("Simulated DB failure"));

        assertThrows(EcommerceException.class,
                () -> orderService.checkout(customer, "12 MG Road, Bengaluru", "CARD"));

        verify(mockConnection).setAutoCommit(false);
        verify(mockConnection).rollback();
        verify(mockConnection, never()).commit();
    }

    @Test
    @DisplayName("TC-12: Customer can retrieve their order history")
    void testOrderHistory() throws Exception {
        Order pastOrder = new Order(500, customer.getId(), new BigDecimal("7499.00"),
                Order.OrderStatus.DELIVERED, "Bengaluru", "UPI", LocalDateTime.now(), LocalDateTime.now());
        when(orderDAO.findByUserId(customer.getId())).thenReturn(List.of(pastOrder));

        List<Order> history = orderService.getCustomerOrders(customer);
        assertEquals(1, history.size());
        assertEquals(Order.OrderStatus.DELIVERED, history.get(0).getStatus());
    }

    @Test
    @DisplayName("TC-13: Admin can create a new product")
    void testAdminProductCreation() throws Exception {
        Category cat = new Category(1, "Electronics", "Tech", LocalDateTime.now());
        when(categoryDAO.findById(1)).thenReturn(Optional.of(cat));
        when(productDAO.create(any(Product.class))).thenAnswer(inv -> {
            Product p = inv.getArgument(0);
            p.setId(200);
            return p;
        });

        Product created = adminService.addProduct(admin, 1, "USB-C Hub", "7-in-1 hub",
                new BigDecimal("2499.00"), 30, "images/hub.png");
        assertEquals(200, created.getId());
        assertEquals("USB-C Hub", created.getName());
    }

    @Test
    @DisplayName("TC-14: Admin can update product stock")
    void testAdminStockUpdate() throws Exception {
        when(productDAO.updateStock(101, 50)).thenReturn(true);
        assertDoesNotThrow(() -> adminService.updateStock(admin, 101, 50));
        verify(productDAO).updateStock(101, 50);
    }

    @Test
    @DisplayName("TC-15: Unauthorized customer attempting admin operation throws UnauthorizedException")
    void testUnauthorizedAdminOperation() {
        assertThrows(UnauthorizedException.class,
                () -> adminService.updateStock(customer, 101, 999));
        assertThrows(UnauthorizedException.class,
                () -> adminService.getDashboardStats(customer));
        verifyNoInteractions(productDAO);
    }
}
