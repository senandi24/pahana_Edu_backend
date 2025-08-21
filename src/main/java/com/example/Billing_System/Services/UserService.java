package com.example.Billing_System.Services;

import com.example.Billing_System.Enum.UserRole;
import com.example.Billing_System.Models.User;
import com.example.Billing_System.Repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import java.util.Optional;
import java.util.regex.Pattern;

@Service  // Tells Spring this is a service class (business logic)
public class UserService {

    @Autowired  // Spring automatically provides these objects
    private UserRepository userRepository;

    @Autowired  // Spring provides the password encoder we created in SecurityConfig
    private PasswordEncoder passwordEncoder;

    @Autowired  // Spring provides the email service
    private PdfEmailService emailService;

    // Email validation pattern
    private static final String EMAIL_PATTERN =
            "^[a-zA-Z0-9_+&*-]+(?:\\.[a-zA-Z0-9_+&*-]+)*@(?:[a-zA-Z0-9-]+\\.)+[a-zA-Z]{2,7}$";

    private static final Pattern pattern = Pattern.compile(EMAIL_PATTERN);

    // Method to validate email format
    private boolean isValidEmail(String email) {
        return pattern.matcher(email).matches();
    }

    // Method to register a new user
    public String registerUser(String name, String password, String email, String nic, String phoneNumber, String role) {

        // Check if email format is valid
        if (!isValidEmail(email)) {
            return "Please enter a valid email";
        }

        // Check if email already exists
        if (userRepository.existsByEmail(email)) {
            return "Email already exists";
        }

        // Check if NIC already exists
        if (userRepository.existsByNic(nic)) {
            return "NIC already exists";
        }

        // Convert string role to enum
        UserRole userRole;
        try {
            userRole = UserRole.valueOf(role.toUpperCase());  // Convert "admin" to ADMIN
        } catch (IllegalArgumentException e) {
            return "Invalid role. Use: ADMIN, CASHIER, or CUSTOMER";
        }

        // Create new user object
        User newUser = new User();
        newUser.setName(name);
        newUser.setPassword(passwordEncoder.encode(password));  // Encrypt password before saving
        newUser.setEmail(email);
        newUser.setNic(nic);
        newUser.setPhoneNumber(phoneNumber);
        newUser.setUserRole(userRole);

        // Save user to database
        userRepository.save(newUser);

        // Send registration email only for customers
        if (userRole == UserRole.CUSTOMER) {
            String emailResult = emailService.sendRegistrationEmail(name, email);
            if (!emailResult.equals("Registration email sent successfully")) {
                // Email failed to send but user is already registered
                return "User registered successfully but email could not be sent. Please enter a valid email.";
            }
        }

        return "User registered successfully";
    }

    // Method to find user by email (we use email for login)
    public Optional<User> findByEmail(String email) {
        return userRepository.findByEmail(email);
    }

    // Method to check if password is correct
    public boolean validatePassword(String rawPassword, String encodedPassword) {
        return passwordEncoder.matches(rawPassword, encodedPassword);  // Compare encrypted passwords
    }

    // Add this method to your UserService.java
    public String deleteUser(String email) {
        Optional<User> userOptional = findByEmail(email);

        if (userOptional.isEmpty()) {
            return "User not found";
        }

        User user = userOptional.get();

        // Prevent deletion of admin users
        if (user.getUserRole() == UserRole.ADMIN) {
            return "Cannot delete admin user";
        }

        if(user.getUserRole() == UserRole.CASHIER){
            return "cannot delete Admin or Cashier";
        }

        userRepository.delete(user);
        return "User deleted successfully";
    }
}