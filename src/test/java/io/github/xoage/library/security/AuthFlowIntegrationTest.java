package io.github.xoage.library.security;

import com.jayway.jsonpath.JsonPath;
import io.github.xoage.library.TestcontainersConfiguration;
import io.github.xoage.library.model.AppUser;
import io.github.xoage.library.model.Role;
import io.github.xoage.library.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/// Весь путь: HTTP -> безопасность -> сервис -> PostgreSQL
/// Администратора создаёт AdminInitializer из свойств ниже
@SpringBootTest(properties = {
        "DB_PASSWORD=unused",
        "app.admin.username=it_admin",
        "app.admin.password=it-admin-password"
})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AuthFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserRepository users;
    @Autowired
    private JwtEncoder jwtEncoder;

    // ---------- помощники ----------

    private static String credentials(String username, String password) {
        return """
                { "username": "%s", "password": "%s" }
                """.formatted(username, password);
    }

    private void register(String username, String password) throws Exception {
        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(credentials(username, password)))
                .andExpect(status().isCreated());
    }

    private String login(String username, String password) throws Exception {
        String body = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(credentials(username, password)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return JsonPath.read(body, "$.accessToken");
    }

    private String failedLoginDetail(String username, String password) throws Exception {
        String body = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(credentials(username, password)))
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return JsonPath.read(body, "$.detail");
    }

    private ResultActions postAuthor(String token) throws Exception {
        return mockMvc.perform(post("/authors")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{ \"name\": \"Автор из теста безопасности\" }"));
    }

    private static String base64Url(String text) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }

    // ---------- регистрация ----------

    @Test
    void register_createsUserRole_hidesPassword_andStoresBcryptHash() throws Exception {
        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(credentials("flow_user1", "password123")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("flow_user1"))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        AppUser saved = users.findByUsername("flow_user1").orElseThrow();
        assertNotEquals("password123", saved.passwordHash());
        assertTrue(saved.passwordHash().startsWith("$2"), "ожидался BCrypt-хеш");
    }

    @Test
    void register_ignoresRoleFromRequest() throws Exception {
        // попытка сделать себя админом через тело запроса
        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "username": "flow_hacker", "password": "password123", "role": "ADMIN" }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("USER"));

        assertEquals(Role.USER, users.findByUsername("flow_hacker").orElseThrow().role());
    }

    @Test
    void register_duplicateUsername_returns409() throws Exception {
        register("flow_dup", "password123");

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(credentials("flow_dup", "password123")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    // ---------- вход ----------

    @Test
    void login_failure_looksTheSame_forWrongPasswordAndUnknownUser() throws Exception {
        register("flow_same_error", "password123");

        String wrongPassword = failedLoginDetail("flow_same_error", "wrong-password");
        String unknownUser = failedLoginDetail("flow_nobody", "password123");

        // по ответу нельзя узнать, существует ли такое имя
        assertEquals(wrongPassword, unknownUser);
    }

    @Test
    void adminInitializer_createsAdminWithHashedPassword() throws Exception {
        AppUser admin = users.findByUsername("it_admin").orElseThrow();

        assertEquals(Role.ADMIN, admin.role());
        assertTrue(admin.passwordHash().startsWith("$2"));
        login("it_admin", "it-admin-password");
    }

    // ---------- права ----------

    @Test
    void user_canRead_butCannotWrite_andNothingIsDeleted() throws Exception {
        register("flow_user2", "password123");
        String token = login("flow_user2", "password123");

        mockMvc.perform(get("/books/1").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());

        postAuthor(token).andExpect(status().isForbidden());

        mockMvc.perform(delete("/books/1").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/books/1")).andExpect(status().isOk());
    }

    @Test
    void admin_canCreateAuthor() throws Exception {
        String token = login("it_admin", "it-admin-password");

        postAuthor(token)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Автор из теста безопасности"));
    }

    // ---------- атаки на токен ----------

    @Test
    void forgedRole_isRejected() throws Exception {
        register("flow_user3", "password123");
        String[] parts = login("flow_user3", "password123").split("\\.");

        // подменяем содержимое на role=ADMIN
        String payload = base64Url("{\"sub\":\"flow_user3\",\"role\":\"ADMIN\",\"exp\":4102444800}");
        String forged = parts[0] + "." + payload + "." + parts[2];

        postAuthor(forged).andExpect(status().isUnauthorized());
    }

    @Test
    void tokenWithAlgNone_isRejected() throws Exception {
        // токен без подписи с заявленным алгоритмом none
        String token = base64Url("{\"alg\":\"none\",\"typ\":\"JWT\"}") + "."
                + base64Url("{\"sub\":\"it_admin\",\"role\":\"ADMIN\",\"exp\":4102444800}") + ".";

        postAuthor(token).andExpect(status().isUnauthorized());
    }

    @Test
    void expiredToken_isRejected() throws Exception {
        // подпись настоящая, роль ADMIN, срок вышел час назад
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject("it_admin")
                .issuedAt(now.minus(Duration.ofHours(2)))
                .expiresAt(now.minus(Duration.ofHours(1)))
                .claim("role", "ADMIN")
                .build();
        String token = jwtEncoder
                .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();

        postAuthor(token).andExpect(status().isUnauthorized());
    }
}