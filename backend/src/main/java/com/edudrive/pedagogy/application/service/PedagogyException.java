package com.edudrive.pedagogy.application.service;

public class PedagogyException extends RuntimeException {

    public enum Type { INVALID, FORBIDDEN, CONFLICT }

    private final Type type;

    public PedagogyException(Type type, String message) {
        super(message);
        this.type = type;
    }

    public Type getType() {
        return type;
    }
}