package com.saude.recife.api.adapter.input.web.controller;

import com.saude.recife.api.adapter.input.web.exception.GlobalExceptionHandler;
import com.saude.recife.api.adapter.input.web.mapper.*;
import com.saude.recife.api.application.port.input.*;
import com.saude.recife.api.domain.exception.*;
import com.saude.recife.api.domain.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import java.time.*;
import java.util.List;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Testa os controllers e mappers reais, sem banco. A cadeia JWT é testada separadamente.
class ContratoMobileControllerTest {
    private static final String EMAIL = "paciente@example.test";
    private final AgendamentoUseCase agenda = mock(AgendamentoUseCase.class);
    private final PreTriagemUseCase triagem = mock(PreTriagemUseCase.class);
    private final PacienteUseCase pacientes = mock(PacienteUseCase.class);
    private final UsuarioUseCase usuarios = mock(UsuarioUseCase.class);
    private final AutenticarUsuarioUseCase auth = mock(AutenticarUsuarioUseCase.class);
    private final CadastroPacienteUseCase cadastro = mock(CadastroPacienteUseCase.class);
    private final UsernamePasswordAuthenticationToken principal = new UsernamePasswordAuthenticationToken(EMAIL, null, List.of());
    private MockMvc mvc;

    @BeforeEach void preparar() {
        mvc = MockMvcBuilders.standaloneSetup(
                new AgendamentoController(agenda, new AgendamentoWebMapper()),
                new PreTriagemController(triagem, new PreTriagemWebMapper()),
                new PacienteController(pacientes, usuarios, new PacienteWebMapper()),
                new AutenticacaoController(auth, new AutenticacaoWebMapper()),
                new CadastroController(cadastro, new UsuarioWebMapper()))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }
    private Agendamento consulta() {
        var inicio=OffsetDateTime.now(ZoneId.of("America/Recife")).plusDays(1);
        return new Agendamento(99L,5L,7L,8L,9L,null,inicio,inicio.plusMinutes(30),StatusAgendamento.CONFIRMADO,"TESTE1234567",inicio.minusDays(1),null,null);
    }
    private Usuario usuario() {
        return new Usuario(10L,"Paciente",EMAIL,"hash-ficticio",null,TipoUsuario.PACIENTE,true,LocalDateTime.now());
    }
    @Test void loginMantemContratoMobile() throws Exception {
        when(auth.autenticar(EMAIL,"teste123")).thenReturn(new ResultadoAutenticacao("token-ficticio","PACIENTE",10L,"Paciente",EMAIL));
        mvc.perform(post("/auth/login").contentType("application/json").content("""
                {"email":"paciente@example.test","senha":"teste123"}
                """)).andExpect(status().isOk()).andExpect(jsonPath("$.token").value("token-ficticio"))
                .andExpect(jsonPath("$.tipoUsuario").value("PACIENTE")).andExpect(jsonPath("$.senhaHash").doesNotExist());
    }
    @Test void cadastroSemSexoOuObservacoesMantemContratoMobile() throws Exception {
        when(cadastro.cadastrar("Paciente",EMAIL,"teste123",null,"12345678901",LocalDate.of(1950,1,1),null,null)).thenReturn(usuario());
        mvc.perform(post("/auth/cadastro").contentType("application/json").content("""
                {"nome":"Paciente","email":"paciente@example.test","senha":"teste123","cpf":"12345678901","dataNascimento":"1950-01-01"}
                """)).andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.senhaHash").doesNotExist());
    }
    @Test void perfilUsaIdentidadeAutenticadaESemHash() throws Exception {
        when(usuarios.buscarPorEmail(EMAIL)).thenReturn(usuario());
        when(pacientes.buscarPorUsuario(10L)).thenReturn(new Paciente(5L,"12345678901",LocalDate.of(1950,1,1),null,"Observacao ficticia",10L));
        mvc.perform(get("/pacientes/me").principal(principal)).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(5)).andExpect(jsonPath("$.observacoes").value("Observacao ficticia"))
                .andExpect(jsonPath("$.senhaHash").doesNotExist());
    }
    @Test void perfilAtualizaSomenteDadosPermitidos() throws Exception {
        when(usuarios.buscarPorEmail(EMAIL)).thenReturn(usuario());
        when(pacientes.buscarPorUsuario(10L)).thenReturn(new Paciente(5L,"12345678901",LocalDate.of(1950,1,1),null,null,10L));
        when(usuarios.atualizarMeuPerfil(10L,"Nome novo",null,TipoUsuario.PACIENTE)).thenReturn(new Usuario(10L,"Nome novo",EMAIL,"hash-ficticio",null,TipoUsuario.PACIENTE,true,LocalDateTime.now()));
        mvc.perform(put("/pacientes/me").principal(principal).contentType("application/json").content("""
                {"nome":"Nome novo"}
                """)).andExpect(status().isOk()).andExpect(jsonPath("$.nome").value("Nome novo"))
                .andExpect(jsonPath("$.email").value(EMAIL)).andExpect(jsonPath("$.cpf").value("12345678901"));
        verify(usuarios).atualizarMeuPerfil(10L,"Nome novo",null,TipoUsuario.PACIENTE);
    }
    @Test void agendamentoMantemIdsEStatus() throws Exception {
        when(agenda.agendar(42L,EMAIL)).thenReturn(consulta());
        mvc.perform(post("/agendamentos").principal(principal).contentType("application/json").content("{\"disponibilidadeId\":42}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(99))
                .andExpect(jsonPath("$.profissionalId").value(7)).andExpect(jsonPath("$.clinicaId").value(8))
                .andExpect(jsonPath("$.especialidadeId").value(9)).andExpect(jsonPath("$.status").value("CONFIRMADO"))
                .andExpect(jsonPath("$.codigoConfirmacao").isString()).andExpect(jsonPath("$.inicio").exists());
    }
    @Test void conflitoRetorna409ComMensagem() throws Exception {
        when(agenda.agendar(42L,EMAIL)).thenThrow(new HorarioIndisponivelException());
        mvc.perform(post("/agendamentos").principal(principal).contentType("application/json").content("{\"disponibilidadeId\":42}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.erro").isString());
    }
    @Test void listagemUsaIdentidadeEDevolveArray() throws Exception {
        when(agenda.listarMeus(EMAIL)).thenReturn(List.of(consulta()));
        mvc.perform(get("/agendamentos/me").principal(principal)).andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(99));
        verify(agenda).listarMeus(EMAIL);
    }
    @Test void cancelamentoAlheioRetorna404() throws Exception {
        when(agenda.cancelar(99L,EMAIL)).thenThrow(new AgendamentoNaoEncontradoException(99L));
        mvc.perform(patch("/agendamentos/99/cancelar").principal(principal)).andExpect(status().isNotFound()).andExpect(jsonPath("$.erro").isString());
    }
    @Test void triagemRetornaContratoComFallback() throws Exception {
        when(triagem.analisar("Dados ficticios","2 dias",2,"60 a 74 anos",null,EMAIL))
                .thenReturn(new ResultadoPreTriagem(77L,List.of(new EspecialidadeSugerida(9L,"Especialidade")),NivelPrioridade.BAIXA,"Orientacao ficticia",OrigemPreTriagem.FALLBACK,"Aviso"));
        mvc.perform(post("/pre-triagens").principal(principal).contentType("application/json").content("""
                {"descricao":"Dados ficticios","duracao":"2 dias","intensidade":2,"faixaEtaria":"60 a 74 anos"}
                """)).andExpect(status().isOk()).andExpect(jsonPath("$.idPreTriagem").value(77))
                .andExpect(jsonPath("$.especialidades[0].id").value(9)).andExpect(jsonPath("$.nivelPrioridade").value("BAIXA"))
                .andExpect(jsonPath("$.origem").value("FALLBACK")).andExpect(jsonPath("$.resumo").isString()).andExpect(jsonPath("$.aviso").isString());
    }
}
