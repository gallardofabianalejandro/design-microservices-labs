package com.eshop.stock.api.grpc;

/** Pedido gRPC mal formado (UUID, cantidades, metadata); sale como INVALID_ARGUMENT con el motivo como ErrorInfo.reason. */
public class InvalidGrpcRequestException extends RuntimeException {

    private final String reason;

    public InvalidGrpcRequestException(String reason, String message) {
        super(message);
        this.reason = reason;
    }

    public String reason() {
        return reason;
    }
}
