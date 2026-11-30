package com.expensetracker.income;

import com.expensetracker.common.entity.BaseEntity;
import com.expensetracker.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Money received: salary, freelance work, gifts... */
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "incomes")
public class Income extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 100)
    private String source;

    /** LocalDate = a calendar date without time or time zone ("the 1st of November"). */
    @Column(name = "received_on", nullable = false)
    private LocalDate receivedOn;

    @Column(length = 255)
    private String note;

    public Income(User user, BigDecimal amount, String source, LocalDate receivedOn, String note) {
        this.user = user;
        this.amount = amount;
        this.source = source;
        this.receivedOn = receivedOn;
        this.note = note;
    }
}
