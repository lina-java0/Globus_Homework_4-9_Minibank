package com.minibank.repository;

import com.minibank.model.Account;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Long> {

    // Поиск аккаунта по номеру
    Optional<Account> findByAccountNumber(String accountNumber);

    // Проверка существования аккаунта
    boolean existsByAccountNumber(String accountNumber);
}
