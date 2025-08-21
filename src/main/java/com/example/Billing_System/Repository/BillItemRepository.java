package com.example.Billing_System.Repository;

import com.example.Billing_System.Models.Bill;
import com.example.Billing_System.Models.BillItem;
import com.example.Billing_System.Models.Item;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface BillItemRepository extends JpaRepository<BillItem, Long> {

    // Find all items in a specific bill
    List<BillItem> findByBill(Bill bill);

    // Find all bill items that contain a specific item
    List<BillItem> findByItem(Item item);
}