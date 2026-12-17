package com.financialassistant.notification;

public enum NotificationType {
    BUDGET_WARNING,     // s-a atins 80% din buget
    BUDGET_EXCEEDED,    // s-a depasit bugetul
    PAYMENT_DUE,        // o plata recurenta e scadenta curand
    PAYMENT_PROCESSED,  // o plata recurenta a fost inregistrata automat
    PAYMENT_FAILED,     // plata recurenta nu s-a putut face (fonduri insuficiente)
    GOAL_REACHED,       // obiectiv de economisire atins
    INFO
}
