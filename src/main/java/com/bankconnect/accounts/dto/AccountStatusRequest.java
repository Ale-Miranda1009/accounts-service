package com.bankconnect.accounts.dto;

import com.bankconnect.accounts.entity.AccountStatus;
import jakarta.validation.constraints.NotNull;

public record AccountStatusRequest(

        @NotNull(message = "El estado es obligatorio y debe ser ACTIVE o CLOSED")
        AccountStatus status
) {
}
