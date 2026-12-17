package com.financialassistant.common;

public class NotFoundException extends RuntimeException {
    public NotFoundException(String entity, Object id) {
        super(entity + " cu id " + id + " nu exista");
    }
}
