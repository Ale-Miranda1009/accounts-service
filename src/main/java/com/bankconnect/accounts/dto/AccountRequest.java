package com.bankconnect.accounts.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record AccountRequest(

        @NotBlank(message = "El numero de cuenta es obligatorio")
        @Size(max = 34, message = "El numero de cuenta no puede superar 34 caracteres")
        String accountNumber,

        @NotNull(message = "El saldo inicial es obligatorio")
        @PositiveOrZero(message = "El saldo inicial no puede ser negativo")
        @Digits(integer = 17, fraction = 2, message = "El saldo admite maximo 2 decimales")
        BigDecimal initialBalance,

        @NotNull(message = "El id del cliente es obligatorio")
        Long customerId
) {
}
