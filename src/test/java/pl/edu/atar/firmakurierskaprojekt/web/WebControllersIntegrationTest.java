package pl.edu.atar.firmakurierskaprojekt.web;

import io.camunda.client.CamundaClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import pl.edu.atar.firmakurierskaprojekt.CamundaTestStubs;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.userregistration.jpa.UserRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * @author Szymon Pawełczyk
 */
@Tag("dev")
@SpringBootTest(properties = "camunda.client.enabled=false")
@AutoConfigureMockMvc
class WebControllersIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PackageRepository packageRepository;

    @Autowired
    private UserRepository userRepository;

    @MockitoBean
    private CamundaClient camundaClient;

    @BeforeEach
    void setUp() {
        packageRepository.deleteAll();
        userRepository.findAll().stream()
                .filter(u -> !"test".equals(u.getLogin()))
                .forEach(userRepository::delete);
        CamundaTestStubs.stubCreateInstance(camundaClient, () -> 1001L);
    }

    @Test
    void shouldBlockUnauthenticatedAccessToProtectedPagesAndApi() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/rejestracja/logowanie.html"));

        mockMvc.perform(get("/home.html"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/rejestracja/logowanie.html"));

        mockMvc.perform(get("/api/doreczenie/paczki"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/doreczenie/nadaj"))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldRegisterLoginAccessSessionAndLogoutViaHttpWithCsrf() throws Exception {
        MvcResult regResult = mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("login", "webuser")
                        .param("phone", "555 666 777")
                        .param("password", "secret123")
                        .param("confirmPassword", "secret123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/home.html"))
                .andReturn();

        assertThat(userRepository.existsByLogin("webuser")).isTrue();
        MockHttpSession session = (MockHttpSession) regResult.getRequest().getSession(false);
        assertThat(session).isNotNull();

        mockMvc.perform(get("/api/doreczenie/paczki").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.login").value("webuser"));

        mockMvc.perform(post("/logout").session(session).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/rejestracja/logowanie.html"));

        mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("login", "webuser")
                        .param("password", "secret123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/home.html"));

        mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("login", "webuser")
                        .param("password", "wrongpass"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/rejestracja/logowanie.html?error=*"));
    }

    @Test
    void shouldDispatchAuthenticatedPackagePreventIdorAndValidateInputs() throws Exception {
        // Niepoprawna waga nie zapisuje paczki i przekierowuje z błędem
        mockMvc.perform(post("/doreczenie/nadaj")
                        .with(user("nadawca1"))
                        .with(csrf())
                        .param("recipientName", "Test User")
                        .param("recipientPhone", "123456789")
                        .param("deliveryType", "HOME")
                        .param("street", "Rynek 1")
                        .param("postalCode", "31-000")
                        .param("city", "Kraków")
                        .param("packageSize", "M")
                        .param("weight", "-5.0"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/doreczenie/nadaj-paczke.html?error=*"));
        assertThat(packageRepository.count()).isZero();

        // Poprawne nadanie z numerem +48 i myślnikami (normalizacja dopasuje do użytkownika 'test' z tel. 123456789)
        mockMvc.perform(post("/doreczenie/nadaj")
                        .with(user("nadawca1"))
                        .with(csrf())
                        .param("recipientName", "Test User")
                        .param("recipientPhone", "+48 123-456-789")
                        .param("deliveryType", "HOME")
                        .param("street", "Rynek 1")
                        .param("postalCode", "31-000")
                        .param("city", "Kraków")
                        .param("packageSize", "MEDIUM")
                        .param("weight", "3.0"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/home.html"));

        // Nawet jeśli ktoś przekaże ?login=test w URL, API zwraca wyłącznie dane zalogowanego 'nadawca1' (brak IDOR)
        mockMvc.perform(get("/api/doreczenie/paczki").param("login", "test").with(user("nadawca1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.login").value("nadawca1"))
                .andExpect(jsonPath("$.sent.length()").value(1))
                .andExpect(jsonPath("$.sent[0].status").value("Zarejestrowana"))
                .andExpect(jsonPath("$.expected.length()").value(0));

        // Zalogowany 'test' widzi paczkę na liście oczekujących dzięki normalizacji telefonu
        mockMvc.perform(get("/api/doreczenie/paczki").with(user("test")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.login").value("test"))
                .andExpect(jsonPath("$.sent.length()").value(0))
                .andExpect(jsonPath("$.expected.length()").value(1))
                .andExpect(jsonPath("$.expected[0].recipientName").value("Test User"));
    }
}
