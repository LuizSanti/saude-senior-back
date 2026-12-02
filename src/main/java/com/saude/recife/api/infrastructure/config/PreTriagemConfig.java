package com.saude.recife.api.infrastructure.config;

import com.saude.recife.api.application.port.input.PreTriagemUseCase;
import com.saude.recife.api.application.port.output.EspecialidadePort;
import com.saude.recife.api.application.port.output.IaTriagemPort;
import com.saude.recife.api.application.port.output.PacientePort;
import com.saude.recife.api.application.port.output.PreTriagemPort;
import com.saude.recife.api.application.port.output.UsuarioPort;
import com.saude.recife.api.application.service.PreTriagemService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.ZoneId;

@Configuration
public class PreTriagemConfig {

    @Bean
    public PreTriagemUseCase preTriagemUseCase(
            UsuarioPort usuarioPort,
            PacientePort pacientePort,
            EspecialidadePort especialidadePort,
            PreTriagemPort preTriagemPort,
            IaTriagemPort iaTriagemPort,
            @Value("${app.time-zone:America/Recife}") String timeZone
    ) {
        return new PreTriagemService(
                usuarioPort,
                pacientePort,
                especialidadePort,
                preTriagemPort,
                iaTriagemPort,
                ZoneId.of(timeZone)
        );
    }
}
