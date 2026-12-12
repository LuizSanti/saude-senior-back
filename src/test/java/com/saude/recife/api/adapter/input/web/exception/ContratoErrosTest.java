package com.saude.recife.api.adapter.input.web.exception;

import com.saude.recife.api.adapter.input.web.dto.request.AgendamentoRequest;
import jakarta.validation.Valid;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.*;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDate;
import java.util.Map;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ContratoErrosTest {
    MockMvc mvc;
    @BeforeEach void preparar() {
        mvc = MockMvcBuilders.standaloneSetup(new RotasTeste())
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }
    @Test void jsonMalformadoRetorna400() throws Exception {
        mvc.perform(post("/teste/agendar").contentType("application/json").content("{"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.erro").isString());
    }
    @Test void campoObrigatorioRetornaMapaEMensagem() throws Exception {
        mvc.perform(post("/teste/agendar").contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.erro").isString())
                .andExpect(jsonPath("$.erros.disponibilidadeId").isString());
    }
    @Test void identificadorNegativoRetorna400() throws Exception {
        mvc.perform(post("/teste/agendar").contentType("application/json").content("{\"disponibilidadeId\":-1}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.erros.disponibilidadeId").isString());
    }
    @Test void dataAusenteRetorna400() throws Exception {
        mvc.perform(get("/teste/horarios")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erro").isString());
    }
    @Test void dataInvalidaRetorna400() throws Exception {
        mvc.perform(get("/teste/horarios").param("data", "invalida"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.erro").isString());
    }
    @Test void metodoInvalidoRetorna405() throws Exception {
        mvc.perform(get("/teste/agendar")).andExpect(status().isMethodNotAllowed());
    }
    @Test void tipoDeConteudoInvalidoRetorna415() throws Exception {
        mvc.perform(post("/teste/agendar").contentType("text/plain").content("teste"))
                .andExpect(status().isUnsupportedMediaType());
    }
    @org.springframework.boot.test.context.TestComponent
    @RestController static class RotasTeste {
        @PostMapping("/teste/agendar") Map<String, String> agendar(@Valid @RequestBody AgendamentoRequest request) {
            return Map.of("status", "ok");
        }
        @GetMapping("/teste/horarios") Map<String, String> horarios(@RequestParam("data")
                @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data) {
            return Map.of("status", "ok");
        }
    }
}
