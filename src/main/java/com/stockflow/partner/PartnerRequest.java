package com.stockflow.partner;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PartnerRequest(
        @NotBlank @Size(max = 120) String name,
        @Email @Size(max = 254) String email,
        @Pattern(regexp = "^$|^\\+?[0-9() .-]{8,24}$", message = "deve ser um telefone válido")
        String phone) {
}
