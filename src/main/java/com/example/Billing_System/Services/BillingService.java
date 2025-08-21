package com.example.Billing_System.Services;

import com.example.Billing_System.Models.*;
import com.example.Billing_System.Repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class BillingService {

    @Autowired
    private BillRepository billRepository;

    @Autowired
    private BillItemRepository billItemRepository;

    @Autowired
    private ItemRepository itemRepository;

    @Autowired
    private UserRepository userRepository;

    // CREATE A NEW BILL
    public Bill createNewBill(Long customerId, Long cashierId) {
        Optional<User> customer = userRepository.findById(customerId);
        Optional<User> cashier = userRepository.findById(cashierId);

        if (customer.isEmpty() || cashier.isEmpty()) {
            throw new RuntimeException("Customer or Cashier not found");
        }

        // Generate bill number (simple format: B + timestamp)
        String billNumber = "B" + System.currentTimeMillis();

        Bill bill = new Bill(customer.get(), cashier.get(), billNumber);
        return billRepository.save(bill);
    }

    // ADD ITEM TO BILL
    public String addItemToBill(Long billId, Long itemId, Integer quantity) {
        Optional<Bill> billOpt = billRepository.findById(billId);
        Optional<Item> itemOpt = itemRepository.findById(itemId);

        if (billOpt.isEmpty()) {
            return "Bill not found";
        }
        if (itemOpt.isEmpty()) {
            return "Item not found";
        }

        Bill bill = billOpt.get();
        Item item = itemOpt.get();

        // Check if we have enough quantity in stock
        if (item.getQuantity() < quantity) {
            return "Not enough quantity in stock. Available: " + item.getQuantity();
        }

        // Create bill item
        BillItem billItem = new BillItem(bill, item, quantity, item.getPrice());

        // Apply item discount if exists
        if (item.getDiscountRate() != null && item.getDiscountRate() > 0) {
            BigDecimal discount = billItem.getUnitPrice()
                    .multiply(BigDecimal.valueOf(quantity))
                    .multiply(BigDecimal.valueOf(item.getDiscountRate() / 100));
            billItem.setItemDiscount(discount);
        }

        billItemRepository.save(billItem);

        // Update item quantity in stock
        item.setQuantity(item.getQuantity() - quantity);
        itemRepository.save(item);

        // Update bill totals
        updateBillTotals(billId);

        return "Item added to bill successfully";
    }

    // UPDATE BILL TOTALS (calculate total, discount, final amount)
    public void updateBillTotals(Long billId) {
        Optional<Bill> billOpt = billRepository.findById(billId);
        if (billOpt.isEmpty()) {
            return;
        }

        Bill bill = billOpt.get();
        List<BillItem> billItems = billItemRepository.findByBill(bill);

        BigDecimal totalAmount = BigDecimal.ZERO;
        BigDecimal totalDiscount = BigDecimal.ZERO;

        for (BillItem billItem : billItems) {
            totalAmount = totalAmount.add(
                    billItem.getUnitPrice().multiply(BigDecimal.valueOf(billItem.getQuantity()))
            );
            if (billItem.getItemDiscount() != null) {
                totalDiscount = totalDiscount.add(billItem.getItemDiscount());
            }
        }

        bill.setTotalAmount(totalAmount);
        bill.setDiscountAmount(totalDiscount);
        bill.setFinalAmount(totalAmount.subtract(totalDiscount));

        billRepository.save(bill);
    }

    // GET BILL BY ID WITH ALL ITEMS
    public Optional<Bill> getBillById(Long billId) {
        return billRepository.findById(billId);
    }

    // GET ALL BILLS
    public List<Bill> getAllBills() {
        return billRepository.findAllByOrderByBillDateDesc();
    }

    // GET BILLS BY CUSTOMER
    public List<Bill> getBillsByCustomer(Long customerId) {
        Optional<User> customer = userRepository.findById(customerId);
        if (customer.isEmpty()) {
            throw new RuntimeException("Customer not found");
        }
        return billRepository.findByCustomer(customer.get());
    }

    // GET BILL ITEMS FOR A SPECIFIC BILL
    public List<BillItem> getBillItems(Long billId) {
        Optional<Bill> bill = billRepository.findById(billId);
        if (bill.isEmpty()) {
            throw new RuntimeException("Bill not found");
        }
        return billItemRepository.findByBill(bill.get());
    }

    // REMOVE ITEM FROM BILL
    public String removeItemFromBill(Long billItemId) {
        Optional<BillItem> billItemOpt = billItemRepository.findById(billItemId);

        if (billItemOpt.isEmpty()) {
            return "Bill item not found";
        }

        BillItem billItem = billItemOpt.get();

        // Return quantity back to stock
        Item item = billItem.getItem();
        item.setQuantity(item.getQuantity() + billItem.getQuantity());
        itemRepository.save(item);

        // Remove the bill item
        billItemRepository.delete(billItem);

        // Update bill totals
        updateBillTotals(billItem.getBill().getId());

        return "Item removed from bill successfully";
    }

    // DELETE ENTIRE BILL
    public String deleteBill(Long billId) {
        Optional<Bill> billOpt = billRepository.findById(billId);

        if (billOpt.isEmpty()) {
            return "Bill not found";
        }

        Bill bill = billOpt.get();
        List<BillItem> billItems = billItemRepository.findByBill(bill);

        // Return all quantities back to stock
        for (BillItem billItem : billItems) {
            Item item = billItem.getItem();
            item.setQuantity(item.getQuantity() + billItem.getQuantity());
            itemRepository.save(item);
        }

        // Delete bill (bill items will be deleted automatically due to cascade)
        billRepository.delete(bill);

        return "Bill deleted successfully";
    }

    public Map<String, Object> getMonthlyReportData(int month, int year) {
        // Get all bills for the specified month
        List<Bill> monthlyBills = getAllBills().stream()
                .filter(bill -> bill.getBillDate().getMonthValue() == month &&
                        bill.getBillDate().getYear() == year)
                .collect(Collectors.toList());

        // Calculate weekly revenue (4-5 weeks per month)
        Map<String, BigDecimal> weeklyRevenue = new HashMap<>();

        LocalDateTime firstDay = LocalDateTime.of(year, month, 1, 0, 0);
        LocalDateTime lastDay = firstDay.plusMonths(1).minusDays(1);

        LocalDateTime weekStart = firstDay;
        int weekNumber = 1;

        while (weekStart.isBefore(lastDay) || weekStart.isEqual(lastDay)) {
            LocalDateTime weekEnd = weekStart.plusDays(6);
            if (weekEnd.isAfter(lastDay)) {
                weekEnd = lastDay;
            }

            final LocalDateTime finalWeekStart = weekStart;
            final LocalDateTime finalWeekEnd = weekEnd.withHour(23).withMinute(59).withSecond(59);

            BigDecimal weekRevenue = monthlyBills.stream()
                    .filter(bill -> !bill.getBillDate().isBefore(finalWeekStart) &&
                            !bill.getBillDate().isAfter(finalWeekEnd))
                    .map(Bill::getFinalAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            weeklyRevenue.put("Week " + weekNumber, weekRevenue);

            weekStart = weekEnd.plusDays(1);
            weekNumber++;

            if (weekNumber > 6) break;
        }

        // Calculate totals
        BigDecimal totalRevenue = monthlyBills.stream()
                .map(Bill::getFinalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        long uniqueCustomers = monthlyBills.stream()
                .map(bill -> bill.getCustomer().getId())
                .distinct()
                .count();

        Map<String, Object> reportData = new HashMap<>();
        reportData.put("month", month);
        reportData.put("year", year);
        reportData.put("monthName", java.time.Month.of(month).name());
        reportData.put("weeklyRevenue", weeklyRevenue);
        reportData.put("totalBills", monthlyBills.size());
        reportData.put("totalRevenue", totalRevenue);
        reportData.put("uniqueCustomers", uniqueCustomers);

        return reportData;
    }

    public Map<String, Object> getDailyReportData(int month, int year) {
        // Get all bills for the specified month
        List<Bill> monthlyBills = getAllBills().stream()
                .filter(bill -> bill.getBillDate().getMonthValue() == month &&
                        bill.getBillDate().getYear() == year)
                .collect(Collectors.toList());

        // Calculate daily revenue for the entire month
        Map<String, BigDecimal> dailyRevenue = new LinkedHashMap<>();

        LocalDateTime firstDay = LocalDateTime.of(year, month, 1, 0, 0);
        LocalDateTime lastDay = firstDay.plusMonths(1).minusDays(1);

        // Initialize all days of the month with zero revenue
        for (int day = 1; day <= lastDay.getDayOfMonth(); day++) {
            String dayKey = String.format("%02d", day); // Format as "01", "02", etc.
            dailyRevenue.put(dayKey, BigDecimal.ZERO);
        }

        // Calculate actual revenue for each day
        for (Bill bill : monthlyBills) {
            String dayKey = String.format("%02d", bill.getBillDate().getDayOfMonth());
            BigDecimal currentRevenue = dailyRevenue.get(dayKey);
            dailyRevenue.put(dayKey, currentRevenue.add(bill.getFinalAmount()));
        }

        // Calculate totals
        BigDecimal totalRevenue = monthlyBills.stream()
                .map(Bill::getFinalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        long uniqueCustomers = monthlyBills.stream()
                .map(bill -> bill.getCustomer().getId())
                .distinct()
                .count();

        Map<String, Object> reportData = new HashMap<>();
        reportData.put("month", month);
        reportData.put("year", year);
        reportData.put("monthName", java.time.Month.of(month).name());
        reportData.put("dailyRevenue", dailyRevenue);
        reportData.put("totalBills", monthlyBills.size());
        reportData.put("totalRevenue", totalRevenue);
        reportData.put("uniqueCustomers", uniqueCustomers);

        return reportData;
    }


}