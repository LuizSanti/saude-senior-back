package com.saude.recife.api.adapter.output.persistence.repository;

import com.saude.recife.api.adapter.output.persistence.entity.UsuarioEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.saude.recife.api.domain.model.TipoUsuario;

import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<UsuarioEntity, Long> {

    Optional<UsuarioEntity> findByEmail(String email);

    boolean existsByEmail(String email);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update UsuarioEntity u set u.nome = :nome, u.telefone = :telefone
            where u.id = :id and u.ativo = true and u.tipoUsuario = :perfil
            """)
    int atualizarPerfilAtivo(@Param("id") Long id, @Param("nome") String nome,
                            @Param("telefone") String telefone, @Param("perfil") TipoUsuario perfil);
    // Alterações administrativas também não devem restaurar um estado ativo obsoleto.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update UsuarioEntity u set u.nome = :nome, u.telefone = :telefone, u.tipoUsuario = :perfil
            where u.id = :id
            """)
    int atualizarDadosAdministrativos(@Param("id") Long id, @Param("nome") String nome,
                                      @Param("telefone") String telefone, @Param("perfil") TipoUsuario perfil);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update UsuarioEntity u set u.ativo = false where u.id = :id")
    int desativarPorId(@Param("id") Long id);
}
