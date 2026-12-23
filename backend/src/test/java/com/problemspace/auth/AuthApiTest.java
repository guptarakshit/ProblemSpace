package com.problemspace.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.problemspace.TestcontainersConfiguration;
import com.problemspace.user.Role;
import com.problemspace.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AuthApiTest {

    private static final String PASSWORD = "correct horse battery";

    @Autowired
    MockMvc mvc;

    @Autowired
    UserRepository users;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void removeUsers() {
        users.deleteAll();
    }

    @Test
    void signsUpAnOrdinaryUserAndStoresOnlyAHash() throws Exception {
        signUp("asha@example.com", "asha", PASSWORD)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("asha"))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        assertThat(users.findByEmail("asha@example.com").orElseThrow().getPasswordHash())
                .startsWith("$2")
                .doesNotContain(PASSWORD);
    }

    @Test
    void ignoresARoleSentWithTheSignup() throws Exception {
        mvc.perform(post("/api/auth/signup").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"email": "asha@example.com", "username": "asha", "password": "long enough", "role": "MODERATOR"}
                        """))
                .andExpect(status().isCreated());

        assertThat(users.findByEmail("asha@example.com").orElseThrow().getRole()).isEqualTo(Role.USER);
    }

    @Test
    void refusesATakenEmailOrUsernameWhateverTheCase() throws Exception {
        signUp("asha@example.com", "asha", PASSWORD);

        signUp("Asha@Example.com", "someone_else", PASSWORD)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errors.email").value("already has an account"));
        signUp("other@example.com", "ASHA", PASSWORD)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errors.username").value("is already taken"));
    }

    @Test
    void namesEachInvalidField() throws Exception {
        signUp("not an email", "a!", "short")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.username").exists())
                .andExpect(jsonPath("$.errors.password").exists());
    }

    @Test
    void refusesAPasswordLongerThanBcryptCanRead() throws Exception {
        // 40 characters, but 80 bytes.
        signUp("asha@example.com", "asha", "é".repeat(40))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.password").value("is too long"));
    }

    @Test
    void remembersTheUserUntilTheyLogOut() throws Exception {
        signUp("asha@example.com", "asha", PASSWORD);
        var session = logIn("ASHA@example.com");

        mvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("asha"))
                .andExpect(jsonPath("$.role").value("USER"));

        mvc.perform(post("/api/auth/logout").session(session).with(csrf())).andExpect(status().isNoContent());
        assertThat(session.isInvalid()).isTrue();
    }

    @Test
    void refusesAWrongPasswordAnUnknownEmailAndADisabledAccountAlike() throws Exception {
        signUp("asha@example.com", "asha", PASSWORD);

        tryLogIn("asha@example.com", "wrong password").andExpect(status().isUnauthorized());
        tryLogIn("nobody@example.com", PASSWORD).andExpect(status().isUnauthorized());

        jdbc.update("UPDATE users SET disabled_at = now()");
        tryLogIn("asha@example.com", PASSWORD).andExpect(status().isUnauthorized());
    }

    @Test
    void refusesAPostWithoutACsrfToken() throws Exception {
        mvc.perform(post("/api/auth/login").param("email", "asha@example.com").param("password", PASSWORD))
                .andExpect(status().isForbidden());
    }

    @Test
    void needsALoginForAnythingNotListedAsPublic() throws Exception {
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/not-listed")).andExpect(status().isUnauthorized());
    }

    /** No moderation endpoint exists yet, so 404 means the moderator got past the security filters. */
    @Test
    void letsOnlyModeratorsReachModeration() throws Exception {
        mvc.perform(get("/api/moderation/anything")).andExpect(status().isUnauthorized());

        signUp("asha@example.com", "asha", PASSWORD);
        mvc.perform(get("/api/moderation/anything").session(logIn("asha@example.com")))
                .andExpect(status().isForbidden());

        jdbc.update("UPDATE users SET role = 'MODERATOR'");
        mvc.perform(get("/api/moderation/anything").session(logIn("asha@example.com")))
                .andExpect(status().isNotFound());
    }

    private ResultActions signUp(String email, String username, String password) throws Exception {
        return mvc.perform(post("/api/auth/signup").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("""
                {"email": "%s", "username": "%s", "password": "%s"}
                """.formatted(email, username, password)));
    }

    private ResultActions tryLogIn(String email, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").with(csrf()).param("email", email).param("password", password));
    }

    private MockHttpSession logIn(String email) throws Exception {
        var result = tryLogIn(email, PASSWORD).andExpect(status().isNoContent()).andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }
}
