package com.example.ordertracking.exception;

import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RestExceptionHandlerTests {

    private final MockMvc mockMvc = MockMvcBuilders
            .standaloneSetup(new ValidationController())
            .setControllerAdvice(new RestExceptionHandler())
            .build();

    @Test
    void optimisticLockFailureReturns409AskingToReload() throws Exception {
        mockMvc.perform(get("/validation-test/stale"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.meta.code").value(409004))
                .andExpect(jsonPath("$.meta.message").value("Dữ liệu đã được người khác cập nhật, vui lòng tải lại trang"));
    }

    @Test
    void invalidRequestReturns400WithAllMessagesPerField() throws Exception {
        mockMvc.perform(post("/validation-test")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"","email":"invalid"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.meta.code").value(400))
                .andExpect(jsonPath("$.meta.message").value("Dữ liệu gửi lên không hợp lệ"))
                .andExpect(jsonPath("$.meta.errors[?(@.field == 'username')].message", hasSize(2)))
                .andExpect(jsonPath("$.meta.errors[?(@.field == 'username')].message", hasItems(
                        "Tên đăng nhập không được để trống", "Tên đăng nhập phải có ít nhất 3 ký tự")))
                .andExpect(jsonPath("$.meta.errors[?(@.field == 'email')].message", hasItems(
                        "Email không đúng định dạng")))
                .andExpect(jsonPath("$.data").value(nullValue()));
    }

    @Test
    void validRequestReachesController() throws Exception {
        mockMvc.perform(post("/validation-test")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"minh","email":"minh@example.com"}
                                """))
                .andExpect(status().isOk());
    }

    @Test
    void missingJpaEntityStillReturns404() throws Exception {
        mockMvc.perform(get("/validation-test/missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.meta.code").value(404))
                .andExpect(jsonPath("$.meta.message").value("Không tìm thấy người dùng"));
    }

    @Test
    void applicationExceptionKeepsBusinessCodeSeparateFromHttpStatus() throws Exception {
        mockMvc.perform(get("/validation-test/application-missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.meta.code").value(ApplicationErrors.CART_ITEM_NOT_FOUND.getCode()))
                .andExpect(jsonPath("$.meta.message").value("Không tìm thấy sản phẩm trong giỏ hàng"))
                .andExpect(jsonPath("$.meta.errors").doesNotExist())
                .andExpect(jsonPath("$.data").value(nullValue()));
    }

    @Test
    void businessConflictReturns409InsteadOfGeneric500() throws Exception {
        mockMvc.perform(get("/validation-test/conflict"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.meta.code").value(ApplicationErrors.CART_ITEM_UNAVAILABLE.getCode()));
    }

    @Test
    void unexpectedExceptionReturns500WithoutInternalDetails() throws Exception {
        mockMvc.perform(get("/validation-test/unexpected"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.meta.code").value(500))
                .andExpect(jsonPath("$.meta.message").value("Đã xảy ra lỗi, vui lòng thử lại sau"))
                .andExpect(jsonPath("$.data").value(nullValue()));
    }

    @Test
    void checkedExceptionAlsoUsesFallbackHandler() throws Exception {
        mockMvc.perform(get("/validation-test/checked"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.meta.code").value(500));
    }

    @Test
    void accessDeniedInControllerReturns403InsteadOfGeneric500() throws Exception {
        mockMvc.perform(get("/validation-test/forbidden"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.meta.code").value(403));
    }

    @Test
    void authenticationFailureInControllerReturns401() throws Exception {
        mockMvc.perform(get("/validation-test/unauthorized"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Basic realm=\"OrderTracking\""))
                .andExpect(jsonPath("$.meta.code").value(401));
    }

    @Test
    void malformedJsonUsesBaseResponseAndReturns400() throws Exception {
        mockMvc.perform(post("/validation-test")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.meta.code").value(400));
    }

    @Test
    void unsupportedMethodKeeps405AndAllowHeader() throws Exception {
        mockMvc.perform(get("/validation-test"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().string(HttpHeaders.ALLOW, containsString("POST")))
                .andExpect(jsonPath("$.meta.code").value(405));
    }

    @Test
    void responseStatusExceptionKeepsItsStatusAndReason() throws Exception {
        mockMvc.perform(get("/validation-test/status"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.meta.code").value(409))
                .andExpect(jsonPath("$.meta.message").value("Dữ liệu đã thay đổi"));
    }

    @RestController
    static class ValidationController {

        @PostMapping("/validation-test")
        public void validate(@Valid @RequestBody ValidationRequest request) {
        }

        @GetMapping("/validation-test/missing")
        public void missing() {
            throw new EntityNotFoundException("Không tìm thấy người dùng");
        }

        @GetMapping("/validation-test/application-missing")
        public void applicationMissing() {
            throw ApplicationErrors.CART_ITEM_NOT_FOUND;
        }

        @GetMapping("/validation-test/conflict")
        public void conflict() {
            throw ApplicationErrors.CART_ITEM_UNAVAILABLE;
        }

        @GetMapping("/validation-test/unexpected")
        public void unexpected() {
            throw new NullPointerException("Internal database connection details");
        }

        @GetMapping("/validation-test/checked")
        public void checked() throws Exception {
            throw new Exception("Internal service details");
        }

        @GetMapping("/validation-test/forbidden")
        public void forbidden() {
            throw new AccessDeniedException("Denied");
        }

        @GetMapping("/validation-test/unauthorized")
        public void unauthorized() {
            throw new BadCredentialsException("Invalid credentials");
        }

        @GetMapping("/validation-test/stale")
        public void stale() {
            throw new ObjectOptimisticLockingFailureException("Product", "p1");
        }

        @GetMapping("/validation-test/status")
        public void responseStatus() {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Dữ liệu đã thay đổi");
        }
    }

    record ValidationRequest(
            @NotBlank(message = "Tên đăng nhập không được để trống")
            @Size(min = 3, message = "Tên đăng nhập phải có ít nhất 3 ký tự")
            String username,
            @Email(message = "Email không đúng định dạng")
            String email) {
    }
}
