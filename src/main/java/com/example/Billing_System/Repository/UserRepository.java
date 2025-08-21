package com.example.Billing_System.Repository;

import com.example.Billing_System.Models.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    // Find user by email (used for login)
    Optional<User> findByEmail(String email);

    // Check if email already exists (used in registration)
    boolean existsByEmail(String email);

    // Check if NIC already exists (used in registration)
    boolean existsByNic(String nic);
}