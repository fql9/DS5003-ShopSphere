package com.shop;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.Map;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Shared helpers for the MockMvc based integration tests. */
public final class TestSupport {

    public static final ObjectMapper JSON = new ObjectMapper().findAndRegisterModules();
    public static final String PASSWORD = "Passw0rd!test";

    private TestSupport() {
    }

    public static String uniqueEmail(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8) + "@example.test";
    }

    /** Session + CSRF cookie obtained from a successful login. */
    public record Auth(MockHttpSession session, Cookie csrf) {

        /** Applies session, CSRF cookie and X-XSRF-TOKEN header to a mutating request. */
        public MockHttpServletRequestBuilder withCsrf(MockHttpServletRequestBuilder builder) {
            return builder.session(session).cookie(csrf).header("X-XSRF-TOKEN", csrf.getValue());
        }

        /** Applies only the session (fine for GET). */
        public MockHttpServletRequestBuilder withSession(MockHttpServletRequestBuilder builder) {
            return builder.session(session);
        }
    }

    public static String json(Object body) throws Exception {
        return JSON.writeValueAsString(body);
    }

    public static JsonNode read(MvcResult result) throws Exception {
        return JSON.readTree(result.getResponse().getContentAsString());
    }

    public static void register(MockMvc mvc, String name, String email, String password) throws Exception {
        mvc.perform(post("/api/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", name, "email", email, "password", password,
                                "phone", "+91 98765 43210"))))
                .andExpect(status().isCreated());
    }

    public static Auth login(MockMvc mvc, String email, String password) throws Exception {
        MvcResult result = mvc.perform(post("/api/users/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", email, "password", password))))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        Cookie csrf = result.getResponse().getCookie("XSRF-TOKEN");
        if (session == null || csrf == null) {
            throw new AssertionError("Login did not produce a session and an XSRF-TOKEN cookie");
        }
        return new Auth(session, csrf);
    }
}
