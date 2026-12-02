package com.shop;

import com.shop.TestSupport.Auth;
import com.shop.enums.UserRole;
import com.shop.model.User;
import com.shop.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

import static com.shop.TestSupport.PASSWORD;
import static com.shop.TestSupport.json;
import static com.shop.TestSupport.login;
import static com.shop.TestSupport.register;
import static com.shop.TestSupport.uniqueEmail;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SecurityIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    UserRepository users;

    @Test
    void anonymousCannotReadProtectedResources() throws Exception {
        mvc.perform(get("/api/cart")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mvc.perform(get("/api/orders")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/users/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/users")).andExpect(status().isUnauthorized());
    }

    @Test
    void catalogueIsPublic() throws Exception {
        mvc.perform(get("/api/products")).andExpect(status().isOk());
        mvc.perform(get("/api/products").param("category", "electronics").param("q", "earbuds"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].category").value("Electronics"));
    }

    @Test
    void registerThenLoginWorksAndDuplicateEmailIsRejected() throws Exception {
        String email = uniqueEmail("sec");
        register(mvc, "Sec Tester", email, PASSWORD);

        mvc.perform(post("/api/users/register").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", "Dup", "email", email, "password", PASSWORD))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_TAKEN"));

        mvc.perform(post("/api/users/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", email, "password", "wrong-password"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));

        Auth auth = login(mvc, email, PASSWORD);
        mvc.perform(auth.withSession(get("/api/users/me")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void mutatingRequestsAfterLoginRequireCsrfToken() throws Exception {
        String email = uniqueEmail("csrf");
        register(mvc, "Csrf Tester", email, PASSWORD);
        Auth auth = login(mvc, email, PASSWORD);
        String body = json(Map.of("productId", 1, "quantity", 1));

        // Session alone is not enough for POST.
        mvc.perform(post("/api/cart").session(auth.session())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_INVALID"));

        // Cookie without matching header is also rejected.
        mvc.perform(post("/api/cart").session(auth.session()).cookie(auth.csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());

        // Cookie + header succeeds.
        mvc.perform(auth.withCsrf(post("/api/cart"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.productId").value(1));
    }

    @Test
    void roleChangesAndBlockedStatusTakeEffectForAnExistingSession() throws Exception {
        String email = uniqueEmail("role");
        register(mvc, "Role Tester", email, PASSWORD);
        Auth auth = login(mvc, email, PASSWORD);
        mvc.perform(auth.withSession(get("/api/admin/users")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        User user = users.findByEmail(email).orElseThrow();
        user.setRole(UserRole.ADMIN);
        users.saveAndFlush(user);
        mvc.perform(auth.withSession(get("/api/admin/users")))
                .andExpect(status().isOk());

        user.setStatus(User.STATUS_BLOCKED);
        users.saveAndFlush(user);
        mvc.perform(auth.withSession(get("/api/users/me")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_BLOCKED"));
    }

    @Test
    void logoutEndsTheSession() throws Exception {
        String email = uniqueEmail("logout");
        register(mvc, "Logout Tester", email, PASSWORD);
        Auth auth = login(mvc, email, PASSWORD);
        mvc.perform(auth.withCsrf(post("/api/users/logout"))).andExpect(status().isNoContent());
        mvc.perform(auth.withSession(get("/api/users/me"))).andExpect(status().isUnauthorized());
    }
}
