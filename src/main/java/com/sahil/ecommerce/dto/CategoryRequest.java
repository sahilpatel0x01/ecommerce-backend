package com.sahil.ecommerce.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CategoryRequest(
        @NotBlank(message = "name is required")
        String name,

        @Size(max = 500, message = "description must be 500 characters or fewer")
        String description
) {
}
