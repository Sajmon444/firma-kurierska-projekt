package pl.edu.atar.firmakurierskaprojekt.web;

import io.camunda.client.CamundaClient;
import io.camunda.client.api.CamundaFuture;
import io.camunda.client.api.command.CreateProcessInstanceCommandStep1;
import io.camunda.client.api.response.ProcessInstanceEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.userregistration.jpa.UserRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
    @SuppressWarnings("unchecked")
    void setUp() {
        packageRepository.deleteAll();

        var step1 = mock(CreateProcessInstanceCommandStep1.class);
        var step2 = mock(CreateProcessInstanceCommandStep1.CreateProcessInstanceCommandStep2.class);
        var step3 = mock(CreateProcessInstanceCommandStep1.CreateProcessInstanceCommandStep3.class);
        var future = mock(CamundaFuture.class);
        var event = mock(ProcessInstanceEvent.class);

        when(camundaClient.newCreateInstanceCommand()).thenReturn(step1);
        when(step1.bpmnProcessId(anyString())).thenReturn(step2);
        when(step2.latestVersion()).thenReturn(step3);
        when(step3.variables(anyMap())).thenReturn(step3);
        when(step3.send()).thenReturn(future);
        when(future.join()).thenReturn(event);
        when(event.getProcessInstanceKey()).thenReturn(1001L);
    }

    @Test
    void rootShouldRedirectToLoginPage() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/rejestracja/logowanie.html"));
    }

    @Test
    void shouldRegisterAndLoginUserViaHttp() throws Exception {
        mockMvc.perform(post("/register")
                        .param("login", "webuser")
                        .param("phone", "555666777")
                        .param("password", "secret123")
                        .param("confirmPassword", "secret123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/home.html?login=webuser"));

        assertThat(userRepository.existsByLogin("webuser")).isTrue();

        mockMvc.perform(post("/login")
                        .param("login", "webuser")
                        .param("password", "secret123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/home.html?login=webuser"));

        mockMvc.perform(post("/login")
                        .param("login", "webuser")
                        .param("password", "wrongpass"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/rejestracja/logowanie.html?error=*"));
    }

    @Test
    void shouldDispatchPackageAndReturnSentAndExpectedLists() throws Exception {
        mockMvc.perform(post("/doreczenie/nadaj")
                        .param("senderLogin", "nadawca1")
                        .param("recipientName", "Test User")
                        .param("recipientPhone", "123456789")
                        .param("deliveryType", "HOME")
                        .param("street", "Rynek 1")
                        .param("postalCode", "31-000")
                        .param("city", "Kraków")
                        .param("packageSize", "M")
                        .param("weight", "3.0"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/home.html?login=nadawca1"));

        mockMvc.perform(get("/api/doreczenie/paczki").param("login", "nadawca1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sent.length()").value(1))
                .andExpect(jsonPath("$.sent[0].status").value("Zarejestrowana"))
                .andExpect(jsonPath("$.expected.length()").value(0));

        // Użytkownik 'test' z DevDataInitializer ma telefon 123456789
        mockMvc.perform(get("/api/doreczenie/paczki").param("login", "test"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sent.length()").value(0))
                .andExpect(jsonPath("$.expected.length()").value(1))
                .andExpect(jsonPath("$.expected[0].recipientName").value("Test User"));
    }
}
