package com.saude.recife.api.adapter.input.web.controller;

import com.saude.recife.api.adapter.input.web.dto.request.PreTriagemRequest;
import com.saude.recife.api.adapter.input.web.dto.response.PreTriagemResponse;
import com.saude.recife.api.adapter.input.web.mapper.PreTriagemWebMapper;
import com.saude.recife.api.application.port.input.PreTriagemUseCase;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PreTriagemController {

    private final PreTriagemUseCase useCase;
    private final PreTriagemWebMapper mapper;

    public PreTriagemController(
            PreTriagemUseCase useCase,
            PreTriagemWebMapper mapper
    ) {
        this.useCase = useCase;
        this.mapper = mapper;
    }

    @PostMapping("/pre-triagens")
    public ResponseEntity<PreTriagemResponse> analisar(
            @Valid @RequestBody PreTriagemRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(mapper.paraResponse(useCase.analisar(
                request.descricao(),
                request.duracao(),
                request.intensidade(),
                request.faixaEtaria(),
                request.informacoesExtras(),
                authentication.getName()
        )));
    }
}
