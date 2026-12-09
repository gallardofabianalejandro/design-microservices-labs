import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { OrderSummary } from '../../models/shop.model';
import { OrderService } from '../../services/order.service';

@Component({
  selector: 'app-orders',
  imports: [RouterLink, DatePipe],
  templateUrl: './orders.html',
})
export class Orders implements OnInit {
  private readonly orders = inject(OrderService);

  protected readonly items = signal<OrderSummary[]>([]);
  protected readonly page = signal(0);
  protected readonly totalPages = signal(0);
  protected readonly loading = signal(true);

  ngOnInit(): void {
    this.go(0);
  }

  protected go(page: number): void {
    this.loading.set(true);
    this.orders.list(page).subscribe({
      next: (result) => {
        this.items.set(result.content);
        this.page.set(result.page);
        this.totalPages.set(result.totalPages);
        this.loading.set(false);
      },
      error: () => this.loading.set(false),
    });
  }
}
