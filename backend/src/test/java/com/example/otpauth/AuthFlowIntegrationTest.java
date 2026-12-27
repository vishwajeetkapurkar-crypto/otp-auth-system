package com.example.otpauth;

import com.example.otpauth.domain.OtpPurpose;
import com.example.otpauth.sender.OtpDispatcher;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private OtpDispatcher otpDispatcher;

    @BeforeEach
    void setUp() {
        reset(otpDispatcher);
    }

    @Test
    void fullEmailSignupVerifyReplayLoginAndPasswordResetFlow() throws Exception {
        // 1. Request OTP for email signup
        String requestBody = """
                {
                  "email": "Alice@Example.com",
                  "password": "Password1",
                  "confirmPassword": "Password1"
                }
                """;
        MvcResult reqResult = mockMvc.perform(post("/api/auth/signup/request-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maskedEmail").value("a***@example.com"))
                .andReturn();

        String challengeId = objectMapper.readTree(reqResult.getResponse().getContentAsString())
                .get("challengeId").asText();

        ArgumentCaptor<String> otpCaptor = ArgumentCaptor.forClass(String.class);
        verify(otpDispatcher).dispatchAsync(eq("alice@example.com"), otpCaptor.capture(), anyLong(), eq(OtpPurpose.SIGNUP));
        String issuedOtp = otpCaptor.getValue();
        assertThat(issuedOtp).matches("^\\d{6}$");

        // 2. Verify with wrong OTP first (should decrement remaining attempts and persist)
        String wrongOtp = issuedOtp.equals("000000") ? "111111" : "000000";
        mockMvc.perform(post("/api/auth/signup/verify-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"challengeId":"%s","otp":"%s"}
                                """.formatted(challengeId, wrongOtp)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("OTP_INVALID"))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("4 attempt(s) remaining")));

        // 3. Verify with correct OTP -> returns 201 + JWT
        MvcResult verifyResult = mockMvc.perform(post("/api/auth/signup/verify-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"challengeId":"%s","otp":"%s"}
                                """.formatted(challengeId, issuedOtp)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.user.email").value("alice@example.com"))
                .andExpect(jsonPath("$.user.verified").value(true))
                .andReturn();

        JsonNode verifyJson = objectMapper.readTree(verifyResult.getResponse().getContentAsString());
        String token = verifyJson.get("accessToken").asText();

        // 4. Replay of same OTP must fail
        mockMvc.perform(post("/api/auth/signup/verify-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"challengeId":"%s","otp":"%s"}
                                """.formatted(challengeId, issuedOtp)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("OTP_ALREADY_USED"));

        // 5. Access protected /api/auth/me with JWT
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("alice@example.com"));

        // 6. Access /api/auth/me without JWT -> 401
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());

        // 7. Login directly with verified email + password
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "alice@example.com",
                                  "password": "Password1"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());

        // 8. Forgot password flow: request reset OTP
        reset(otpDispatcher);
        MvcResult resetReqResult = mockMvc.perform(post("/api/auth/password-reset/request-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "alice@example.com"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maskedEmail").value("a***@example.com"))
                .andReturn();

        String resetChallengeId = objectMapper.readTree(resetReqResult.getResponse().getContentAsString())
                .get("challengeId").asText();

        ArgumentCaptor<String> resetOtpCaptor = ArgumentCaptor.forClass(String.class);
        verify(otpDispatcher).dispatchAsync(eq("alice@example.com"), resetOtpCaptor.capture(), anyLong(), eq(OtpPurpose.PASSWORD_RESET));
        String resetOtp = resetOtpCaptor.getValue();

        // 9. Confirm password reset with mismatching passwords -> 400
        mockMvc.perform(post("/api/auth/password-reset/confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "challengeId": "%s",
                                  "otp": "%s",
                                  "newPassword": "NewPassword1",
                                  "confirmPassword": "NewPassword2"
                                }
                                """.formatted(resetChallengeId, resetOtp)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PASSWORD_MISMATCH"));

        // 10. Confirm password reset with valid OTP & matching password -> 200
        mockMvc.perform(post("/api/auth/password-reset/confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "challengeId": "%s",
                                  "otp": "%s",
                                  "newPassword": "NewPassword1",
                                  "confirmPassword": "NewPassword1"
                                }
                                """.formatted(resetChallengeId, resetOtp)))
                .andExpect(status().isOk());

        // 11. Old password must fail; new password must succeed
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "alice@example.com", "password": "Password1"}
                                """))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "alice@example.com", "password": "NewPassword1"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());

        // 12. Replay of reset OTP must fail
        mockMvc.perform(post("/api/auth/password-reset/confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "challengeId": "%s",
                                  "otp": "%s",
                                  "newPassword": "AnotherPassword1",
                                  "confirmPassword": "AnotherPassword1"
                                }
                                """.formatted(resetChallengeId, resetOtp)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("OTP_ALREADY_USED"));
    }

    @Test
    void unknownEmailPasswordResetReturnsGenericSuccessWithoutSendingEmail() throws Exception {
        mockMvc.perform(post("/api/auth/password-reset/request-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "ghost@example.com"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maskedEmail").value("g***@example.com"));

        verifyNoInteractions(otpDispatcher);
    }

    @Test
    void rejectsPasswordMismatchAndLocksAfterMaxAttempts() throws Exception {
        // Password mismatch
        mockMvc.perform(post("/api/auth/signup/request-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "bob@example.com",
                                  "password": "Password1",
                                  "confirmPassword": "Password2"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PASSWORD_MISMATCH"));

        // Valid signup request
        MvcResult reqResult = mockMvc.perform(post("/api/auth/signup/request-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "bob@example.com",
                                  "password": "Password1",
                                  "confirmPassword": "Password1"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maskedEmail").value("b***@example.com"))
                .andReturn();

        String challengeId = objectMapper.readTree(reqResult.getResponse().getContentAsString())
                .get("challengeId").asText();

        ArgumentCaptor<String> otpCaptor = ArgumentCaptor.forClass(String.class);
        verify(otpDispatcher).dispatchAsync(eq("bob@example.com"), otpCaptor.capture(), anyLong(), eq(OtpPurpose.SIGNUP));
        String wrongOtp = otpCaptor.getValue().equals("000000") ? "999999" : "000000";

        // 4 wrong attempts -> OTP_INVALID
        for (int i = 0; i < 4; i++) {
            mockMvc.perform(post("/api/auth/signup/verify-otp")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"challengeId":"%s","otp":"%s"}
                                    """.formatted(challengeId, wrongOtp)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("OTP_INVALID"));
        }

        // 5th wrong attempt -> locked out (429)
        mockMvc.perform(post("/api/auth/signup/verify-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"challengeId":"%s","otp":"%s"}
                                """.formatted(challengeId, wrongOtp)))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("MAX_ATTEMPTS_EXCEEDED"));
    }
}
