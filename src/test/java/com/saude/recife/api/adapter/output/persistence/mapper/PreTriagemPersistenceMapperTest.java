package com.saude.recife.api.adapter.output.persistence.mapper;

import com.saude.recife.api.domain.model.NivelPrioridade;
import com.saude.recife.api.domain.model.OrigemPreTriagem;
import com.saude.recife.api.domain.model.PreTriagem;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class PreTriagemPersistenceMapperTest {

    @Test
    void mapsTheCommaSeparatedCatalogIdsToAndFromTheSchemaColumn() {
        OffsetDateTime criadoEm = OffsetDateTime.parse("2026-12-02T10:00:00-03:00");
        PreTriagem preTriagem = new PreTriagem(
                null,
                8L,
                "Tosse e cansaço",
                "dois dias",
                3,
                "60 a 74 anos",
                List.of(4L, 7L),
                NivelPrioridade.MEDIA,
                "Orientação inicial.",
                OrigemPreTriagem.FALLBACK,
                null,
                criadoEm
        );
        PreTriagemPersistenceMapper mapper = new PreTriagemPersistenceMapper();

        var entity = mapper.paraEntity(preTriagem);
        var resultado = mapper.paraDomain(entity);

        assertEquals("4,7", entity.getEspecialidadesSugeridas());
        assertEquals(preTriagem.especialidadesSugeridas(), resultado.especialidadesSugeridas());
        assertEquals(preTriagem.idPaciente(), resultado.idPaciente());
        assertEquals(preTriagem.nivelPrioridade(), resultado.nivelPrioridade());
        assertNull(resultado.idAgendamento());
    }

    @Test
    void mapsAnEmptySpecialtyListWithoutFailing() {
        PreTriagem preTriagem = new PreTriagem(
                null,
                8L,
                "Sintoma sem correspondência no catálogo",
                "um dia",
                2,
                "45 a 59 anos",
                List.of(),
                NivelPrioridade.BAIXA,
                "Procure uma unidade de saúde para avaliação profissional.",
                OrigemPreTriagem.FALLBACK,
                null,
                OffsetDateTime.parse("2026-12-02T10:00:00-03:00")
        );
        PreTriagemPersistenceMapper mapper = new PreTriagemPersistenceMapper();

        var entity = mapper.paraEntity(preTriagem);
        var resultado = mapper.paraDomain(entity);

        assertEquals("", entity.getEspecialidadesSugeridas());
        assertEquals(List.of(), resultado.especialidadesSugeridas());
    }
}
