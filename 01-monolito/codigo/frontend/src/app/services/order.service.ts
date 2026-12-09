import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import { Address, Order, OrderPage } from '../models/shop.model';

@Injectable({ providedIn: 'root' })
export class OrderService {
  private readonly http = inject(HttpClient);

  /**
   * La Idempotency-Key la genera quien llama una vez por intento de compra y la conserva mientras reintenta:
   * si la respuesta se pierde, repetir con la misma clave devuelve el mismo pedido en vez de crear otro.
   */
  checkout(shippingAddress: Address, idempotencyKey: string): Observable<Order> {
    return this.http
      .post<Order>('/api/v1/orders', { shippingAddress }, { headers: { 'Idempotency-Key': idempotencyKey } })
      .pipe(map((order) => order));
  }

  list(page = 0, size = 10): Observable<OrderPage> {
    const params = new HttpParams().set('page', page).set('size', size);
    return this.http.get<OrderPage>('/api/v1/orders', { params });
  }

  get(id: string): Observable<Order> {
    return this.http.get<Order>(`/api/v1/orders/${id}`);
  }
}
