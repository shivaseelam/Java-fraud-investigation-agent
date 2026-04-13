package com.banking.fraud.model;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "transactions")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Transaction {

    @Id
    private String id;

    @Column(name = "customer_id", nullable = false)
    private String customerId;

    @Column(nullable = false)
    private String merchant;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String country;

    private String city;

    @Column(name = "transaction_date")
    private LocalDateTime transactionDate;

    private String category;

    @Column(name = "is_flagged")
    private boolean flagged;

    // Convenience summary for LLM prompts
    public String toPromptLine() {
        return String.format("ID=%s | %s | $%.2f | %s/%s | %s",
            id, merchant, amount, city, country, category);
    }
}
