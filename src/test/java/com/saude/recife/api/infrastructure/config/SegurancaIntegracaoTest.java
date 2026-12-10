package com.saude.recife.api.infrastructure.config;

import com.saude.recife.api.application.port.output.TokenPayload;
import com.saude.recife.api.application.port.output.TokenPort;
import com.saude.recife.api.application.port.output.UsuarioPort;
import com.saude.recife.api.domain.model.TipoUsuario;
import com.saude.recife.api.domain.model.Usuario;
import com.saude.recife.api.infrastructure.config.security.JwtAuthenticationFilter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringJUnitConfig(SegurancaIntegracaoTest.Contexto.class)
@WebAppConfiguration
class SegurancaIntegracaoTest {
    @Autowired WebApplicationContext context;
    @Autowired TokenPort tokens;
    @Autowired UsuarioPort usuarios;
    MockMvc mvc;

    @BeforeEach
    void preparar() {
        reset(tokens, usuarios);
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        conta("paciente", TipoUsuario.PACIENTE, TipoUsuario.PACIENTE, true);
        conta("profissional", TipoUsuario.PROFISSIONAL, TipoUsuario.PROFISSIONAL, true);
        conta("admin", TipoUsuario.ADMIN, TipoUsuario.ADMIN, true);
        conta("inativo", TipoUsuario.PACIENTE, TipoUsuario.PACIENTE, false);
        conta("perfil-antigo", TipoUsuario.ADMIN, TipoUsuario.PACIENTE, true);
        when(tokens.validar("invalido")).thenReturn(Optional.empty());
        when(tokens.validar("removido")).thenReturn(Optional.of(new TokenPayload("removido@example.test", TipoUsuario.PACIENTE)));
        when(usuarios.buscarPorEmail("removido@example.test")).thenReturn(Optional.empty());
    }

    private void conta(String token, TipoUsuario perfilToken, TipoUsuario perfilAtual, boolean ativo) {
        String email = token + "@example.test";
        when(tokens.validar(token)).thenReturn(Optional.of(new TokenPayload(email, perfilToken)));
        when(usuarios.buscarPorEmail(email)).thenReturn(Optional.of(new Usuario(
                1L, "Teste", email, "hash-ficticio", null, perfilAtual, ativo, LocalDateTime.now())));
    }

    @Test void semTokenRecebe401Json() throws Exception {
        mvc.perform(get("/pacientes/me")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.erro").isString());
    }
    @Test void tokenInvalidoRecebe401() throws Exception {
        mvc.perform(get("/pacientes/me").header("Authorization", "Bearer invalido"))
                .andExpect(status().isUnauthorized());
    }
    @Test void contaInativaNaoPodeUsarToken() throws Exception {
        mvc.perform(get("/pacientes/me").header("Authorization", "Bearer inativo"))
                .andExpect(status().isUnauthorized());
    }
    @Test void contaRemovidaNaoPodeUsarToken() throws Exception {
        mvc.perform(get("/pacientes/me").header("Authorization", "Bearer removido"))
                .andExpect(status().isUnauthorized());
    }
    @Test void perfilAntigoNaoAutoriza() throws Exception {
        mvc.perform(get("/pacientes").header("Authorization", "Bearer perfil-antigo"))
                .andExpect(status().isUnauthorized());
    }
    @Test void pacientePodeAcessarProprioPerfil() throws Exception {
        mvc.perform(get("/pacientes/me").header("Authorization", "Bearer paciente"))
                .andExpect(status().isOk());
    }
    @Test void pacienteNaoPodeListarPacientes() throws Exception {
        mvc.perform(get("/pacientes").header("Authorization", "Bearer paciente"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.erro").isString());
    }
    @Test void pacienteNaoPodeLerOuAlterarOutroPaciente() throws Exception {
        mvc.perform(get("/pacientes/42").header("Authorization", "Bearer paciente"))
                .andExpect(status().isForbidden());
        mvc.perform(put("/pacientes/42").header("Authorization", "Bearer paciente"))
                .andExpect(status().isForbidden());
    }
    @Test void adminPodeListarPacientesMasNaoUsarPerfilDePaciente() throws Exception {
        mvc.perform(get("/pacientes").header("Authorization", "Bearer admin"))
                .andExpect(status().isOk());
        mvc.perform(get("/pacientes/me").header("Authorization", "Bearer admin"))
                .andExpect(status().isForbidden());
    }
    @Test void profissionalNaoPodeAgendarComoPaciente() throws Exception {
        mvc.perform(post("/agendamentos").header("Authorization", "Bearer profissional"))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/agendamentos/42/cancelar").header("Authorization", "Bearer profissional"))
                .andExpect(status().isForbidden());
    }
    @Test void pacientePodeConsultarCatalogoDeProfissionais() throws Exception {
        mvc.perform(get("/profissionais").header("Authorization", "Bearer paciente"))
                .andExpect(status().isOk());
    }
    @Test void especialidadesContinuamPublicas() throws Exception {
        mvc.perform(get("/especialidades")).andExpect(status().isOk());
    }

    // Controllers fictícios apenas para verificar a cadeia de segurança real.
    @TestConfiguration @EnableWebMvc @Import(SecurityConfig.class)
    static class Contexto {
        @Bean TokenPort tokenPort() { return mock(TokenPort.class); }
        @Bean UsuarioPort usuarioPort() { return mock(UsuarioPort.class); }
        @Bean JwtAuthenticationFilter jwtAuthenticationFilter(TokenPort tokens, UsuarioPort usuarios) {
            return new JwtAuthenticationFilter(tokens, usuarios);
        }
        @Bean RotasTeste rotasTeste() { return new RotasTeste(); }
    }
    @org.springframework.boot.test.context.TestComponent
    @RestController
    static class RotasTeste {
        @GetMapping({"/pacientes", "/pacientes/me", "/pacientes/{id}", "/profissionais", "/especialidades"})
        Map<String, String> get() { return Map.of("status", "ok"); }
        @PutMapping("/pacientes/{id}") Map<String, String> put() { return Map.of("status", "ok"); }
        @PostMapping("/agendamentos") Map<String, String> post() { return Map.of("status", "ok"); }
        @PatchMapping("/agendamentos/{id}/cancelar") Map<String, String> patch() { return Map.of("status", "ok"); }
    }
}
