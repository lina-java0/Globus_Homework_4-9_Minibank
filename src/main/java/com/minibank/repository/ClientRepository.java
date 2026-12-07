package com.minibank.repository;

import com.minibank.model.Client;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ClientRepository extends JpaRepository<Client, Long> {

    // Получение клиента по id вместе со счетами
    @Query("""
            SELECT DISTINCT c
            FROM Client c
            LEFT JOIN FETCH c.accounts
            WHERE c.id = :clientId
            """
    )
    Optional<Client> findWithAccountsById(@Param("clientId") Long clientId);

    // Поиск клиента по email вместе со счетами
    @Query("""
            SELECT DISTINCT c
            FROM Client c
            LEFT JOIN FETCH c.accounts
            WHERE c.email = :email
            """
    )
    Optional<Client> findWithAccountsByEmail(@Param("email") String email);

    // Проверка существования клиента
    boolean existsByEmail(String email);
}
