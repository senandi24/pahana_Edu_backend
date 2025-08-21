package com.example.Billing_System.Repository;

import com.example.Billing_System.Models.Bill;
import com.example.Billing_System.Models.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface BillRepository extends JpaRepository<Bill, Long> {

    // Find bills by customer
    List<Bill> findByCustomer(User customer);

    // Find bills by cashier
    List<Bill> findByCashier(User cashier);

    // Find bill by bill number
    Optional<Bill> findByBillNumber(String billNumber);

    // Find all bills ordered by date (newest first)
    List<Bill> findAllByOrderByBillDateDesc();
}