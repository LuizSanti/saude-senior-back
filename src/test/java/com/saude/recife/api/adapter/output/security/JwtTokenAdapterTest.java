package com.saude.recife.api.adapter.output.security;

import com.saude.recife.api.domain.model.TipoUsuario;
import com.saude.recife.api.domain.model.Usuario;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Date;
import static org.junit.jupiter.api.Assertions.*;

class JwtTokenAdapterTest {
    private static final String CHAVE = "chave-exclusivamente-ficticia-para-teste-123456";
    private final JwtTokenAdapter adapter = new JwtTokenAdapter(CHAVE, 60000);
    @Test void tokenEmitidoEhValidado() {
        var u = new Usuario(1L, "Teste", "teste@example.test", "hash-ficticio", null,
                TipoUsuario.PACIENTE, true, LocalDateTime.now());
        assertEquals(TipoUsuario.PACIENTE, adapter.validar(adapter.gerar(u)).orElseThrow().tipoUsuario());
    }
    @Test void tokenSemPerfilNaoLancaExcecao() {
        String token = Jwts.builder().subject("teste@example.test")
                .expiration(new Date(System.currentTimeMillis()+60000))
                .signWith(Keys.hmacShaKeyFor(CHAVE.getBytes(StandardCharsets.UTF_8))).compact();
        assertTrue(adapter.validar(token).isEmpty());
    }
    @Test void tokenSemExpiracaoEhRecusado() {
        String token = Jwts.builder().subject("teste@example.test").claim("tipoUsuario", "PACIENTE")
                .signWith(Keys.hmacShaKeyFor(CHAVE.getBytes(StandardCharsets.UTF_8))).compact();
        assertTrue(adapter.validar(token).isEmpty());
    }
    @Test void tokenExpiradoEhRecusado() {
        String token = Jwts.builder().subject("teste@example.test").claim("tipoUsuario", "PACIENTE")
                .expiration(new Date(System.currentTimeMillis()-60000))
                .signWith(Keys.hmacShaKeyFor(CHAVE.getBytes(StandardCharsets.UTF_8))).compact();
        assertTrue(adapter.validar(token).isEmpty());
    }
    @Test void tokenSemEmailNaoLancaExcecao() {
        String token = Jwts.builder().claim("tipoUsuario", "PACIENTE")
                .expiration(new Date(System.currentTimeMillis()+60000))
                .signWith(Keys.hmacShaKeyFor(CHAVE.getBytes(StandardCharsets.UTF_8))).compact();
        assertTrue(adapter.validar(token).isEmpty());
    }
}
