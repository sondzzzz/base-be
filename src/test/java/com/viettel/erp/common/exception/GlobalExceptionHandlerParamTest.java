package com.viettel.erp.common.exception;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class GlobalExceptionHandlerParamTest {

    @RestController
    static class Dummy {
        @GetMapping("/x")
        String x(@RequestParam String itemCode, @RequestParam Integer quantity) {
            return "ok";
        }
    }

    @Test
    void missingAndMismatch() throws Exception {
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new Dummy()).setControllerAdvice(new GlobalExceptionHandler()).build();
        mvc.perform(get("/x").param("quantity", "1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errorMessage").value("Thiếu tham số itemCode"));
        mvc.perform(get("/x").param("itemCode", "A").param("quantity", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorMessage").value("Tham số quantity sai kiểu dữ liệu"));
        mvc.perform(get("/x").param("itemCode", "A").param("quantity", "2"))
                .andExpect(status().isOk());
    }
}
