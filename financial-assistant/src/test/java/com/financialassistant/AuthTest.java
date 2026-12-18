package com.financialassistant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Login, inregistrare si drepturi: fiecare utilizator vede doar datele lui, adminul gestioneaza utilizatorii. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:authdb;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.demo-data.enabled=false",
        "ollama.url=http://localhost:1"
})
class AuthTest {
    private static final Pattern FIELD = Pattern.compile("\"(token|id)\":\"?([^\",}]+)");

    @Autowired WebApplicationContext context;
    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void withoutLoginTheApiAnswers401() throws Exception {
        mvc.perform(get("/api/accounts").param("userId", "1")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/users")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/accounts").param("userId", "1").header("Authorization", "Bearer gresit"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void registerThenLoginWithTheSamePassword() throws Exception {
        String email = UUID.randomUUID() + "@test.ro";
        register("Ana", email, "secret1").andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").exists())
                .andExpect(jsonPath("$.user.role").value("USER"));
        login(email, "gresita").andExpect(status().isUnauthorized());
        String token = field(login(email, "secret1").andExpect(status().isOk()), "token");
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.email").value(email));

        // dupa logout tokenul nu mai e valid
        mvc.perform(post("/api/auth/logout").header("Authorization", "Bearer " + token)).andExpect(status().isNoContent());
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token)).andExpect(status().isUnauthorized());
    }

    @Test
    void registerValidatesPasswordAndDuplicateEmail() throws Exception {
        String email = UUID.randomUUID() + "@test.ro";
        register("Ana", email, "123").andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.password").exists());
        register("Ana", email, "secret1").andExpect(status().isCreated());
        register("Alta Ana", email.toUpperCase(), "secret1").andExpect(status().isConflict());
    }

    @Test
    void aUserSeesOnlyHisOwnData() throws Exception {
        MvcUser ana = newUser("Ana");
        MvcUser ion = newUser("Ion");
        String anaAccount = field(as(ana, post("/api/accounts"), "{\"userId\":" + ana.id + ",\"name\":\"Card\",\"type\":\"CHECKING\",\"initialBalance\":100}").andExpect(status().isCreated()), "id");

        // Ana isi vede contul
        as(ana, get("/api/accounts/" + anaAccount), null).andExpect(status().isOk());
        as(ana, get("/api/accounts").param("userId", ana.id), null).andExpect(status().isOk());
        // Ion nu vede, nu modifica si nu sterge contul Anei
        as(ion, get("/api/accounts/" + anaAccount), null).andExpect(status().isForbidden());
        as(ion, get("/api/accounts").param("userId", ana.id), null).andExpect(status().isForbidden());
        as(ion, delete("/api/accounts/" + anaAccount), null).andExpect(status().isForbidden());
        // ...si nu poate adauga o tranzactie in contul ei sau un cont pe numele ei
        as(ion, post("/api/transactions"), "{\"accountId\":" + anaAccount + ",\"type\":\"EXPENSE\",\"amount\":5}")
                .andExpect(status().isForbidden());
        as(ion, post("/api/accounts"), "{\"userId\":" + ana.id + ",\"name\":\"X\",\"type\":\"CASH\"}")
                .andExpect(status().isForbidden());
    }

    @Test
    void onlyTheAdminManagesUsers() throws Exception {
        MvcUser ana = newUser("Ana");
        MvcUser ion = newUser("Ion");
        // un utilizator obisnuit nu vede lista si nu sterge pe nimeni
        as(ana, get("/api/users"), null).andExpect(status().isForbidden());
        as(ana, delete("/api/users/" + ion.id), null).andExpect(status().isForbidden());
        as(ana, delete("/api/users/" + ana.id), null).andExpect(status().isForbidden());
        // isi poate edita profilul, dar nu se poate face singur admin
        as(ana, put("/api/users/" + ana.id), "{\"fullName\":\"Ana M\",\"email\":\"" + ana.email + "\",\"role\":\"ADMIN\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("USER"));

        MvcUser admin = loginAs("admin@financial.local", "admin123");
        as(admin, get("/api/users"), null).andExpect(status().isOk());
        as(admin, delete("/api/users/" + ion.id), null).andExpect(status().isNoContent());
        // ultimul administrator nu se poate sterge
        as(admin, delete("/api/users/" + admin.id), null).andExpect(status().isConflict());
    }

    // ---------- utilitare ----------

    record MvcUser(String id, String email, String token) {
    }

    private MvcUser newUser(String name) throws Exception {
        String email = name.toLowerCase() + UUID.randomUUID() + "@test.ro";
        register(name, email, "secret1").andExpect(status().isCreated());
        return loginAs(email, "secret1");
    }

    private MvcUser loginAs(String email, String password) throws Exception {
        ResultActions res = login(email, password).andExpect(status().isOk());
        String body = res.andReturn().getResponse().getContentAsString();
        Matcher id = Pattern.compile("\"user\":\\{\"id\":(\\d+)").matcher(body);
        assertTrue(id.find(), body);
        return new MvcUser(id.group(1), email, field(res, "token"));
    }

    private ResultActions register(String name, String email, String password) throws Exception {
        return mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"fullName\":\"" + name + "\",\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"));
    }

    private ResultActions login(String email, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"));
    }

    private ResultActions as(MvcUser user, org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder req,
                             String json) throws Exception {
        req.header("Authorization", "Bearer " + user.token);
        if (json != null) req.contentType(MediaType.APPLICATION_JSON).content(json);
        return mvc.perform(req);
    }

    private static String field(ResultActions res, String name) throws Exception {
        String body = res.andReturn().getResponse().getContentAsString();
        Matcher m = FIELD.matcher(body);
        while (m.find()) if (m.group(1).equals(name)) return m.group(2);
        throw new AssertionError(name + " lipseste din " + body);
    }
}
