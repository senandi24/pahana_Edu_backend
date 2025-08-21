package com.example.Billing_System.Controller;

import com.example.Billing_System.Models.User;
import com.example.Billing_System.Services.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.bind.annotation.*;
import jakarta.servlet.http.HttpSession;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;

@RestController  // Tells Spring this handles HTTP requests and returns JSON
@RequestMapping("/api/auth")  // All URLs in this controller start with /api/auth
public class AuthController {

    @Autowired  // Spring provides the UserService
    private UserService userService;

    // Handle POST requests to /api/auth/register
    @PostMapping("/register")
    public ResponseEntity<String> register(@RequestBody Map<String, String> request) {

        // Get data from request body
        String name = request.get("name");
        String password = request.get("password");
        String email = request.get("email");
        String nic = request.get("nic");
        String phoneNumber = request.get("phoneNumber");
        String role = request.get("role");  // Should be "ADMIN", "CASHIER", or "CUSTOMER"

        // Try to register the user
        String result = userService.registerUser(name, password, email, nic, phoneNumber, role);

        if (result.equals("User registered successfully")) {
            return ResponseEntity.ok(result);  // Return success message
        } else {
            return ResponseEntity.badRequest().body(result);  // Return error message
        }
    }

    // Handle POST requests to /api/auth/login
    @PostMapping("/login")
    public ResponseEntity<String> login(@RequestBody Map<String, String> request, HttpSession session) {

        // Get login data from request (using email as username)
        String email = request.get("email");
        String password = request.get("password");

        // Find user in database by email
        Optional<User> userOptional = userService.findByEmail(email);

        if (userOptional.isPresent()) {  // If user exists
            User user = userOptional.get();

            // Check if password is correct
            if (userService.validatePassword(password, user.getPassword())) {
                // Login successful - create session
                session.setAttribute("userId", user.getId());  // Store user ID in session
                session.setAttribute("email", user.getEmail());  // Store email in session
                session.setAttribute("name", user.getName());  // Store name in session
                session.setAttribute("role", user.getUserRole().toString());  // Store role in session

                // Set Spring Security context for role-based access
                UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(
                        user.getEmail(),
                        null,
                        Collections.singletonList(new SimpleGrantedAuthority(user.getUserRole().toString()))
                );
                SecurityContextHolder.getContext().setAuthentication(authToken);

                return ResponseEntity.ok("Login successful");
            }
        }

        // Login failed
        return ResponseEntity.badRequest().body("Invalid email or password");
    }

    // Handle POST requests to /api/auth/logout
    @PostMapping("/logout")
    public ResponseEntity<String> logout(HttpSession session) {
        session.invalidate();  // Destroy session and remove from database
        SecurityContextHolder.clearContext();  // Clear security context
        return ResponseEntity.ok("Logged out successfully");
    }

    // Handle GET requests to /api/auth/profile (requires login)
    @GetMapping("/profile")
    public ResponseEntity<Map<String, Object>> getProfile(HttpSession session) {

        // Check if user is logged in by looking for userId in session
        Long userId = (Long) session.getAttribute("userId");
        String email = (String) session.getAttribute("email");
        String name = (String) session.getAttribute("name");
        String role = (String) session.getAttribute("role");

        if (userId != null) {  // User is logged in
            return ResponseEntity.ok(Map.of(
                    "userId", userId,
                    "email", email,
                    "name", name,
                    "role", role,
                    "message", "You are logged in!"
            ));
        } else {  // User is not logged in
            return ResponseEntity.status(401).body(Map.of("error", "Not logged in"));
        }
    }
}