package com.example.Billing_System.Models;

import com.example.Billing_System.Enum.UserRole;
import jakarta.persistence.*;

@Entity  // This tells Spring this is a database table
@Table(name = "users")  // Table name will be "users"
public class User {

    @Id  // This is the primary key
    @GeneratedValue(strategy = GenerationType.IDENTITY)  // Auto-increment ID
    private Long id;

    private String name;  // User's full name

    private String password;  // Encrypted password

    @Column(unique = true)  // Email must be unique in database
    private String email;

    @Column(unique = true)  // NIC must be unique in database
    private String nic;  // National ID Card number

    private String phoneNumber;  // Phone number

    @Enumerated(EnumType.STRING)  // Store enum as text in database
    private UserRole userRole;  // ADMIN, CASHIER, or CUSTOMER

    // Default constructor (required by JPA)
    public User() {
    }

    // Constructor to create user with all data
    public User(String name, String password, String email, String nic, String phoneNumber, UserRole userRole) {
        this.name = name;
        this.password = password;
        this.email = email;
        this.nic = nic;
        this.phoneNumber = phoneNumber;
        this.userRole = userRole;
    }

    // Getter methods (to read data)
    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getPassword() {
        return password;
    }

    public String getEmail() {
        return email;
    }

    public String getNic() {
        return nic;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public UserRole getUserRole() {
        return userRole;
    }

    // Setter methods (to change data)
    public void setId(Long id) {
        this.id = id;
    }

    public void setName(String name) {
        this.name = name;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public void setNic(String nic) {
        this.nic = nic;
    }

    public void setPhoneNumber(String phoneNumber) {
        this.phoneNumber = phoneNumber;
    }

    public void setUserRole(UserRole userRole) {
        this.userRole = userRole;
    }
}