package com.eshop.monolith.api.request;

import com.eshop.monolith.domain.model.ShippingAddress;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Formulario del checkout. Las anotaciones validan el formato de la pantalla; las reglas viven en el dominio. */
public record CheckoutRequest(
        @NotBlank(message = "El nombre es obligatorio") @Size(max = 100) String firstName,
        @NotBlank(message = "El apellido es obligatorio") @Size(max = 100) String lastName,
        @NotBlank(message = "El email es obligatorio") @Email(message = "El email no tiene un formato valido") @Size(max = 200) String emailAddress,
        @NotBlank(message = "La direccion es obligatoria") @Size(max = 300) String addressLine) {

    public static CheckoutRequest empty() {
        return new CheckoutRequest("", "", "", "");
    }

    public ShippingAddress toAddress() {
        return new ShippingAddress(firstName, lastName, emailAddress, addressLine);
    }
}
