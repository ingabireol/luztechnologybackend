package com.luztechnology.config;

import com.luztechnology.crm.entity.CustomerProfile;
import com.luztechnology.crm.entity.CustomerSegment;
import com.luztechnology.crm.repository.CustomerProfileRepository;
import com.luztechnology.crm.repository.CustomerSegmentRepository;
import com.luztechnology.finance.entity.Coupon;
import com.luztechnology.finance.repository.CouponRepository;
import com.luztechnology.inventory.entity.InventoryItem;
import com.luztechnology.inventory.repository.InventoryItemRepository;
import com.luztechnology.notification.entity.Notification;
import com.luztechnology.notification.repository.NotificationRepository;
import com.luztechnology.order.entity.Order;
import com.luztechnology.order.entity.OrderItem;
import com.luztechnology.order.entity.OrderStatus;
import com.luztechnology.order.repository.OrderRepository;
import com.luztechnology.product.entity.*;
import com.luztechnology.product.repository.CategoryRepository;
import com.luztechnology.product.repository.ProductRepository;
import com.luztechnology.support.entity.SupportTicket;
import com.luztechnology.support.repository.SupportTicketRepository;
import com.luztechnology.user.entity.Role;
import com.luztechnology.user.entity.User;
import com.luztechnology.user.repository.RoleRepository;
import com.luztechnology.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Component
@RequiredArgsConstructor
public class DatabaseSeeder implements CommandLineRunner {

    private static final Logger logger = LoggerFactory.getLogger(DatabaseSeeder.class);

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final InventoryItemRepository inventoryItemRepository;
    private final OrderRepository orderRepository;
    private final CustomerSegmentRepository customerSegmentRepository;
    private final CustomerProfileRepository customerProfileRepository;
    private final NotificationRepository notificationRepository;
    private final CouponRepository couponRepository;
    private final SupportTicketRepository supportTicketRepository;

    @Override
    @Transactional
    public void run(String... args) {
        seedRoles();
        List<User> users = seedUsers();
        List<Category> categories = seedCategories();
        List<Product> products = seedProducts(categories);
        seedOrders(users, products);
        seedCustomerProfiles(users);
        seedNotifications(users);
        seedCoupons();
        seedSupportTickets(users);
        logger.info("✅ Database seeding complete.");
    }

    // ── Roles ─────────────────────────────────────────────────────────────────

    private void seedRoles() {
        for (String name : List.of("ROLE_ADMIN", "ROLE_EMPLOYEE", "ROLE_CUSTOMER", "ROLE_SUPPORT_AGENT")) {
            if (roleRepository.findByName(name).isEmpty()) {
                Role r = new Role();
                r.setName(name);
                r.setDescription("Default role: " + name);
                roleRepository.save(r);
                logger.info("Seeded role: {}", name);
            }
        }
    }

    // ── Users ─────────────────────────────────────────────────────────────────

    private List<User> seedUsers() {
        List<User> saved = new ArrayList<>();
        saved.add(seedUser("admin@luztech.com",    "Admin@123",    "System",  "Administrator", "ROLE_ADMIN"));
        saved.add(seedUser("employee@luztech.com", "Employee@123", "Alice",   "Mugisha",        "ROLE_EMPLOYEE"));
        saved.add(seedUser("support@luztech.com",  "Support@123",  "Bob",     "Nkurunziza",     "ROLE_SUPPORT_AGENT"));
        saved.add(seedUser("john@example.com",     "Customer@123", "John",    "Doe",            "ROLE_CUSTOMER"));
        saved.add(seedUser("jane@example.com",     "Customer@123", "Jane",    "Smith",          "ROLE_CUSTOMER"));
        saved.add(seedUser("eric@example.com",     "Customer@123", "Eric",    "Habimana",       "ROLE_CUSTOMER"));
        saved.add(seedUser("grace@example.com",    "Customer@123", "Grace",   "Uwamahoro",      "ROLE_CUSTOMER"));
        saved.add(seedUser("david@example.com",    "Customer@123", "David",   "Niyonzima",      "ROLE_CUSTOMER"));
        return saved;
    }

    private User seedUser(String email, String password, String firstName, String lastName, String roleName) {
        return userRepository.findByEmail(email).orElseGet(() -> {
            Role role = roleRepository.findByName(roleName)
                    .orElseThrow(() -> new RuntimeException(roleName + " not found"));
            User user = User.builder()
                    .email(email)
                    .password(passwordEncoder.encode(password))
                    .firstName(firstName)
                    .lastName(lastName)
                    .roles(new HashSet<>(Set.of(role)))
                    .provider("LOCAL")
                    .emailVerified(true)
                    .enabled(true)
                    .forcePasswordChange(false)
                    .phoneNumber("+25078" + (int)(Math.random() * 9000000 + 1000000))
                    .address("Kigali, Rwanda")
                    .build();
            User saved = userRepository.save(user);
            logger.info("Seeded user: {} / {}", email, password);
            return saved;
        });
    }

    // ── Categories ────────────────────────────────────────────────────────────

    private List<Category> seedCategories() {
        String[][] defs = {
            {"Electronics",        "Phones, laptops, accessories and more"},
            {"Clothing & Fashion", "Men, women and kids apparel"},
            {"Food & Beverages",   "Groceries, snacks, drinks and fresh produce"},
            {"Books & Stationery", "Textbooks, novels, pens and notebooks"},
            {"Sports & Fitness",   "Equipment, apparel and supplements"},
            {"Home & Kitchen",     "Furniture, cookware and home décor"},
        };
        List<Category> categories = new ArrayList<>();
        for (String[] d : defs) {
            categories.add(categoryRepository.findByName(d[0]).orElseGet(() ->
                    categoryRepository.save(Category.builder().name(d[0]).description(d[1]).build())));
        }
        logger.info("Seeded {} categories", categories.size());
        return categories;
    }

    // ── Products + Inventory ──────────────────────────────────────────────────

    private List<Product> seedProducts(List<Category> cats) {
        if (productRepository.count() > 0) {
            logger.info("Products already seeded, skipping.");
            return productRepository.findAll();
        }

        Category elec   = cats.get(0);
        Category cloth  = cats.get(1);
        Category food   = cats.get(2);
        Category books  = cats.get(3);
        Category sports = cats.get(4);
        Category home   = cats.get(5);

        // {name, sku, price (RWF), category, status, stock}
        Object[][] defs = {
            {"Samsung Galaxy A54",            "ELEC-001", 450000, elec,   ProductStatus.ACTIVE, 45},
            {"Tecno Spark 20",                "ELEC-002", 189000, elec,   ProductStatus.ACTIVE, 82},
            {"HP Laptop 15",                  "ELEC-003", 750000, elec,   ProductStatus.ACTIVE, 18},
            {"Wireless Earbuds Pro",           "ELEC-004",  35000, elec,   ProductStatus.ACTIVE,  3},
            {"USB-C Power Bank 20000mAh",      "ELEC-005",  28000, elec,   ProductStatus.ACTIVE, 60},
            {"Bluetooth Speaker Mini",         "ELEC-006",  22000, elec,   ProductStatus.DRAFT,  30},
            {"Men's Polo Shirt",              "CLTH-001",  12000, cloth,  ProductStatus.ACTIVE, 120},
            {"Women's Summer Dress",          "CLTH-002",  18500, cloth,  ProductStatus.ACTIVE,  75},
            {"Kids' School Uniform",          "CLTH-003",   9500, cloth,  ProductStatus.ACTIVE,  90},
            {"Running Sneakers",              "CLTH-004",  32000, cloth,  ProductStatus.ACTIVE,  40},
            {"Inzoga y'Inka (Milk) 1L",       "FOOD-001",   1200, food,   ProductStatus.ACTIVE, 200},
            {"Isombe (Cassava Leaves) 500g",  "FOOD-002",    800, food,   ProductStatus.ACTIVE, 150},
            {"Umutsima Rice 5kg",             "FOOD-003",   5500, food,   ProductStatus.ACTIVE,  80},
            {"Inyanya (Tomatoes) 1kg",        "FOOD-004",   1000, food,   ProductStatus.ACTIVE, 300},
            {"Advanced Mathematics Textbook", "BOOK-001",   8000, books,  ProductStatus.ACTIVE,  50},
            {"Kinyarwanda Novel – Akayezu",   "BOOK-002",   4500, books,  ProductStatus.ACTIVE,  35},
            {"English-Kinyarwanda Dictionary","BOOK-003",   6500, books,  ProductStatus.ACTIVE,  25},
            {"Football (Size 5)",             "SPRT-001",  15000, sports, ProductStatus.ACTIVE,  55},
            {"Yoga Mat",                      "SPRT-002",  12000, sports, ProductStatus.ACTIVE,  40},
            {"Non-stick Cooking Set 5pcs",    "HOME-001",  45000, home,   ProductStatus.ACTIVE,  22},
            {"LED Desk Lamp",                 "HOME-002",  11000, home,   ProductStatus.ACTIVE,  48},
            {"Office Chair – Ergonomic",      "HOME-003", 125000, home,   ProductStatus.DRAFT,   8},
        };

        List<Product> products = new ArrayList<>();
        for (Object[] d : defs) {
            InventoryItem inv = inventoryItemRepository.findBySku((String) d[1]).orElseGet(() ->
                    inventoryItemRepository.save(InventoryItem.builder()
                            .sku((String) d[1])
                            .productName((String) d[0])
                            .quantity((int) d[5])
                            .lowStockThreshold(10)
                            .location("Warehouse A – Kigali")
                            .build()));

            Product p = Product.builder()
                    .name((String) d[0])
                    .sku((String) d[1])
                    .price(BigDecimal.valueOf(((Number) d[2]).longValue()))
                    .description("High-quality " + d[0] + " available at Luz Technology. Delivered across Rwanda.")
                    .category((Category) d[3])
                    .status((ProductStatus) d[4])
                    .averageRating(BigDecimal.valueOf(Math.round((Math.random() * 1.5 + 3.5) * 10.0) / 10.0))
                    .inventoryItem(inv)
                    .build();
            products.add(productRepository.save(p));
        }

        logger.info("Seeded {} products", products.size());
        return products;
    }

    // ── Orders ────────────────────────────────────────────────────────────────

    private void seedOrders(List<User> users, List<Product> products) {
        if (orderRepository.count() > 0) {
            logger.info("Orders already seeded, skipping.");
            return;
        }

        List<User> customers = users.subList(3, users.size()); // indices 3-7

        // {customerIdx, productIndices[], status, paymentMethod}
        Object[][] orderDefs = {
            {0, new int[]{0, 3},    OrderStatus.DELIVERED,  "MTN_MOMO"},
            {1, new int[]{6, 7},    OrderStatus.SHIPPED,    "MTN_MOMO"},
            {2, new int[]{10, 11},  OrderStatus.PAID,       "PAYPAL"},
            {3, new int[]{2},       OrderStatus.PROCESSING, "BK_CARD"},
            {4, new int[]{17, 18},  OrderStatus.DELIVERED,  "MTN_MOMO"},
            {0, new int[]{14, 15},  OrderStatus.CANCELLED,  "MTN_MOMO"},
            {1, new int[]{1, 4},    OrderStatus.CREATED,    "AIRTEL"},
            {2, new int[]{19},      OrderStatus.PAID,       "MTN_MOMO"},
            {3, new int[]{8, 9},    OrderStatus.DELIVERED,  "BK_CARD"},
            {4, new int[]{12},      OrderStatus.PROCESSING, "MTN_MOMO"},
            {0, new int[]{20},      OrderStatus.PAID,       "MTN_MOMO"},
            {1, new int[]{13, 16},  OrderStatus.SHIPPED,    "PAYPAL"},
        };

        int orderNum = 1000;
        for (Object[] def : orderDefs) {
            User customer = customers.get((int) def[0]);
            int[] productIndices = (int[]) def[1];
            OrderStatus status = (OrderStatus) def[2];
            String paymentMethod = (String) def[3];

            Order order = Order.builder()
                    .orderNumber("LT-" + (++orderNum))
                    .customer(customer)
                    .status(status)
                    .shippingAddress("Kigali, Rwanda")
                    .billingAddress("Kigali, Rwanda")
                    .paymentMethod(paymentMethod)
                    .paymentReference(status != OrderStatus.CREATED && status != OrderStatus.CANCELLED
                            ? "REF-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase()
                            : null)
                    .orderItems(new ArrayList<>())
                    .totalAmount(BigDecimal.ZERO)
                    .build();

            Order savedOrder = orderRepository.save(order);
            BigDecimal total = BigDecimal.ZERO;

            for (int idx : productIndices) {
                if (idx >= products.size()) continue;
                Product product = products.get(idx);
                int qty = (int)(Math.random() * 3 + 1);
                BigDecimal unitPrice = product.getPrice();
                BigDecimal subtotal = unitPrice.multiply(BigDecimal.valueOf(qty));
                total = total.add(subtotal);

                OrderItem item = OrderItem.builder()
                        .order(savedOrder)
                        .product(product)
                        .quantity(qty)
                        .unitPrice(unitPrice)
                        .subTotal(subtotal)
                        .build();
                savedOrder.getOrderItems().add(item);
            }

            savedOrder.setTotalAmount(total);
            orderRepository.save(savedOrder);
        }
        logger.info("Seeded {} orders", orderDefs.length);
    }

    // ── Customer Profiles ─────────────────────────────────────────────────────

    private void seedCustomerProfiles(List<User> users) {
        CustomerSegment premium = customerSegmentRepository.findByName("PREMIUM").orElseGet(() ->
                customerSegmentRepository.save(CustomerSegment.builder()
                        .name("PREMIUM").description("High-value customers").build()));
        CustomerSegment regular = customerSegmentRepository.findByName("REGULAR").orElseGet(() ->
                customerSegmentRepository.save(CustomerSegment.builder()
                        .name("REGULAR").description("Regular shoppers").build()));
        CustomerSegment newSeg = customerSegmentRepository.findByName("NEW").orElseGet(() ->
                customerSegmentRepository.save(CustomerSegment.builder()
                        .name("NEW").description("Recently registered customers").build()));

        // {userIndex, totalSpent, totalPurchases, daysAgoLastPurchase, segment}
        Object[][] profiles = {
            {3, 475000L,  6, 5,  premium},
            {4,  87500L,  2, 12, regular},
            {5, 234000L,  4, 3,  premium},
            {6,  15000L,  1, 20, newSeg},
            {7, 312000L,  5, 7,  regular},
        };

        for (Object[] p : profiles) {
            User customer = users.get((int) p[0]);
            if (customerProfileRepository.findByCustomerId(customer.getId()).isEmpty()) {
                customerProfileRepository.save(CustomerProfile.builder()
                        .customer(customer)
                        .totalSpent(BigDecimal.valueOf((long) p[1]))
                        .totalPurchases((int) p[2])
                        .lastPurchaseDate(LocalDate.now().minusDays((int) p[3]))
                        .segment((CustomerSegment) p[4])
                        .build());
            }
        }
        logger.info("Seeded customer profiles.");
    }

    // ── Notifications ─────────────────────────────────────────────────────────

    private void seedNotifications(List<User> users) {
        if (notificationRepository.count() > 0) return;

        User admin     = users.get(0);
        User customer1 = users.get(3);
        User customer2 = users.get(4);

        notificationRepository.saveAll(List.of(
            Notification.builder().user(admin).title("Low Stock Alert")
                .message("Wireless Earbuds Pro has only 3 units left in stock.").type("SYSTEM").read(false).build(),
            Notification.builder().user(admin).title("New Order Received")
                .message("Order LT-1001 placed by John Doe — RWF 485,000.").type("ORDER").read(false).build(),
            Notification.builder().user(admin).title("New Support Ticket")
                .message("Jane Smith opened a HIGH priority ticket.").type("SUPPORT").read(true).build(),
            Notification.builder().user(customer1).title("Order Shipped")
                .message("Your order LT-1001 has been shipped and is on its way!").type("ORDER").read(false).build(),
            Notification.builder().user(customer1).title("Exclusive Offer")
                .message("Use code SAVE20 to get 20% off your next purchase.").type("PROMO").read(false).build(),
            Notification.builder().user(customer2).title("Order Delivered")
                .message("Your order LT-1005 has been delivered. Enjoy!").type("ORDER").read(true).build(),
            Notification.builder().user(customer2).title("Leave a Review")
                .message("How was your Samsung Galaxy A54? Share your experience!").type("SYSTEM").read(false).build()
        ));
        logger.info("Seeded notifications.");
    }

    // ── Coupons ───────────────────────────────────────────────────────────────

    private void seedCoupons() {
        if (couponRepository.count() > 0) return;

        couponRepository.saveAll(List.of(
            Coupon.builder().code("SAVE20").amount(BigDecimal.valueOf(20)).type("PERCENTAGE")
                .expiryDate(LocalDateTime.now().plusMonths(3)).active(true).usageLimit(100).currentUsage(0).build(),
            Coupon.builder().code("WELCOME10").amount(BigDecimal.valueOf(10)).type("PERCENTAGE")
                .expiryDate(LocalDateTime.now().plusMonths(6)).active(true).usageLimit(500).currentUsage(0).build(),
            Coupon.builder().code("FLASH50").amount(BigDecimal.valueOf(50)).type("PERCENTAGE")
                .expiryDate(LocalDateTime.now().plusDays(7)).active(true).usageLimit(50).currentUsage(0).build(),
            Coupon.builder().code("FIXED5K").amount(BigDecimal.valueOf(5000)).type("FIXED")
                .expiryDate(LocalDateTime.now().plusMonths(2)).active(true)
                .minimumOrderAmount(BigDecimal.valueOf(20000)).usageLimit(200).currentUsage(0).build(),
            Coupon.builder().code("EXPIRED5").amount(BigDecimal.valueOf(5)).type("PERCENTAGE")
                .expiryDate(LocalDateTime.now().minusDays(10)).active(false).usageLimit(100).currentUsage(12).build()
        ));
        logger.info("Seeded coupons.");
    }

    // ── Support Tickets ───────────────────────────────────────────────────────

    private void seedSupportTickets(List<User> users) {
        if (supportTicketRepository.count() > 0) return;

        User agent     = users.get(2);
        User customer1 = users.get(3);
        User customer2 = users.get(4);
        User customer3 = users.get(5);
        User customer4 = users.get(6);

        supportTicketRepository.saveAll(List.of(
            SupportTicket.builder().customer(customer1).assignedAgent(agent)
                .title("Order LT-1001 not yet delivered")
                .description("I placed my order 5 days ago but it still shows as processing. Please help.")
                .status("OPEN").priority("HIGH").build(),
            SupportTicket.builder().customer(customer2).assignedAgent(agent)
                .title("Wrong item received")
                .description("I ordered a Men's Polo Shirt in size L but received size S. I need a replacement.")
                .status("IN_PROGRESS").priority("MEDIUM").build(),
            SupportTicket.builder().customer(customer3)
                .title("How to apply coupon code?")
                .description("I tried SAVE20 during checkout but it didn't apply. Can you guide me?")
                .status("CLOSED").priority("LOW").build(),
            SupportTicket.builder().customer(customer1)
                .title("Payment failed but money was deducted")
                .description("MTN MoMo deducted 450,000 RWF but the order shows unpaid.")
                .status("OPEN").priority("HIGH").build(),
            SupportTicket.builder().customer(customer2)
                .title("Request for invoice copy")
                .description("Please send me the invoice for order LT-1002 for my records.")
                .status("CLOSED").priority("LOW").build(),
            SupportTicket.builder().customer(customer4)
                .title("Product quality issue")
                .description("The Yoga Mat I received has a defect — the surface is peeling after one use.")
                .status("OPEN").priority("MEDIUM").build()
        ));
        logger.info("Seeded support tickets.");
    }
}
