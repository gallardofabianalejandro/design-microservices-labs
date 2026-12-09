package com.eshop.monolith.api.response;

import java.util.List;

public record MeResponse(String username, List<String> roles) {
}
