package com.saude.recife.api.infrastructure.config.security;

import com.saude.recife.api.application.port.output.TokenPayload;
import com.saude.recife.api.application.port.output.TokenPort;
import com.saude.recife.api.application.port.output.UsuarioPort;
import com.saude.recife.api.domain.model.Usuario;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

@Component
public class JwtAuthenticationFilter
        extends OncePerRequestFilter {

    private final TokenPort tokenPort;

    private final UsuarioPort usuarioPort;

    public JwtAuthenticationFilter(TokenPort tokenPort, UsuarioPort usuarioPort) {
        this.tokenPort = tokenPort;
        this.usuarioPort = usuarioPort;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {

        String authorization =
                request.getHeader("Authorization");

        if (authorization != null
                && authorization.startsWith("Bearer ")) {

            String token =
                    authorization.substring(7);

            Optional<TokenPayload> payload =
                    tokenPort.validar(token);

            if (payload.isPresent()) {
                TokenPayload dados = payload.get();
                // Não autorizar com um perfil antigo nem com uma conta desativada.
                usuarioPort.buscarPorEmail(dados.email())
                        .filter(Usuario::isAtivo)
                        .filter(usuario -> usuario.getTipoUsuario() == dados.tipoUsuario())
                        .ifPresent(usuario -> {
                            var authority = new SimpleGrantedAuthority(
                                    "ROLE_" + usuario.getTipoUsuario().name());
                            var authentication = new UsernamePasswordAuthenticationToken(
                                    usuario.getEmail(), null, List.of(authority));
                            var contexto = SecurityContextHolder.createEmptyContext();
                            contexto.setAuthentication(authentication);
                            SecurityContextHolder.setContext(contexto);
                        });
            }
        }

        filterChain.doFilter(request, response);
    }
}