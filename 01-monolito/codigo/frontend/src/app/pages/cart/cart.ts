import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { CartService } from '../../services/cart.service';
import { messageOf } from '../../services/problem';

@Component({
  selector: 'app-cart',
  imports: [RouterLink],
  templateUrl: './cart.html',
})
export class CartPage {
  protected readonly cartService = inject(CartService);
  protected readonly cart = this.cartService.cart;
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  protected change(productId: number, quantity: number): void {
    if (quantity < 1 || quantity > 99) {
      return;
    }
    this.run(this.cartService.setQuantity(productId, quantity));
  }

  protected remove(productId: number): void {
    this.run(this.cartService.remove(productId));
  }

  private run(operation: ReturnType<CartService['remove']>): void {
    this.busy.set(true);
    this.error.set(null);
    operation.subscribe({
      next: () => this.busy.set(false),
      error: (e: unknown) => {
        this.busy.set(false);
        this.error.set(messageOf(e));
      },
    });
  }
}
