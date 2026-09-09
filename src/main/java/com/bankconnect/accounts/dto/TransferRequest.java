package com.bankconnect.accounts.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record TransferRequest(

        @NotNull(message = "La cuenta de destino es obligatoria")
        Long targetAccountId,

        @NotNull(message = "El importe es obligatorio")
        @Positive(message = "El importe debe ser mayor que cero")
        @Digits(integer = 17, fraction = 2, message = "El importe admite maximo 2 decimales")
        BigDecimal amount,

        @Size(max = 255, message = "La descripcion no puede superar 255 caracteres")
        String description
) {
}
