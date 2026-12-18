package com.tenpearls.contactmanagement.auth;

import com.tenpearls.contactmanagement.auth.controller.AuthController;
import com.tenpearls.contactmanagement.auth.dto.RegisterRequest;
import com.tenpearls.contactmanagement.auth.service.AuthService;
import com.tenpearls.contactmanagement.common.exception.ConflictException;
import com.tenpearls.contactmanagement.user.dto.UserResponse;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@ActiveProfiles("test")
class AuthControllerTest {

    private static final String REGISTER_URL = "/api/auth/register";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;

    @Test
    void validRegistrationReturns201WithoutPassword() throws Exception {
        when(authService.register(any()))
                .thenReturn(new UserResponse(1L, "Urwha", "Nisar", "urwha@example.com", null));

        mockMvc.perform(post(REGISTER_URL).contentType(MediaType.APPLICATION_JSON).content("""
                        {"firstName":"Urwha","lastName":"Nisar","email":"urwha@example.com","password":"secret123"}
                        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.email").value("urwha@example.com"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void invalidFieldsReturn400WithFieldErrors() throws Exception {
        mockMvc.perform(post(REGISTER_URL).contentType(MediaType.APPLICATION_JSON).content("""
                        {"firstName":"","lastName":"Nisar","email":"not-an-email","phone":"12ab","password":"short"}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[*].field")
                        .value(containsInAnyOrder("firstName", "email", "phone", "password", "password")));
        verifyNoInteractions(authService);
    }

    @Test
    void missingEmailAndPhoneReturns400() throws Exception {
        mockMvc.perform(post(REGISTER_URL).contentType(MediaType.APPLICATION_JSON).content("""
                        {"firstName":"Urwha","lastName":"Nisar","email":"","password":"secret123"}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("emailOrPhoneProvided"))
                .andExpect(jsonPath("$.fieldErrors[0].message").value("email or phone is required"));
        verifyNoInteractions(authService);
    }

    @Test
    void paddedValuesAreNormalizedBeforeValidation() throws Exception {
        when(authService.register(any()))
                .thenReturn(new UserResponse(1L, "Urwha", "Nisar", "urwha@example.com", "03001234567"));

        mockMvc.perform(post(REGISTER_URL).contentType(MediaType.APPLICATION_JSON).content("""
                        {"firstName":" Urwha ","lastName":"Nisar","email":" Urwha@Example.com ",
                         "phone":" 03001234567 ","password":"secret123"}
                        """))
                .andExpect(status().isCreated());

        ArgumentCaptor<RegisterRequest> sent = ArgumentCaptor.forClass(RegisterRequest.class);
        verify(authService).register(sent.capture());
        assertThat(sent.getValue().firstName()).isEqualTo("Urwha");
        assertThat(sent.getValue().email()).isEqualTo("urwha@example.com");
        assertThat(sent.getValue().phone()).isEqualTo("03001234567");
    }

    @Test
    void whitespaceOnlyPhoneCountsAsMissing() throws Exception {
        mockMvc.perform(post(REGISTER_URL).contentType(MediaType.APPLICATION_JSON).content("""
                        {"firstName":"Urwha","lastName":"Nisar","phone":"   ","password":"secret123"}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[*].field").value(containsInAnyOrder("emailOrPhoneProvided")));
        verifyNoInteractions(authService);
    }

    @Test
    void unacceptableResponseFormatIsRejectedBeforeSaving() throws Exception {
        mockMvc.perform(post(REGISTER_URL).contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_XML).content("""
                        {"firstName":"Urwha","lastName":"Nisar","email":"urwha@example.com","password":"secret123"}
                        """))
                .andExpect(status().isNotAcceptable());
        verifyNoInteractions(authService);
    }

    @Test
    void duplicateEmailReturns409() throws Exception {
        when(authService.register(any())).thenThrow(new ConflictException("Email is already registered"));

        mockMvc.perform(post(REGISTER_URL).contentType(MediaType.APPLICATION_JSON).content("""
                        {"firstName":"Urwha","lastName":"Nisar","email":"urwha@example.com","password":"secret123"}
                        """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(jsonPath("$.message").value("Email is already registered"));
    }
}
