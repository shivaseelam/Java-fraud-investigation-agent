package com.banking.fraud.repository;

import com.banking.fraud.model.Transaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface TransactionRepository extends JpaRepository<Transaction, String> {

    List<Transaction> findByCustomerIdOrderByTransactionDateDesc(String customerId);

    @Query("SELECT t FROM Transaction t WHERE t.customerId = :customerId " +
           "AND t.transactionDate >= :since ORDER BY t.transactionDate DESC")
    List<Transaction> findRecentByCustomer(
        @Param("customerId") String customerId,
        @Param("since") LocalDateTime since
    );
}
