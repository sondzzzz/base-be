package com.viettel.erp.common.exception;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Body sai: thiếu trường bắt buộc → message tiếng Việt khai báo trên DTO; JSON hỏng / sai kiểu → 400.
 */
class GlobalExceptionHandlerBodyTest {

    public static class Line {
        @NotNull(message = "Thiếu mã sản phẩm")
        public Long productId;
    }

    public static class Req {
        @NotBlank(message = "Thiếu mã mặt hàng")
        public String itemCode;
        public Integer quantity;
        @Valid
        public List<Line> lines;
    }

    @RestController
    static class Dummy {
        @PostMapping("/x")
        String x(@Valid @RequestBody Req req) {
            return "ok";
        }
    }

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new Dummy())
            .setControllerAdvice(new GlobalExceptionHandler()).build();

    private org.springframework.test.web.servlet.ResultActions send(String body) throws Exception {
        return mvc.perform(post("/x").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void validationMessageFromDto() throws Exception {
        send("{\"itemCode\":\" \"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errorMessage").value("Thiếu mã mặt hàng"))
                .andExpect(jsonPath("$.content[0].field").value("itemCode"));
        send("{\"itemCode\":\"A\",\"lines\":[{}]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorMessage").value("Thiếu mã sản phẩm"))
                .andExpect(jsonPath("$.content[0].field").value("lines[0].productId"));
        send("{\"itemCode\":\"A\",\"quantity\":1}")
                .andExpect(status().isOk());
    }

    @Test
    void unreadableBody() throws Exception {
        send("{\"itemCode\":")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errorMessage").value("Dữ liệu gửi lên không đúng định dạng"));
        send("{\"itemCode\":\"A\",\"quantity\":\"abc\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorMessage").value("Trường quantity sai kiểu dữ liệu"));
        send("{\"itemCode\":\"A\",\"lines\":[{\"productId\":\"x\"}]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorMessage").value("Trường lines[0].productId sai kiểu dữ liệu"));
        send("")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }
}
