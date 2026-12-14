package com.eshop.ordering;

import com.eshop.contracts.stock.v1.CommitStockRequest;
import com.eshop.contracts.stock.v1.CommitStockResponse;
import com.eshop.contracts.stock.v1.ReleaseStockRequest;
import com.eshop.contracts.stock.v1.ReleaseStockResponse;
import com.eshop.contracts.stock.v1.ReservationStatus;
import com.eshop.contracts.stock.v1.ReserveStockRequest;
import com.eshop.contracts.stock.v1.ReserveStockResponse;
import com.eshop.contracts.stock.v1.StockServiceGrpc;
import com.google.protobuf.Any;
import com.google.rpc.ErrorInfo;
import io.grpc.Metadata;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.grpc.ServerCall;
import io.grpc.ServerCallHandler;
import io.grpc.ServerInterceptor;
import io.grpc.ServerInterceptors;
import io.grpc.Status;
import io.grpc.protobuf.StatusProto;
import io.grpc.stub.StreamObserver;
import java.io.IOException;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** stock-service gRPC simulado: deja constancia de cada llamada y permite simular sin stock y caidas, como FakeStock. */
public final class FakeGrpcStockServer extends StockServiceGrpc.StockServiceImplBase implements AutoCloseable {

    private static final Metadata.Key<String> AUTHORIZATION = Metadata.Key.of("authorization", Metadata.ASCII_STRING_MARSHALLER);
    private static final Metadata.Key<String> IDEMPOTENCY_KEY = Metadata.Key.of("idempotency-key", Metadata.ASCII_STRING_MARSHALLER);

    public final List<String> calls = new CopyOnWriteArrayList<>();
    public final List<String> metadata = new CopyOnWriteArrayList<>();
    public volatile boolean outOfStock;
    /** Si no es nulo, reserveStock espera a que se abra (hasta 5 s): simula un stock lento. */
    public volatile CountDownLatch gate;
    public final AtomicInteger failNextReserves = new AtomicInteger();

    private final Server server;

    private FakeGrpcStockServer() throws IOException {
        var recorder = new ServerInterceptor() {
            @Override
            public <ReqT, RespT> ServerCall.Listener<ReqT> interceptCall(ServerCall<ReqT, RespT> call, Metadata headers,
                    ServerCallHandler<ReqT, RespT> next) {
                var auth = headers.get(AUTHORIZATION);
                metadata.add(call.getMethodDescriptor().getBareMethodName() + " auth=" + (auth != null && auth.startsWith("Bearer "))
                        + " key=" + headers.get(IDEMPOTENCY_KEY));
                return next.startCall(call, headers);
            }
        };
        this.server = ServerBuilder.forPort(0).addService(ServerInterceptors.intercept(this, recorder)).build().start();
    }

    public static FakeGrpcStockServer start() {
        try {
            return new FakeGrpcStockServer();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    public String address() {
        return "localhost:" + server.getPort();
    }

    public List<String> callsFor(UUID orderId) {
        return calls.stream().filter(c -> c.endsWith(orderId.toString())).map(c -> c.split(":")[0]).toList();
    }

    public void reset() {
        outOfStock = false;
        gate = null;
        failNextReserves.set(0);
    }

    @Override
    public void reserveStock(ReserveStockRequest request, StreamObserver<ReserveStockResponse> observer) {
        calls.add("reserve:" + request.getOrderId());
        pause();
        if (failNextReserves.getAndUpdate(n -> Math.max(0, n - 1)) > 0) {
            observer.onError(Status.UNAVAILABLE.withDescription("stock caido").asRuntimeException());
            return;
        }
        if (outOfStock) {
            var info = ErrorInfo.newBuilder().setReason("OUT_OF_STOCK").setDomain("stock-service").build();
            var status = com.google.rpc.Status.newBuilder().setCode(Status.Code.RESOURCE_EXHAUSTED.value())
                    .setMessage("Stock insuficiente").addDetails(Any.pack(info)).build();
            observer.onError(StatusProto.toStatusRuntimeException(status));
            return;
        }
        observer.onNext(ReserveStockResponse.newBuilder().setReservationId(UUID.randomUUID().toString())
                .setOrderId(request.getOrderId()).setStatus(ReservationStatus.RESERVATION_STATUS_RESERVED).build());
        observer.onCompleted();
    }

    @Override
    public void releaseStock(ReleaseStockRequest request, StreamObserver<ReleaseStockResponse> observer) {
        calls.add("release:" + request.getOrderId());
        observer.onNext(ReleaseStockResponse.getDefaultInstance());
        observer.onCompleted();
    }

    @Override
    public void commitStock(CommitStockRequest request, StreamObserver<CommitStockResponse> observer) {
        calls.add("commit:" + request.getOrderId());
        observer.onNext(CommitStockResponse.getDefaultInstance());
        observer.onCompleted();
    }

    private void pause() {
        var latch = gate;
        if (latch != null) {
            try {
                latch.await(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    @Override
    public void close() {
        server.shutdownNow();
    }
}
