package com.eshop.monolith.ordering.api.request;

import com.eshop.monolith.ordering.domain.model.ShippingAddress;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AddressRequest(
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @NotBlank @Email @Size(max = 200) String emailAddress,
        @NotBlank @Size(max = 300) String addressLine) {

    public ShippingAddress toDomain() {
        return new ShippingAddress(firstName, lastName, emailAddress, addressLine);
    }
}
