package com.example.Billing_System.Controller;

import com.example.Billing_System.Models.User;
import com.example.Billing_System.Enum.UserRole;
import com.example.Billing_System.Services.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AuthControllerTest {

    @Mock
    private UserService userService;

    @InjectMocks
    private AuthController authController;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        mockMvc = MockMvcBuilders.standaloneSetup(authController).build();
        objectMapper = new ObjectMapper();
    }

    @Test
    void testRegister_Success() throws Exception {
        when(userService.registerUser(any(), any(), any(), any(), any(), any()))
                .thenReturn("User registered successfully");

        String json = """
            {
                "name": "Senadi",
                "password": "xoxo1111",
                "email": "senandihettiarachchi0524@gmail.com",
                "nic": "123456769V",
                "phoneNumber": "0771236967",
                "role": "ADMIN"
            }
            """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk())
                .andExpect(content().string("User registered successfully"));
    }

    @Test
    void testLogin_Success() throws Exception {
        User user = new User();
        user.setId(1L);
        user.setEmail("senandihettiarachchi0524@gmail.com");
        user.setName("Senadi");
        user.setUserRole(UserRole.ADMIN);

        when(userService.findByEmail("senandihettiarachchi0524@gmail.com")).thenReturn(Optional.of(user));
        when(userService.validatePassword(any(), any())).thenReturn(true);

        String json = """
            {
                "email": "senandihettiarachchi0524@gmail.com",
                "password": "xoxo1111"
            }
            """;

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json)
                        .session(new MockHttpSession()))
                .andExpect(status().isOk())
                .andExpect(content().string("Login successful"));
    }

    @Test
    void testProfile_LoggedIn() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", 1L);
        session.setAttribute("email", "john@example.com");
        session.setAttribute("name", "John Doe");
        session.setAttribute("role", "CUSTOMER");

        mockMvc.perform(get("/api/auth/profile")
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(1))
                .andExpect(jsonPath("$.email").value("john@example.com"));
    }
}