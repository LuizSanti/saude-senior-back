package com.saude.recife.api.domain.model;

import com.saude.recife.api.domain.exception.AgendamentoTransicaoInvalidaException;
import org.junit.jupiter.api.Test;
import java.time.OffsetDateTime;
import static org.junit.jupiter.api.Assertions.*;

class CancelamentoPacienteTest {
    private final OffsetDateTime agora = OffsetDateTime.parse("2026-12-09T12:00:00-03:00");
    private Agendamento consulta(StatusAgendamento status, OffsetDateTime inicio) {
        return new Agendamento(1L, 2L, 3L, 4L, 5L, null, inicio, inicio.plusMinutes(30),
                status, "TESTE1234567", agora.minusDays(1), null, null);
    }
    @Test void cancelaConsultaFuturaConfirmada() {
        var a = consulta(StatusAgendamento.CONFIRMADO, agora.plusDays(1));
        a.cancelar(agora);
        assertEquals(StatusAgendamento.CANCELADO, a.getStatus());
        assertEquals(agora, a.getCanceladoEm());
    }
    @Test void repeticaoPreservaDataOriginal() {
        var a = consulta(StatusAgendamento.CONFIRMADO, agora.plusDays(1));
        a.cancelar(agora);
        a.cancelar(agora.plusMinutes(5));
        assertEquals(agora, a.getCanceladoEm());
    }
    @Test void naoCancelaConsultaRealizada() {
        var a = consulta(StatusAgendamento.REALIZADO, agora.minusDays(1));
        assertThrows(AgendamentoTransicaoInvalidaException.class, () -> a.cancelar(agora));
        assertEquals(StatusAgendamento.REALIZADO, a.getStatus());
        assertNull(a.getCanceladoEm());
    }
    @Test void naoCancelaConsultaIniciada() {
        var a = consulta(StatusAgendamento.CONFIRMADO, agora);
        assertThrows(AgendamentoTransicaoInvalidaException.class, () -> a.cancelar(agora));
    }
}
