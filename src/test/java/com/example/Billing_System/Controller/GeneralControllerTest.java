package com.example.Billing_System.Controller;

import com.example.Billing_System.Models.Category;
import com.example.Billing_System.Models.Item;
import com.example.Billing_System.Models.Bill;
import com.example.Billing_System.Services.CategoryService;
import com.example.Billing_System.Services.ItemService;
import com.example.Billing_System.Services.BillingService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class GeneralControllerTest {

    @Mock
    private CategoryService categoryService;

    @Mock
    private ItemService itemService;

    @Mock
    private BillingService billingService;

    @InjectMocks
    private GeneralController generalController;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        mockMvc = MockMvcBuilders.standaloneSetup(generalController).build();
        objectMapper = new ObjectMapper();
    }

    @Test
    void testAddCategory_Success() throws Exception {
        // Arrange - Create admin session
        MockHttpSession adminSession = new MockHttpSession();
        adminSession.setAttribute("userId", 1L);
        adminSession.setAttribute("email", "senandihettiarachchi0524@gmail.com");
        adminSession.setAttribute("name", "Senadi");
        adminSession.setAttribute("role", "ADMIN");

        Category category = new Category();
        category.setId(1L);
        category.setName("Snacks");

        when(categoryService.addCategory(any(Category.class))).thenReturn(category);

        String json = """
            {
                "name": "Snacks"
            }
            """;

        // Act & Assert
        mockMvc.perform(post("/api/general/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json)
                        .session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Snacks"));

        verify(categoryService, times(1)).addCategory(any(Category.class));
    }

    @Test
    void testGetAllItems_Success() throws Exception {
        // Arrange - Create admin session (could also be cashier)
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", 1L);
        session.setAttribute("email", "senandihettiarachchi0524@gmail.com");
        session.setAttribute("name", "Senadi");
        session.setAttribute("role", "ADMIN");

        // Create mock items
        Category snacksCategory = new Category("Snacks");
        snacksCategory.setId(1L);

        Item chips = new Item();
        chips.setId(1L);
        chips.setCode("SNK001");
        chips.setName("Potato Chips");
        chips.setPrice(new BigDecimal("150.00"));
        chips.setQuantity(50);
        chips.setCategory(snacksCategory);

        Item cookies = new Item();
        cookies.setId(2L);
        cookies.setCode("SNK002");
        cookies.setName("Chocolate Cookies");
        cookies.setPrice(new BigDecimal("200.00"));
        cookies.setQuantity(30);
        cookies.setCategory(snacksCategory);

        List<Item> mockItems = Arrays.asList(chips, cookies);

        when(itemService.getAllItems()).thenReturn(mockItems);

        // Act & Assert
        mockMvc.perform(get("/api/general/items")
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Potato Chips"))
                .andExpect(jsonPath("$[0].price").value(150.00))
                .andExpect(jsonPath("$[1].name").value("Chocolate Cookies"))
                .andExpect(jsonPath("$[1].price").value(200.00));

        verify(itemService, times(1)).getAllItems();
    }

    @Test
    void testBillExists_Success() throws Exception {
        // Arrange - Create admin session
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", 1L);
        session.setAttribute("email", "senandihettiarachchi0524@gmail.com");
        session.setAttribute("name", "Senadi");
        session.setAttribute("role", "ADMIN");

        Long billId = 123L;
        Bill mockBill = new Bill();
        mockBill.setId(billId);

        when(billingService.getBillById(billId)).thenReturn(Optional.of(mockBill));

        // Act & Assert
        mockMvc.perform(get("/api/general/bills/{billId}/exists", billId)
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exists").value(true))
                .andExpect(jsonPath("$.billId").value(123));

        verify(billingService, times(1)).getBillById(billId);
    }

    @Test
    void testGetBillsSummary_Success() throws Exception {
        // Arrange - Create admin session
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", 1L);
        session.setAttribute("email", "senandihettiarachchi0524@gmail.com");
        session.setAttribute("name", "Senadi");
        session.setAttribute("role", "ADMIN");

        // Create mock bills
        Bill bill1 = new Bill();
        bill1.setId(1L);
        bill1.setBillNumber("BILL001");
        bill1.setFinalAmount(new BigDecimal("500.00"));
        bill1.setBillDate(LocalDateTime.now());

        Bill bill2 = new Bill();
        bill2.setId(2L);
        bill2.setBillNumber("BILL002");
        bill2.setFinalAmount(new BigDecimal("750.00"));
        bill2.setBillDate(LocalDateTime.now());

        List<Bill> mockBills = Arrays.asList(bill1, bill2);

        when(billingService.getAllBills()).thenReturn(mockBills);

        // Act & Assert
        mockMvc.perform(get("/api/general/bills/summary")
                        .param("page", "0")
                        .param("size", "20")
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.bills[0].billNumber").value("BILL001"))
                .andExpect(jsonPath("$.bills[1].finalAmount").value(750.00));

        verify(billingService, times(1)).getAllBills();
    }

    @Test
    void testDeleteItem_Success() throws Exception {
        // Arrange - Create admin session
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userId", 1L);
        session.setAttribute("email", "senandihettiarachchi0524@gmail.com");
        session.setAttribute("name", "Senadi");
        session.setAttribute("role", "ADMIN");

        Long itemIdToDelete = 1L;

        // Mock the service method (void method, so no return value needed)
        doNothing().when(itemService).deleteItem(itemIdToDelete);

        // Act & Assert
        mockMvc.perform(delete("/api/general/items/{id}", itemIdToDelete)
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(content().string("Deleted"));

        verify(itemService, times(1)).deleteItem(itemIdToDelete);
    }
}