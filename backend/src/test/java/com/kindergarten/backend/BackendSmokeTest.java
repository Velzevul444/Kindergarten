package com.kindergarten.backend;

import com.kindergarten.backend.domain.EnrollmentStatus;
import com.kindergarten.backend.domain.StudyGroup;
import com.kindergarten.backend.dto.EnrollmentRequest;
import com.kindergarten.backend.repository.StudyGroupRepository;
import com.kindergarten.backend.repository.UserAccountRepository;
import com.kindergarten.backend.domain.Role;
import com.kindergarten.backend.service.EnrollmentService;
import com.kindergarten.backend.service.AuthService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:kindergarten;DB_CLOSE_DELAY=-1;MODE=PostgreSQL;INIT=CREATE SCHEMA IF NOT EXISTS kindergarten_backend",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "app.jwt.secret-base64=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWYwMTIzNDU2Nzg5YWJjZGVm",
        "app.jwt.issuer=test",
        "app.bootstrap.email=admin@example.org",
        "app.bootstrap.name=Test Admin",
        "app.bootstrap.password=TestAdmin123!"
})
@Transactional
class BackendSmokeTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private EnrollmentService enrollmentService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private AuthService authService;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @MockitoBean
    private com.kindergarten.backend.service.EmailVerificationService emailVerificationService;

    @Autowired
    private StudyGroupRepository studyGroupRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private UUID defaultGroupId;

    @BeforeEach
    void createDefaultGroup() {
        defaultGroupId = studyGroupRepository.save(new StudyGroup("Не распределена")).getId();
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS public.parents (
                    id INTEGER PRIMARY KEY, name VARCHAR(100) NOT NULL,
                    email VARCHAR(150) NOT NULL UNIQUE, phone VARCHAR(30) NOT NULL UNIQUE)
                """);
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS public.enrollments (
                    id INTEGER PRIMARY KEY, child_name VARCHAR(100) NOT NULL, parent_id INTEGER NOT NULL,
                    created_at DATE NOT NULL, status VARCHAR(30) NOT NULL,
                    CONSTRAINT fk_test_parent FOREIGN KEY (parent_id) REFERENCES public.parents(id))
                """);
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS public.enrollment_payments (
                    id UUID PRIMARY KEY, enrollment_id INTEGER NOT NULL UNIQUE,
                    provider_payment_id VARCHAR(100) UNIQUE, idempotence_key VARCHAR(36) NOT NULL UNIQUE,
                    amount NUMERIC(12, 2) NOT NULL, status VARCHAR(30) NOT NULL, confirmation_url TEXT,
                    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    CONSTRAINT fk_test_payment_enrollment FOREIGN KEY (enrollment_id)
                        REFERENCES public.enrollments(id))
                """);
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS public.demo_enrollment_payments (
                    id UUID PRIMARY KEY, enrollment_id INTEGER NOT NULL UNIQUE,
                    amount NUMERIC(12, 2) NOT NULL, status VARCHAR(30) NOT NULL,
                    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    CONSTRAINT fk_test_demo_payment_enrollment FOREIGN KEY (enrollment_id)
                        REFERENCES public.enrollments(id))
                """);
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS public.app_users (
                    id INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                    email VARCHAR(254) NOT NULL UNIQUE, password VARCHAR(255) NOT NULL,
                    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP)
                """);
        jdbcTemplate.update("DELETE FROM public.enrollment_payments");
        jdbcTemplate.update("DELETE FROM public.demo_enrollment_payments");
        jdbcTemplate.update("DELETE FROM public.enrollments");
        jdbcTemplate.update("DELETE FROM public.parents");
        jdbcTemplate.update("""
                INSERT INTO public.parents (id, name, email, phone) VALUES
                (1, 'Ivan', 'ivan@i', '88005353535'), (2, 'Anna', 'anna@i', '88005353536'),
                (3, 'Petr', 'petr@i', '88005353537'), (4, 'Maria', 'maria@i', '88005353538'),
                (5, 'Olga', 'olga@i', '88005353539')
                """);
        jdbcTemplate.update("""
                INSERT INTO public.enrollments (id, child_name, parent_id, created_at, status) VALUES
                (1, 'Masha', 1, CURRENT_DATE, 'New'), (2, 'Sasha', 2, CURRENT_DATE - 1, 'Review'),
                (3, 'Dima', 3, CURRENT_DATE - 2, 'Approved'), (4, 'Lena', 4, CURRENT_DATE - 3, 'Rejected'),
                (5, 'Nikita', 5, CURRENT_DATE - 4, 'Enrolled'), (6, 'Katya', 1, CURRENT_DATE - 5, 'New'),
                (7, 'Misha', 2, CURRENT_DATE - 6, 'Review'), (8, 'Sofia', 3, CURRENT_DATE - 7, 'Approved'),
                (9, 'Artem', 4, CURRENT_DATE - 8, 'New'), (10, 'Nina', 5, CURRENT_DATE - 9, 'Cancelled')
                """);
    }

    @Test
    void applicationContextAndHealthEndpointStart() throws Exception {
        mockMvc.perform(get("/actuator/health").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void webDashboardIsPublicAndLoginRejectsBadCredentials() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl("index.html"));
        mockMvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@example.org\",\"password\":\"wrong-password\",\"type\":\"NATIVE\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void emailCodeRegistrationCreatesEditorAndSignsUserIn() throws Exception {
        mockMvc.perform(post("/api/auth/registration-code")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"new-user@example.org\"}"))
                .andExpect(status().isAccepted());
        verify(emailVerificationService).requestCode("new-user@example.org");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"new-user@example.org","name":"New User",
                                 "password":"StrongPass123","code":"123456"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("new-user@example.org"))
                .andExpect(jsonPath("$.role").value("EDITOR"))
                .andExpect(jsonPath("$.accessToken").isNotEmpty());
        verify(emailVerificationService).verifyCode("new-user@example.org", "123456");

        var user = userAccountRepository.findByEmailIgnoreCase("new-user@example.org").orElseThrow();
        assertThat(user.getRoles()).containsExactly(Role.EDITOR);
        assertThat(user.getPasswordHash()).isNotEqualTo("StrongPass123");
    }

    @Test
    void fxmlWorkspaceStartsWithSeedRowsAndSupportsCrudAndFiltering() throws Exception {
        var auth = authService.register("workspace@example.org", "Workspace User", "StrongPass123", "123456");
        String bearer = "Bearer " + auth.accessToken();

        mockMvc.perform(get("/api/workspace/parents").header("Authorization", bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(5));
        mockMvc.perform(get("/api/workspace/enrollments").param("status", "Review")
                        .header("Authorization", bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
        mockMvc.perform(post("/api/workspace/parents").header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"New Parent","email":"parent@example.org","phone":"88005353540"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(6));
    }

    @Test
    void forecastEndpointReportsInsufficientHistoryInsteadOfInventingPredictions() throws Exception {
        var auth = authService.register("forecast@example.org", "Forecast User", "StrongPass123", "123456");

        mockMvc.perform(get("/api/workspace/analytics")
                        .header("Authorization", "Bearer " + auth.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("insufficient"))
                .andExpect(jsonPath("$.canTrain").value(false))
                .andExpect(jsonPath("$.requiredMonths").value(36))
                .andExpect(jsonPath("$.requiredRecords").value(30))
                .andExpect(jsonPath("$.result").doesNotExist());
    }

    @Test
    void paymentEndpointExplainsWhenBybitCredentialsAreMissing() throws Exception {
        var auth = authService.register("payment@example.org", "Payment User", "StrongPass123", "123456");

        mockMvc.perform(post("/api/workspace/enrollments/1/payment")
                        .header("Authorization", "Bearer " + auth.accessToken()))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value(
                        "Настройте BYBIT_PAY_API_KEY и BYBIT_PAY_SECRET_KEY на сервере"));
    }

    @Test
    void androidPaymentEndpointDoesNotCreateAnInvoiceInPreviewMode() throws Exception {
        var auth = authService.register("android-payment@example.org", "Android Payment",
                "StrongPass123", "123456");

        mockMvc.perform(post("/api/items/{id}/payment", UUID.randomUUID())
                        .header("Authorization", "Bearer " + auth.accessToken()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        "Реальные платежи отключены: сервер работает в режиме предпросмотра."));
    }

    @Test
    void editorCanCreateAndRenameGroups() throws Exception {
        var auth = authService.register("group-editor@example.org", "Group Editor",
                "StrongPass123", "123456");
        var created = mockMvc.perform(post("/api/references")
                        .header("Authorization", "Bearer " + auth.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Моя группа\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Моя группа"))
                .andReturn();
        String groupId = objectMapper.readTree(created.getResponse().getContentAsString())
                .path("id").asText();

        mockMvc.perform(put("/api/references/{id}", groupId)
                        .header("Authorization", "Bearer " + auth.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Старшая группа\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Старшая группа"));
    }

    @Test
    void bybitWebhookRejectsUnsignedOrForgedPaymentWithoutJwt() throws Exception {
        mockMvc.perform(post("/api/payments/bybit/webhook")
                        .header("timestamp", Long.toString(java.time.Instant.now().getEpochSecond()))
                        .header("signature", "invalid")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"PAY_SUCCESS\",\"merchantTradeNo\":\"fake\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Недействительная подпись Bybit Pay"));
    }

    @Test
    void demoSuccessEndpointIsUnavailable() throws Exception {
        var auth = authService.register("demo-block@example.org", "User", "StrongPass123", "123456");
        mockMvc.perform(post("/api/workspace/payments/{id}/demo/succeed", UUID.randomUUID())
                .header("Authorization", "Bearer " + auth.accessToken()))
                .andExpect(status().isNotFound());
    }

    @Test
    void priorityIsCalculatedAndPersisted() {
        var saved = enrollmentService.create(new EnrollmentRequest(
                "TEST-HIGH-01", "Алиса Иванова", "Мария Иванова", null, null, null,
                defaultGroupId, EnrollmentStatus.REVIEW, 85, false, List.of("льгота"), null));

        assertThat(saved.priorityLevel()).isEqualTo("HIGH");
        assertThat(saved.version()).isNotNull();
    }

    @Test
    void updateReturnsTheNewOptimisticVersion() {
        var created = enrollmentService.create(new EnrollmentRequest(
                "TEST-VERSION-01", "Мария Петрова", "Ольга Петрова", null, null, null,
                defaultGroupId, EnrollmentStatus.NEW, 20, false, List.of(), null));
        var updated = enrollmentService.update(created.id(), new EnrollmentRequest(
                created.externalCode(), created.childFullName(), created.parentFullName(), null, null, null,
                defaultGroupId, EnrollmentStatus.REVIEW, 25, false, List.of(), created.version()));

        assertThat(updated.version()).isGreaterThan(created.version());
        assertThat(updated.status()).isEqualTo(EnrollmentStatus.REVIEW);
    }

    @Test
    void searchAndTagFiltersReturnMatchingEnrollment() {
        enrollmentService.create(new EnrollmentRequest(
                "TEST-FILTER-01", "Алиса Смирнова", "Елена Смирнова", null, null, null,
                defaultGroupId, EnrollmentStatus.REVIEW, 52, true, List.of("документы-проверены"), null));

        var page = enrollmentService.findAll(
                "алиса", null, EnrollmentStatus.REVIEW, false, true,
                40, 60, "MEDIUM", "документы-проверены", PageRequest.of(0, 20));

        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent().getFirst().childFullName()).isEqualTo("Алиса Смирнова");
    }

    @Test
    void nativeClientCanPreviewAndApplyMultipartCsv() throws Exception {
        var auth = authService.register("csv-client@example.org", "CSV Client", "StrongPass123", "123456");
        String bearer = "Bearer " + auth.accessToken();
        String csv = "externalCode,childFullName,parentFullName,status,priorityScore\n"
                + "CSV-ANDROID-01,Алиса Иванова,Мария Иванова,NEW,25\n";

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .multipart("/api/items/import/preview")
                        .file(new MockMultipartFile("file", "enrollments.csv", "text/csv",
                                csv.getBytes(java.nio.charset.StandardCharsets.UTF_8)))
                        .header("Authorization", bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.validRows").value(1))
                .andExpect(jsonPath("$.invalidRows").value(0));

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .multipart("/api/items/import/apply")
                        .file(new MockMultipartFile("file", "enrollments.csv", "text/csv",
                                csv.getBytes(java.nio.charset.StandardCharsets.UTF_8)))
                        .param("updateExisting", "false")
                        .header("Authorization", bearer))
                .andExpect(status().isOk())
                .andExpect(content().string("1"));
    }

    @Test
    void passwordsAreStoredAsBcryptHashes() {
        String encoded = passwordEncoder.encode("ExamplePassword123!");

        assertThat(encoded).startsWith("$2");
        assertThat(encoded).isNotEqualTo("ExamplePassword123!");
        assertThat(passwordEncoder.matches("ExamplePassword123!", encoded)).isTrue();
    }

    @Test
    void repeatedInvalidLoginsLockAccountTemporarily() {
        authService.register("lock-test@example.org", "Lock Test", "TestAdmin123!", "123456");
        for (int attempt = 0; attempt < 5; attempt++) {
            org.assertj.core.api.Assertions.assertThatThrownBy(() ->
                    authService.login("lock-test@example.org", "wrong-password"))
                    .isInstanceOf(AuthService.InvalidCredentialsException.class);
        }

        org.assertj.core.api.Assertions.assertThatThrownBy(() ->
                authService.login("lock-test@example.org", "TestAdmin123!"))
                .isInstanceOf(AuthService.AccountLockedException.class);
    }
}
