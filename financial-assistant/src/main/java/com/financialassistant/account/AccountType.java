package com.financialassistant.account;

public enum AccountType {
    CHECKING,     // cont curent
    SAVINGS,      // cont de economii
    CASH,         // numerar
    CREDIT_CARD;  // card de credit (singurul care poate avea sold negativ)

    public boolean allowsNegativeBalance() {
        return this == CREDIT_CARD;
    }
}
