package com.saude.recife.api.application.port.output;

import com.saude.recife.api.domain.model.EntradaPreTriagem;
import com.saude.recife.api.domain.model.Especialidade;
import com.saude.recife.api.domain.model.SugestaoPreTriagemIA;

import java.util.List;

public interface IaTriagemPort {
    SugestaoPreTriagemIA sugerir(
            EntradaPreTriagem entrada,
            List<Especialidade> catalogo
    );
}
