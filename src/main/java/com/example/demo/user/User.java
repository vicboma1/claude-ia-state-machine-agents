package com.example.demo.user;

/**
 * DTO de exportación de usuarios.
 *
 * <p>{@code email} es deliberadamente anulable: el spec lo declara como caso borde
 * ("Email nulo"), y el formateador CSV lo traduce a campo vacío, nunca al literal "null".
 */
public record User(long id, String name, String email, boolean active) {
}
