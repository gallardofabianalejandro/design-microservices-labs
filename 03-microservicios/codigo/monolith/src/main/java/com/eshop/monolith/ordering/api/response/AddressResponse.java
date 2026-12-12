package com.eshop.monolith.ordering.api.response;

import com.eshop.monolith.ordering.domain.model.ShippingAddress;

public record AddressResponse(String firstName, String lastName, String emailAddress, String addressLine) {

    public static AddressResponse from(ShippingAddress address) {
        return new AddressResponse(
                address.firstName(), address.lastName(), address.emailAddress(), address.addressLine());
    }
}
