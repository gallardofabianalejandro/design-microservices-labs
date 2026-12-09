import { Component, OnInit, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Product } from '../../models/shop.model';
import { AuthService } from '../../services/auth.service';
import { CartService } from '../../services/cart.service';
import { CatalogService } from '../../services/catalog.service';
import { messageOf } from '../../services/problem';
import { productImage } from '../../services/product-image';

@Component({
  selector: 'app-products',
  templateUrl: './products.html',
})
export class Products implements OnInit {
  private readonly catalog = inject(CatalogService);
  private readonly cart = inject(CartService);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  protected readonly products = signal<Product[]>([]);
  protected readonly page = signal(0);
  protected readonly totalPages = signal(0);
  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);
  protected readonly adding = signal<number | null>(null);

  ngOnInit(): void {
    this.go(0);
  }

  protected go(page: number): void {
    this.loading.set(true);
    this.catalog.list(page).subscribe({
      next: (result) => {
        this.products.set(result.content);
        this.page.set(result.page);
        this.totalPages.set(result.totalPages);
        this.loading.set(false);
      },
      error: () => this.loading.set(false),
    });
  }

  protected imageOf(product: Product): string {
    return productImage(product);
  }

  protected quantityInCart(productId: number): number {
    return this.cart.cart().items.find((line) => line.productId === productId)?.quantity ?? 0;
  }

  /** Agregar es "dejar la cantidad en N+1": mismo resultado si el request se repite. */
  protected add(product: Product): void {
    if (!this.auth.isAuthenticated()) {
      this.router.navigate(['/login'], { queryParams: { returnUrl: '/' } });
      return;
    }
    this.adding.set(product.id);
    this.error.set(null);
    this.cart.setQuantity(product.id, Math.min(99, this.quantityInCart(product.id) + 1)).subscribe({
      next: () => this.adding.set(null),
      error: (e: unknown) => {
        this.adding.set(null);
        this.error.set(messageOf(e));
      },
    });
  }
}
