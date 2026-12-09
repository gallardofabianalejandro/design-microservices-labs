import { HttpClient, HttpResponse } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, catchError, tap, throwError } from 'rxjs';
import { Cart } from '../models/shop.model';
import { problemOf } from './problem';

const EMPTY: Cart = { items: [], total: '0', currency: 'USD', version: 0 };

/**
 * Estado del carrito en el front. La version (ETag) viaja en cada mutacion como If-Match: si otra pestaña cambio el
 * carrito el servidor contesta 412/409 y aca se recarga el estado vigente antes de devolver el error a la pantalla.
 */
@Injectable({ providedIn: 'root' })
export class CartService {
  private readonly http = inject(HttpClient);
  private readonly state = signal<Cart>(EMPTY);

  readonly cart = this.state.asReadonly();
  readonly count = computed(() => this.state().items.reduce((sum, line) => sum + line.quantity, 0));

  load(): Observable<Cart> {
    return this.http.get<Cart>('/api/v1/cart').pipe(tap((cart) => this.state.set(cart)));
  }

  setQuantity(productId: number, quantity: number): Observable<Cart> {
    return this.mutate(
      this.http.put<Cart>(
        `/api/v1/cart/items/${productId}`,
        { quantity },
        { headers: this.ifMatch(), observe: 'response' },
      ),
    );
  }

  remove(productId: number): Observable<Cart> {
    return this.mutate(
      this.http.delete<Cart>(`/api/v1/cart/items/${productId}`, { headers: this.ifMatch(), observe: 'response' }),
    );
  }

  /** Al cerrar sesion o terminar la compra el carrito local vuelve a vacio. */
  reset(): void {
    this.state.set(EMPTY);
  }

  private ifMatch(): Record<string, string> {
    return { 'If-Match': `"${this.state().version}"` };
  }

  private mutate(request: Observable<HttpResponse<Cart>>): Observable<Cart> {
    return new Observable<Cart>((subscriber) => {
      const subscription = request.subscribe({
        next: (response) => {
          const cart = response.body as Cart;
          this.state.set(cart);
          subscriber.next(cart);
          subscriber.complete();
        },
        error: (error: unknown) => {
          const code = problemOf(error)?.errorCode;
          if (code === 'CART_VERSION_MISMATCH' || code === 'CART_CONCURRENT_MODIFICATION') {
            this.load()
              .pipe(catchError(() => throwError(() => error)))
              .subscribe({ complete: () => subscriber.error(error), error: () => subscriber.error(error) });
          } else {
            subscriber.error(error);
          }
        },
      });
      return () => subscription.unsubscribe();
    });
  }
}
