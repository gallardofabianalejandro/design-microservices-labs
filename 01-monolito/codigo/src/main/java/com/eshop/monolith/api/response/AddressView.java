package com.eshop.monolith.api.response;

import com.eshop.monolith.domain.model.ShippingAddress;

/** Datos de envio para la pantalla. */
public record AddressView(String firstName, String lastName, String emailAddress, String addressLine) {

    public static AddressView from(ShippingAddress address) {
        return new AddressView(address.firstName(), address.lastName(), address.emailAddress(), address.addressLine());
    }
}
