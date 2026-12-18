package com.financialassistant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import com.financialassistant.auth.AuthDtos.LoginRequest;
import com.financialassistant.auth.AuthService;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.YearMonth;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Teste prin HTTP (MockMvc) pentru erorile gasite la testarea manuala a API-ului:
 * date prea lungi / prea mari, luni invalide, consistenta categoriilor si cautarea cu % in text.
 * Inainte de reparatii, primele trei cazuri intorceau 500 (Internal Server Error).
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:apidb;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.demo-data.enabled=false",
        "ollama.url=http://localhost:1"
})
class ApiValidationTest {
    private static final Pattern ID = Pattern.compile("\"id\":(\\d+)");

    @Autowired WebApplicationContext context;
    @Autowired AuthService authService;
    /** toate cererile din test se fac ca administrator (contul creat de AuthBootstrap) */
    MockMvc mvc;

    long userId;
    long accountId;

    @BeforeEach
    void setUp() throws Exception {
        String token = authService.login(new LoginRequest("admin@financial.local", "admin123")).token();
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .defaultRequest(get("/").header("Authorization", "Bearer " + token))
                .build();
        userId = create("/api/users", "{\"fullName\":\"Api Test\",\"email\":\"" + UUID.randomUUID() + "@test.ro\"}");
        accountId = create("/api/accounts", "{\"userId\":" + userId + ",\"name\":\"Curent\",\"type\":\"CHECKING\",\"initialBalance\":1000}");
    }

    @Test
    void textTooLongIsRejectedWith400() throws Exception {
        String longName = "a".repeat(300);
        post("/api/users", "{\"fullName\":\"" + longName + "\",\"email\":\"x" + UUID.randomUUID() + "@t.ro\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.fullName").exists());
        post("/api/transactions", "{\"accountId\":" + accountId + ",\"type\":\"EXPENSE\",\"amount\":1,\"description\":\"" + longName + "\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.description").exists());
        post("/api/notifications", "{\"userId\":" + userId + ",\"title\":\"" + longName + "\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void amountTooLargeForTheDatabaseIsRejected() throws Exception {
        post("/api/transactions", "{\"accountId\":" + accountId + ",\"type\":\"INCOME\",\"amount\":1e14}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.amount").value("suma este prea mare"));
        post("/api/accounts", "{\"userId\":" + userId + ",\"name\":\"X\",\"type\":\"CASH\",\"initialBalance\":1e16}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void invalidMonthIsA400NotA500() throws Exception {
        mvc.perform(get("/api/reports/monthly").param("userId", "" + userId).param("year", "2026").param("month", "13"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/budgets/status").param("userId", "" + userId).param("year", "2026").param("month", "0"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void categoryUsedByABudgetCannotBecomeIncome() throws Exception {
        long categoryId = create("/api/categories", "{\"userId\":" + userId + ",\"name\":\"Abonamente\",\"type\":\"EXPENSE\"}");
        YearMonth now = YearMonth.now();
        create("/api/budgets", "{\"userId\":" + userId + ",\"categoryId\":" + categoryId + ",\"limitAmount\":30,\"year\":"
                + now.getYear() + ",\"month\":" + now.getMonthValue() + "}");

        mvc.perform(put("/api/categories/" + categoryId).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":" + userId + ",\"name\":\"Abonamente\",\"type\":\"INCOME\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void searchTreatsPercentAsPlainText() throws Exception {
        post("/api/transactions", "{\"accountId\":" + accountId + ",\"type\":\"EXPENSE\",\"amount\":5,\"description\":\"Lidl\"}")
                .andExpect(status().isCreated());
        post("/api/transactions", "{\"accountId\":" + accountId + ",\"type\":\"EXPENSE\",\"amount\":5,\"description\":\"reducere 50% la Kaufland\"}")
                .andExpect(status().isCreated());

        mvc.perform(get("/api/transactions").param("userId", "" + userId).param("q", "%"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].description").value("reducere 50% la Kaufland"));
    }

    @Test
    void accountCanBeDeletedOnlyWithZeroBalance_andItsHistoryStays() throws Exception {
        // contul are 1000 RON -> nu se poate sterge
        mvc.perform(delete("/api/accounts/" + accountId)).andExpect(status().isConflict());

        // un cont folosit, dar adus la 0, se poate sterge
        long wallet = create("/api/accounts", "{\"userId\":" + userId + ",\"name\":\"Portofel\",\"type\":\"CASH\",\"initialBalance\":0}");
        post("/api/transactions", "{\"accountId\":" + wallet + ",\"type\":\"INCOME\",\"amount\":50,\"description\":\"bani de buzunar\"}")
                .andExpect(status().isCreated());
        long expense = create("/api/transactions", "{\"accountId\":" + wallet + ",\"type\":\"EXPENSE\",\"amount\":50,\"description\":\"pizza\"}");
        mvc.perform(delete("/api/accounts/" + wallet)).andExpect(status().isNoContent());

        // dispare din lista de conturi si nu mai poate primi tranzactii noi
        mvc.perform(get("/api/accounts").param("userId", "" + userId))
                .andExpect(jsonPath("$.length()").value(1));
        post("/api/transactions", "{\"accountId\":" + wallet + ",\"type\":\"INCOME\",\"amount\":1}")
                .andExpect(status().isNotFound());

        // istoricul ramane vizibil, dar nu mai poate fi modificat
        mvc.perform(get("/api/transactions").param("userId", "" + userId).param("accountId", "" + wallet))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].accountName").value("Portofel"));
        mvc.perform(delete("/api/transactions/" + expense)).andExpect(status().isBadRequest());
    }

    @Test
    void unknownUserGives404EverywhereItIsUsed() throws Exception {
        mvc.perform(get("/api/notifications/unread-count").param("userId", "999999"))
                .andExpect(status().isNotFound());
        post("/api/ai/categorize", "{\"userId\":999999,\"description\":\"pat\"}")
                .andExpect(status().isNotFound());
    }

    private org.springframework.test.web.servlet.ResultActions post(String url, String json) throws Exception {
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(url)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private long create(String url, String json) throws Exception {
        MvcResult result = post(url, json).andExpect(status().isCreated()).andReturn();
        Matcher m = ID.matcher(result.getResponse().getContentAsString());
        if (!m.find()) throw new IllegalStateException("Raspuns fara id: " + result.getResponse().getContentAsString());
        return Long.parseLong(m.group(1));
    }
}
