package com.saude.recife.api.adapter.output.persistence.adapter;

import com.saude.recife.api.adapter.output.persistence.mapper.AgendamentoPersistenceMapper;
import com.saude.recife.api.adapter.output.persistence.repository.AgendamentoRepository;
import com.saude.recife.api.domain.exception.AgendamentoTransicaoInvalidaException;
import com.saude.recife.api.domain.model.Agendamento;
import com.saude.recife.api.domain.model.StatusAgendamento;
import org.junit.jupiter.api.Test;
import java.time.OffsetDateTime;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class AgendamentoStatusAdapterTest {
    private final AgendamentoRepository repository = mock(AgendamentoRepository.class);
    private final AgendamentoPersistenceMapper mapper = new AgendamentoPersistenceMapper();
    private final AgendamentoPersistenceAdapter adapter = new AgendamentoPersistenceAdapter(repository, mapper);
    private final OffsetDateTime agora = OffsetDateTime.parse("2026-12-09T12:00:00-03:00");

    private Agendamento consulta(StatusAgendamento status, OffsetDateTime canceladoEm) {
        return new Agendamento(1L, 2L, 3L, 4L, 5L, null, agora.plusDays(1),
                agora.plusDays(1).plusMinutes(30), status, "TESTE1234567", agora, canceladoEm, null);
    }
    @Test void persisteCancelamentoPorAtualizacaoCondicional() {
        var cancelada = consulta(StatusAgendamento.CANCELADO, agora);
        when(repository.alterarStatusSeAtual(1L, StatusAgendamento.CONFIRMADO,
                StatusAgendamento.CANCELADO, agora, null)).thenReturn(1);
        when(repository.findById(1L)).thenReturn(Optional.of(mapper.paraEntity(cancelada)));
        assertEquals(StatusAgendamento.CANCELADO, adapter.salvar(cancelada).getStatus());
        verify(repository, never()).saveAndFlush(any());
    }
    @Test void naoSobrescreveConsultaConcluidaPorOutraRequisicao() {
        var cancelada = consulta(StatusAgendamento.CANCELADO, agora);
        when(repository.findById(1L)).thenReturn(Optional.of(mapper.paraEntity(
                consulta(StatusAgendamento.REALIZADO, null))));
        assertThrows(AgendamentoTransicaoInvalidaException.class, () -> adapter.salvar(cancelada));
        verify(repository, never()).saveAndFlush(any());
    }
    @Test void cancelamentoRepetidoRetornaRegistroOriginal() {
        var original = consulta(StatusAgendamento.CANCELADO, agora.minusMinutes(1));
        when(repository.findById(1L)).thenReturn(Optional.of(mapper.paraEntity(original)));
        assertEquals(original.getCanceladoEm(), adapter.salvar(
                consulta(StatusAgendamento.CANCELADO, agora)).getCanceladoEm());
    }
}
