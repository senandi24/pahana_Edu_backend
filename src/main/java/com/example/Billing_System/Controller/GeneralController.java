package com.example.Billing_System.Controller;

import com.example.Billing_System.Enum.UserRole;
import com.example.Billing_System.Repository.UserRepository;
import com.example.Billing_System.Services.*;
import com.example.Billing_System.Models.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import jakarta.servlet.http.HttpSession;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/general")
public class GeneralController {

    @Autowired
    private UserService userService;
    @Autowired
    private ItemService itemService;
    @Autowired
    private CategoryService categoryService;
    @Autowired
    private BillingService billingService;
    @Autowired
    private PdfEmailService pdfEmailService;
    @Autowired
    private UserRepository userRepository;

    // Check admin role
    private boolean isAdmin(HttpSession session) {
        Object userIdObj = session.getAttribute("userId");
        Object emailObj = session.getAttribute("email");
        Object nameObj = session.getAttribute("name");
        Object roleObj = session.getAttribute("role");

        System.out.println("=== SESSION DEBUG ===");
        System.out.println("Session ID: " + session.getId());
        System.out.println("User ID: " + userIdObj);
        System.out.println("Email: " + emailObj);
        System.out.println("Name: " + nameObj);
        System.out.println("Role: " + roleObj);
        System.out.println("Role type: " + (roleObj != null ? roleObj.getClass().getSimpleName() : "null"));
        System.out.println("Is Admin: " + "ADMIN".equals(roleObj));
        System.out.println("====================");

        return "ADMIN".equals(roleObj);
    }

    // Check cashier role
    private boolean isCashier(HttpSession session) {
        String role = (String) session.getAttribute("role");
        return "CASHIER".equals(role);
    }

    private boolean isAuthorized(HttpSession session) {
        return isAdmin(session) || isCashier(session);
    }

    // ========== USER MANAGEMENT ==========
    @PostMapping("/users")
    public ResponseEntity<?> registerUser(@RequestBody Map<String, String> request, HttpSession session) {
        if (!isAuthorized(session)) return ResponseEntity.status(403).body("Access denied");

        String requestedRole = request.get("role");

        // Admin can create any user except admin, Cashier can only create customers
        if (isAdmin(session)) {
            if ("ADMIN".equals(requestedRole)) {
                return ResponseEntity.status(400).body("Cannot create admin");
            }
        } else if (isCashier(session)) {
            // Cashier can only create customers
            if (!"CUSTOMER".equals(requestedRole)) {
                return ResponseEntity.status(400).body("Cashiers can only create customers");
            }
        }

        String result = userService.registerUser(
                request.get("name"), request.get("password"), request.get("email"),
                request.get("nic"), request.get("phoneNumber"), requestedRole);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/users/{email}")
    public ResponseEntity<?> findByEmail(@PathVariable String email, HttpSession session) {
        if (!isAuthorized(session)) return ResponseEntity.status(403).body("Access denied");
        return ResponseEntity.ok(userService.findByEmail(email));
    }

    @DeleteMapping("/users/{email}")
    public ResponseEntity<?> deleteUser(@PathVariable String email, HttpSession session) {
        if (!isAuthorized(session)) return ResponseEntity.status(403).body("Access denied");

        // Find user by email - this returns Optional<User>
        Optional<User> userOptional = userService.findByEmail(email);

        // Check if user exists
        if (userOptional.isEmpty()) {
            return ResponseEntity.status(404).body("User not found");
        }

        // Get the actual User object from Optional
        User userToDelete = userOptional.get();

        // Get the user role (use getUserRole() method, not getRole())
        UserRole roleToDelete = userToDelete.getUserRole();

        // Admin cannot delete another admin
        if (isAdmin(session) && roleToDelete == UserRole.ADMIN) {
            return ResponseEntity.status(400).body("Admin cannot delete another admin");
        }

        // Cashier can only delete customers
        if (isCashier(session) && roleToDelete != UserRole.CUSTOMER) {
            return ResponseEntity.status(400).body("Cashiers can only delete customers");
        }

        // Call the service method to delete the user
        String result = userService.deleteUser(email);

        if (result.equals("User deleted successfully")) {
            return ResponseEntity.ok().body(result);
        } else {
            return ResponseEntity.status(400).body(result);
        }
    }

    @GetMapping("/users")
    public ResponseEntity<?> getAllUsers(HttpSession session) {
        if (!isAuthorized(session)) return ResponseEntity.status(403).body("Access denied");

        String currentUserRole = (String) session.getAttribute("role");
        Long currentUserId = (Long) session.getAttribute("userId");

        List<User> allUsers = userRepository.findAll();

        // Filter users based on role permissions
        List<User> filteredUsers = allUsers.stream()
                .filter(user -> {
                    // Don't show the current user in the list
                    if (user.getId().equals(currentUserId)) {
                        return false;
                    }

                    if ("ADMIN".equals(currentUserRole)) {
                        // Admin can see cashiers and customers, but not other admins
                        return user.getUserRole() == UserRole.CASHIER || user.getUserRole() == UserRole.CUSTOMER;
                    } else if ("CASHIER".equals(currentUserRole)) {
                        // Cashier can only see customers, not other cashiers or admins
                        return user.getUserRole() == UserRole.CUSTOMER;
                    }

                    return false;
                })
                .collect(Collectors.toList());

        return ResponseEntity.ok(filteredUsers);
    }

    // ========== ITEM MANAGEMENT ==========
    @PostMapping(value = "/items", consumes = "multipart/form-data")
    public ResponseEntity<?> addItem(@RequestParam Map<String, String> params,
                                     @RequestParam("image") MultipartFile image,
                                     HttpSession session) throws Exception {
        if (!isAuthorized(session)) return ResponseEntity.status(403).body("Access denied");

        // Check for required fields
        if (params.get("categoryId") == null) return ResponseEntity.badRequest().body("categoryId required");
        if (params.get("price") == null) return ResponseEntity.badRequest().body("price required");
        if (params.get("quantity") == null) return ResponseEntity.badRequest().body("quantity required");

        Item item = new Item();
        item.setCode(params.get("code"));
        item.setName(params.get("name"));
        item.setPrice(new BigDecimal(params.get("price")));
        item.setQuantity(Integer.parseInt(params.get("quantity")));
        item.setImage(image.getBytes());
        item.setCategory(categoryService.getCategoryById(Long.parseLong(params.get("categoryId"))).get());

        return ResponseEntity.ok(itemService.addItem(item));
    }




    @PutMapping("/items/{id}")
    public ResponseEntity<?> updateItem(@PathVariable Long id,
                                        @RequestParam Map<String, String> params,
                                        @RequestParam(value = "image", required = false) MultipartFile image,
                                        HttpSession session) throws Exception {
        if (!isAuthorized(session)) return ResponseEntity.status(403).body("Access denied");

        // Get existing item
        Optional<Item> existingItemOpt = itemService.getItemById(id);
        if (existingItemOpt.isEmpty()) {
            return ResponseEntity.status(404).body("Item not found");
        }

        Item existingItem = existingItemOpt.get();
        Item updatedItem = new Item();
        updatedItem.setId(id);

        // Update fields from parameters
        updatedItem.setCode(params.get("code"));
        updatedItem.setName(params.get("name"));
        updatedItem.setPrice(new BigDecimal(params.get("price")));
        updatedItem.setQuantity(Integer.parseInt(params.get("quantity")));

        // Handle discount rate
        if (params.get("discountRate") != null && !params.get("discountRate").isEmpty()) {
            updatedItem.setDiscountRate(Double.parseDouble(params.get("discountRate")));
        }

        // Handle category
        updatedItem.setCategory(categoryService.getCategoryById(Long.parseLong(params.get("categoryId"))).get());

        // Handle image: if new image provided, use it; otherwise keep existing image
        if (image != null && !image.isEmpty()) {
            updatedItem.setImage(image.getBytes());
        } else {
            // Keep existing image
            updatedItem.setImage(existingItem.getImage());
        }

        return ResponseEntity.ok(itemService.updateItem(id, updatedItem));
    }

    @GetMapping("/items/{id}/image")
    public ResponseEntity<byte[]> getItemImage(@PathVariable Long id, HttpSession session) {
        if (!isAuthorized(session)) return ResponseEntity.status(403).build();

        try {
            Optional<Item> itemOptional = itemService.getItemById(id);
            if (itemOptional.isEmpty()) {
                return ResponseEntity.notFound().build();
            }

            Item item = itemOptional.get();

            // If no image, return a simple placeholder or empty response instead of 404
            if (item.getImage() == null || item.getImage().length == 0) {
                // Option 1: Return empty 200 response
                return ResponseEntity.ok().build();


            }

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.IMAGE_JPEG);
            headers.setContentLength(item.getImage().length);

            return ResponseEntity.ok()
                    .headers(headers)
                    .body(item.getImage());

        } catch (Exception e) {
            // Log the error for debugging
            System.err.println("Error fetching image for item " + id + ": " + e.getMessage());
            return ResponseEntity.ok().build(); // Return empty 200 instead of 500
        }
    }


    @DeleteMapping("/items/{id}")
    public ResponseEntity<?> deleteItem(@PathVariable Long id, HttpSession session) {
        if (!isAuthorized(session)) return ResponseEntity.status(403).body("Access denied");
        itemService.deleteItem(id);
        return ResponseEntity.ok("Deleted");
    }

    @GetMapping("/items")
    public ResponseEntity<?> getAllItems(HttpSession session) {
        if (!isAuthorized(session)) return ResponseEntity.status(403).body("Access denied");
        return ResponseEntity.ok(itemService.getAllItems());
    }

    @GetMapping("/items/{id}")
    public ResponseEntity<?> getItemById(@PathVariable Long id, HttpSession session) {
        if (!isAuthorized(session)) return ResponseEntity.status(403).body("Access denied");
        return ResponseEntity.ok(itemService.getItemById(id));
    }

    @GetMapping("/items/name/{name}")
    public ResponseEntity<?> getItemByName(@PathVariable String name, HttpSession session) {
        if (!isAuthorized(session)) return ResponseEntity.status(403).body("Access denied");
        return ResponseEntity.ok(itemService.getItemByName(name));
    }

    @GetMapping("/items/code/{code}")
    public ResponseEntity<?> getItemByCode(@PathVariable String code, HttpSession session) {
        if (!isAuthorized(session)) return ResponseEntity.status(403).body("Access denied");
        return ResponseEntity.ok(itemService.getItemByCode(code));
    }

    // ========== CATEGORY MANAGEMENT ==========
    @PostMapping("/categories")
    public ResponseEntity<?> addCategory(@RequestBody Category category, HttpSession session) {
        if (!isAdmin(session)) return ResponseEntity.status(403).body("Access denied");
        return ResponseEntity.ok(categoryService.addCategory(category));
    }

    @PutMapping("/categories/{id}")
    public ResponseEntity<?> updateCategory(@PathVariable Long id, @RequestBody Category category, HttpSession session) {
        if (!isAdmin(session)) return ResponseEntity.status(403).body("Access denied");
        return ResponseEntity.ok(categoryService.updateCategory(id, category));
    }

    @DeleteMapping("/categories/{id}")
    public ResponseEntity<?> deleteCategory(@PathVariable Long id, HttpSession session) {
        if (!isAdmin(session)) return ResponseEntity.status(403).body("Access denied");
        categoryService.deleteCategory(id);
        return ResponseEntity.ok("Deleted");
    }

    @GetMapping("/categories")
    public ResponseEntity<?> getAllCategories(HttpSession session) {
        if (!isAuthorized(session)) return ResponseEntity.status(403).body("Access denied");
        return ResponseEntity.ok(categoryService.getAllCategories());
    }

    @GetMapping("/categories/{id}")
    public ResponseEntity<?> getCategoryById(@PathVariable Long id, HttpSession session) {
        if (!isAuthorized(session)) return ResponseEntity.status(403).body("Access denied");
        return ResponseEntity.ok(categoryService.getCategoryById(id));
    }

    @GetMapping("/categories/name/{name}")
    public ResponseEntity<?> getCategoryByName(@PathVariable String name, HttpSession session) {
        if (!isAuthorized(session)) return ResponseEntity.status(403).body("Access denied");
        return ResponseEntity.ok(categoryService.getCategoryByName(name));
    }

    // ========== CORE BILLING OPERATIONS (CASHIER ONLY) ==========
    @PostMapping("/bills")
    public ResponseEntity<?> createNewBill(@RequestParam Long customerId, HttpSession session) {
        if (!isCashier(session)) return ResponseEntity.status(403).body("Access denied - Cashier only");

        // Get the cashier ID from the session (logged-in user)
        Long cashierId = (Long) session.getAttribute("userId");

        return ResponseEntity.ok(billingService.createNewBill(customerId, cashierId));
    }

    @PostMapping("/bills/{billId}/items")
    public ResponseEntity<?> addItemToBill(@PathVariable Long billId, @RequestParam Long itemId, @RequestParam Integer quantity, HttpSession session) {
        if (!isCashier(session)) return ResponseEntity.status(403).body("Access denied - Cashier only");
        return ResponseEntity.ok(billingService.addItemToBill(billId, itemId, quantity));
    }

    @DeleteMapping("/bills/items/{billItemId}")
    public ResponseEntity<?> removeItemFromBill(@PathVariable Long billItemId, HttpSession session) {
        if (!isCashier(session)) return ResponseEntity.status(403).body("Access denied - Cashier only");
        return ResponseEntity.ok(billingService.removeItemFromBill(billItemId));
    }

    // ========== LIGHTWEIGHT BILL QUERIES ==========
    @GetMapping("/bills/{billId}/exists")
    public ResponseEntity<Map<String, Object>> billExists(@PathVariable Long billId, HttpSession session) {
        if (!isAuthorized(session)) return ResponseEntity.status(403).build();

        boolean exists = billingService.getBillById(billId).isPresent();
        Map<String, Object> response = new HashMap<>();
        response.put("exists", exists);
        response.put("billId", billId);

        return ResponseEntity.ok(response);
    }

    @GetMapping("/bills/summary")
    public ResponseEntity<?> getBillsSummary(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            HttpSession session) {

        if (!isAuthorized(session)) return ResponseEntity.status(403).body("Access denied");

        try {
            // Get paginated bills
            List<Bill> allBills = billingService.getAllBills();

            // Calculate pagination
            int start = page * size;
            int end = Math.min(start + size, allBills.size());

            if (start >= allBills.size()) {
                return ResponseEntity.ok(Map.of(
                        "bills", List.of(),
                        "totalElements", allBills.size(),
                        "totalPages", (int) Math.ceil((double) allBills.size() / size),
                        "currentPage", page,
                        "size", size
                ));
            }

            // Create lightweight bill summaries
            List<Map<String, Object>> billSummaries = allBills.subList(start, end)
                    .stream()
                    .map(bill -> {
                        Map<String, Object> summary = new HashMap<>();
                        summary.put("billId", bill.getId());
                        summary.put("billNumber", bill.getBillNumber());
                        summary.put("customerName", bill.getCustomer().getName());
                        summary.put("cashierName", bill.getCashier().getName());
                        summary.put("finalAmount", bill.getFinalAmount());
                        summary.put("billDate", bill.getBillDate());
                        summary.put("itemCount", bill.getBillItems() != null ? bill.getBillItems().size() : 0);
                        return summary;
                    })
                    .collect(Collectors.toList());

            Map<String, Object> response = new HashMap<>();
            response.put("bills", billSummaries);
            response.put("totalElements", allBills.size());
            response.put("totalPages", (int) Math.ceil((double) allBills.size() / size));
            response.put("currentPage", page);
            response.put("size", size);

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            return ResponseEntity.status(500).body("Error fetching bills summary: " + e.getMessage());
        }
    }

    @GetMapping("/bills/customer/{customerId}/summary")
    public ResponseEntity<?> getCustomerBillsSummary(@PathVariable Long customerId, HttpSession session) {
        if (!isAuthorized(session)) return ResponseEntity.status(403).body("Access denied");

        try {
            List<Bill> customerBills = billingService.getBillsByCustomer(customerId);

            List<Map<String, Object>> billSummaries = customerBills.stream()
                    .map(bill -> {
                        Map<String, Object> summary = new HashMap<>();
                        summary.put("billId", bill.getId());
                        summary.put("billNumber", bill.getBillNumber());
                        summary.put("finalAmount", bill.getFinalAmount());
                        summary.put("billDate", bill.getBillDate());
                        summary.put("itemCount", bill.getBillItems() != null ? bill.getBillItems().size() : 0);
                        return summary;
                    })
                    .collect(Collectors.toList());

            return ResponseEntity.ok(Map.of(
                    "customerId", customerId,
                    "bills", billSummaries,
                    "totalBills", billSummaries.size()
            ));

        } catch (Exception e) {
            return ResponseEntity.status(500).body("Error fetching customer bills: " + e.getMessage());
        }
    }

    // ========== PDF & EMAIL OPERATIONS ==========
    @PostMapping("/bills/{billId}/email")
    public ResponseEntity<?> emailBillToCustomer(@PathVariable Long billId, HttpSession session) {
        if (!isCashier(session)) return ResponseEntity.status(403).body("Access denied - Cashier only");
        String result = pdfEmailService.sendBillEmail(billId);
        return ResponseEntity.ok(Map.of("message", result, "billId", billId));
    }

    @GetMapping("/bills/{billId}/pdf")
    public ResponseEntity<byte[]> downloadBillPdf(@PathVariable Long billId, HttpSession session) {
        if (!isAuthorized(session)) return ResponseEntity.status(403).build();

        try {
            byte[] pdfData = pdfEmailService.generateBillPdf(billId);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_PDF);
            headers.setContentDispositionFormData("attachment", "Bill_" + billId + ".pdf");

            return ResponseEntity.ok()
                    .headers(headers)
                    .body(pdfData);
        } catch (Exception e) {
            return ResponseEntity.status(500).build();
        }
    }

    @GetMapping("/bills/history/pdf")
    public ResponseEntity<byte[]> downloadBillHistoryPdf(HttpSession session) {
        if (!isAuthorized(session)) return ResponseEntity.status(403).build();

        try {
            List<Bill> bills = billingService.getAllBills();
            byte[] pdfData = pdfEmailService.generateBillHistoryPdf(bills);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_PDF);
            headers.setContentDispositionFormData("attachment", "Bill_History.pdf");

            return ResponseEntity.ok()
                    .headers(headers)
                    .body(pdfData);
        } catch (Exception e) {
            return ResponseEntity.status(500).build();
        }
    }

    // Add this method to your GeneralController.java

    @GetMapping("/reports/monthly/{year}/{month}/pdf")
    public ResponseEntity<byte[]> downloadMonthlyReportPdf(@PathVariable int year,
                                                           @PathVariable int month,
                                                           HttpSession session) {
        if (!isAdmin(session)) return ResponseEntity.status(403).build();

        try {
            byte[] pdfData = pdfEmailService.generateMonthlyReportPdfWithChart(month, year);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_PDF);
            headers.setContentDispositionFormData("attachment", "Monthly_Report_" + month + "_" + year + ".pdf");

            return ResponseEntity.ok()
                    .headers(headers)
                    .body(pdfData);
        } catch (Exception e) {
            System.err.println("Error generating monthly report: " + e.getMessage());
            return ResponseEntity.status(500).build();
        }
    }

    @GetMapping("/reports/daily/{year}/{month}/pdf")
    public ResponseEntity<byte[]> downloadDailyReportPdf(@PathVariable int year,
                                                         @PathVariable int month,
                                                         HttpSession session) {
        if (!isAdmin(session)) return ResponseEntity.status(403).build();

        try {
            byte[] pdfData = pdfEmailService.generateDailyReportPdfWithChart(month, year);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_PDF);
            headers.setContentDispositionFormData("attachment", "Daily_Report_" + month + "_" + year + ".pdf");

            return ResponseEntity.ok()
                    .headers(headers)
                    .body(pdfData);
        } catch (Exception e) {
            System.err.println("Error generating daily report: " + e.getMessage());
            return ResponseEntity.status(500).build();
        }
    }


}