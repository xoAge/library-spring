package io.github.xoage.library.security;

import io.github.xoage.library.repository.AuthorRepository;
import io.github.xoage.library.repository.BookRepository;
import io.github.xoage.library.service.AuthService;
import io.github.xoage.library.service.LibraryService;
import io.github.xoage.library.web.AuthController;
import io.github.xoage.library.web.AuthorController;
import io.github.xoage.library.web.BookController;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/// Матрица доступа: кто (аноним, USER, ADMIN) что может. Контроллеры здесь на моках,
/// проверяется только слой безопасности.
@WebMvcTest({BookController.class, AuthorController.class, AuthController.class})
@Import(SecurityConfig.class)
class SecurityRulesTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BookRepository bookRepository;
    @MockitoBean
    private AuthorRepository authorRepository;
    @MockitoBean
    private LibraryService service;
    @MockitoBean
    private AuthService authService;
    @MockitoBean
    private JwtService jwtService;
    @MockitoBean
    private JwtDecoder jwtDecoder;

    @BeforeEach
    void setUp() {
        when(bookRepository.findAll(any(Pageable.class))).thenReturn(Page.empty());
        when(jwtDecoder.decode("abc")).thenThrow(new BadJwtException("плохой токен"));
    }

    private static RequestPostProcessor user() {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"));
    }

    private static RequestPostProcessor admin() {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    // ---------- аноним ----------

    @ParameterizedTest(name = "аноним: {0} {1} -> 401")
    @CsvSource({"POST,/books", "PATCH,/books/1", "PUT,/books/1", "DELETE,/books/1", "POST,/authors"})
    void anonymous_cannotWrite(String method, String path) throws Exception {
        mockMvc.perform(request(HttpMethod.valueOf(method), path))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(jsonPath("$.status").value(401));
    }

    @ParameterizedTest(name = "аноним: GET {0} -> 200")
    @ValueSource(strings = {"/books", "/authors", "/authors/stats"})
    void anonymous_canRead(String path) throws Exception {
        mockMvc.perform(get(path))
                .andExpect(status().isOk());
    }

    @Test
    void unknownPath_isClosedByDefault() throws Exception {
        // правило anyRequest().authenticated(): всё, что не открыто явно, закрыто
        mockMvc.perform(get("/unknown"))
                .andExpect(status().isUnauthorized());
    }

    @ParameterizedTest(name = "аноним: POST {0} с пустым телом -> 400, не 401")
    @ValueSource(strings = {"/auth/login", "/auth/register"})
    void authEndpoints_areOpen(String path) throws Exception {
        // 400 вместо 401 значит: запрос дошёл до валидации, безопасность его пропустила
        mockMvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    // ---------- USER ----------

    @ParameterizedTest(name = "USER: {0} {1} -> 403")
    @CsvSource({"POST,/books", "PATCH,/books/1", "PUT,/books/1", "DELETE,/books/1", "POST,/authors"})
    void user_cannotWrite(String method, String path) throws Exception {
        mockMvc.perform(request(HttpMethod.valueOf(method), path).with(user()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void user_canRead() throws Exception {
        mockMvc.perform(get("/books").with(user()))
                .andExpect(status().isOk());
    }

    // ---------- ADMIN ----------

    @Test
    void admin_canDelete() throws Exception {
        mockMvc.perform(delete("/books/1").with(admin()))
                .andExpect(status().isNoContent());

        verify(service).deleteBook(1);
    }

    // ---------- плохой токен ----------

    @Test
    void invalidToken_isRejected_onProtectedEndpoint() throws Exception {
        mockMvc.perform(post("/authors").header(HttpHeaders.AUTHORIZATION, "Bearer abc"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void invalidToken_isRejected_evenOnPublicEndpoint() throws Exception {
        // Spring проверяет токен всякий раз, когда он прислан, даже там, где вход не нужен
        mockMvc.perform(get("/books").header(HttpHeaders.AUTHORIZATION, "Bearer abc"))
                .andExpect(status().isUnauthorized());
    }
}
