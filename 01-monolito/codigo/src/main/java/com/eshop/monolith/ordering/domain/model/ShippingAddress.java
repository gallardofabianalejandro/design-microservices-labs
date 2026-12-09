package com.eshop.monolith.ordering.domain.model;

import com.eshop.monolith.shared.domain.model.Text;
import java.util.regex.Pattern;

/** Datos de envio del pedido. La validacion de formato basica vive aca; la de la pantalla, en el request. */
public record ShippingAddress(String firstName, String lastName, String emailAddress, String addressLine) {

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    public ShippingAddress {
        firstName = Text.required(firstName, "firstName", 100);
        lastName = Text.required(lastName, "lastName", 100);
        emailAddress = Text.required(emailAddress, "emailAddress", 200);
        addressLine = Text.required(addressLine, "addressLine", 300);
        if (!EMAIL.matcher(emailAddress).matches()) {
            throw new IllegalArgumentException("emailAddress no tiene un formato valido");
        }
    }
}
