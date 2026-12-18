package com.tenpearls.contactmanagement.common.exception;

import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.Validator;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.sql.SQLException;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = GlobalExceptionHandlerTest.ThrowingController.class)
@Import(GlobalExceptionHandlerTest.ThrowingController.class) // nested test classes are skipped by component scanning
@ActiveProfiles("test")
@ExtendWith(OutputCaptureExtension.class)
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void appExceptionUsesItsCodeAndMessage() throws Exception {
        mockMvc.perform(get("/test/not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Contact with id 42 not found"))
                .andExpect(jsonPath("$.path").value("/test/not-found"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.fieldErrors").doesNotExist());
    }

    @Test
    void conflictExceptionReturns409() throws Exception {
        mockMvc.perform(get("/test/conflict"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(jsonPath("$.message").value("Email is already registered"));
    }

    @Test
    void badRequestExceptionReturns400() throws Exception {
        mockMvc.perform(get("/test/bad-request"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("Old password is incorrect"));
    }

    @Test
    void invalidBodyListsEachFieldError() throws Exception {
        mockMvc.perform(post("/test/body").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"email\":\"not-an-email\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.message").value("Request validation failed"))
                .andExpect(jsonPath("$.fieldErrors.length()").value(2))
                .andExpect(jsonPath("$.fieldErrors[?(@.field == 'name')]").exists())
                .andExpect(jsonPath("$.fieldErrors[?(@.field == 'email')]").exists());
    }

    @Test
    void invalidPathVariableIsAValidationError() throws Exception {
        mockMvc.perform(get("/test/positive/-5"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("number"));
    }

    @Test
    void constraintViolationIsAValidationError() throws Exception {
        mockMvc.perform(get("/test/constraint"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("name"));
    }

    @Test
    void malformedJsonReturns400() throws Exception {
        mockMvc.perform(post("/test/body").contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    @Test
    void wrongParameterTypeReturns400() throws Exception {
        mockMvc.perform(get("/test/typed/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("Parameter 'id' has an invalid value: 'abc'"));
    }

    @Test
    void missingParameterReturns400() throws Exception {
        mockMvc.perform(get("/test/param"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Required parameter 'query' is missing"));
    }

    @Test
    void unsupportedMethodReturns405WithAllowHeader() throws Exception {
        mockMvc.perform(delete("/test/conflict"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().string(HttpHeaders.ALLOW, containsString("GET")))
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
    }

    @Test
    void unsupportedContentTypeReturns415WithAcceptHeader() throws Exception {
        mockMvc.perform(post("/test/body").contentType(MediaType.TEXT_PLAIN).content("hello"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(header().string(HttpHeaders.ACCEPT, containsString(MediaType.APPLICATION_JSON_VALUE)))
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
    }

    @Test
    void unacceptableResponseFormatReturns406NotA500(CapturedOutput output) throws Exception {
        mockMvc.perform(get("/test/json").accept(MediaType.APPLICATION_XML))
                .andExpect(status().isNotAcceptable());

        assertThat(output).contains("GET /test/json -> NOT_ACCEPTABLE").doesNotContain("unhandled exception");
    }

    @Test
    void unknownPathReturns404() throws Exception {
        mockMvc.perform(get("/no/such/endpoint"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.path").value("/no/such/endpoint"));
    }

    @Test
    void dataIntegrityViolationReturns409WithoutDatabaseDetails(CapturedOutput output) throws Exception {
        mockMvc.perform(get("/test/data-integrity"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(content().string(not(containsString("ux_users_email"))))
                .andExpect(content().string(not(containsString("taken@example.com"))));

        assertThat(output).contains("constraint=ux_users_email").doesNotContain("taken@example.com");
    }

    @Test
    void unexpectedErrorReturnsGenericMessageAndLogsDetails(CapturedOutput output) throws Exception {
        mockMvc.perform(get("/test/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.message").value(GlobalExceptionHandler.GENERIC_SERVER_ERROR))
                .andExpect(content().string(not(containsString("secret internal detail"))));

        assertThat(output).contains("unhandled exception").contains("secret internal detail");
    }

    @Test
    void clientErrorsAreLoggedAsWarnings(CapturedOutput output) throws Exception {
        mockMvc.perform(get("/test/not-found"));

        assertThat(output).contains("WARN").contains("GET /test/not-found -> NOT_FOUND");
    }

    /** Test-only endpoints that throw each kind of error. */
    @RestController
    @RequestMapping("/test")
    static class ThrowingController {

        private final Validator validator;

        ThrowingController(Validator validator) {
            this.validator = validator;
        }

        record SampleBody(@NotBlank String name, @Email String email) {
        }

        @GetMapping("/not-found")
        void notFound() {
            throw new ResourceNotFoundException("Contact", 42);
        }

        @GetMapping("/conflict")
        void conflict() {
            throw new ConflictException("Email is already registered");
        }

        @GetMapping("/bad-request")
        void badRequest() {
            throw new BadRequestException("Old password is incorrect");
        }

        @PostMapping("/body")
        void body(@Valid @RequestBody SampleBody body) {
            // validation happens before this runs
        }

        @GetMapping("/positive/{number}")
        int positive(@PathVariable @Min(1) int number) {
            return number;
        }

        @GetMapping("/constraint")
        void constraint() {
            throw new ConstraintViolationException(validator.validate(new SampleBody("", "a@b.com")));
        }

        @GetMapping("/typed/{id}")
        long typed(@PathVariable long id) {
            return id;
        }

        @GetMapping("/param")
        String param(@RequestParam String query) {
            return query;
        }

        @GetMapping(value = "/json", produces = MediaType.APPLICATION_JSON_VALUE)
        Map<String, String> json() {
            return Map.of("ok", "true");
        }

        @GetMapping("/data-integrity")
        void dataIntegrity() {
            String dbMessage = "Cannot insert duplicate key row in object 'dbo.users' with unique index "
                    + "'ux_users_email'. The duplicate key value is (taken@example.com).";
            throw new DataIntegrityViolationException(dbMessage,
                    new org.hibernate.exception.ConstraintViolationException(
                            dbMessage, new SQLException(dbMessage), "ux_users_email"));
        }

        @GetMapping("/boom")
        void boom() {
            throw new IllegalStateException("secret internal detail");
        }
    }
}
