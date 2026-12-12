package com.saude.recife.api.application.port.output;

import com.saude.recife.api.domain.model.PreTriagem;
import java.util.Optional;

public interface PreTriagemPort {
    PreTriagem salvar(PreTriagem preTriagem);

    Optional<PreTriagem> buscarPorIdEPaciente(Long idPreTriagem, Long idPaciente);

    boolean vincularAgendamento(Long idPreTriagem, Long idPaciente, Long idAgendamento);

    Optional<Long> buscarIdPorAgendamentoEPaciente(Long idAgendamento, Long idPaciente);
}
