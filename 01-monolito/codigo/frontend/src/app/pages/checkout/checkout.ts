import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { fieldError } from '../../forms/field-error';
import { CartService } from '../../services/cart.service';
import { OrderService } from '../../services/order.service';
import { messageOf, problemOf } from '../../services/problem';

type Field = 'firstName' | 'lastName' | 'emailAddress' | 'addressLine';

const MESSAGES: Record<Field, Record<string, string>> = {
  firstName: { required: 'Ingresá tu nombre.' },
  lastName: { required: 'Ingresá tu apellido.' },
  emailAddress: { required: 'Ingresá tu email.', email: 'El email no es válido.' },
  addressLine: { required: 'Ingresá la dirección de envío.' },
};

@Component({
  selector: 'app-checkout',
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './checkout.html',
})
export class Checkout {
  private readonly orders = inject(OrderService);
  private readonly router = inject(Router);
  protected readonly cart = inject(CartService).cart;
  private readonly cartService = inject(CartService);

  /**
   * Una clave por intento de compra: se reutiliza en cada reintento (doble clic, red caida) y solo se renueva si el
   * usuario cambia los datos, porque con otra direccion la misma clave seria rechazada.
   */
  private idempotencyKey = crypto.randomUUID();

  protected readonly form = inject(NonNullableFormBuilder).group({
    firstName: ['', [Validators.required, Validators.maxLength(100)]],
    lastName: ['', [Validators.required, Validators.maxLength(100)]],
    emailAddress: ['', [Validators.required, Validators.email, Validators.maxLength(200)]],
    addressLine: ['', [Validators.required, Validators.maxLength(300)]],
  });
  protected readonly loading = signal(false);
  protected readonly error = signal<string | null>(null);

  constructor() {
    this.form.valueChanges.subscribe(() => (this.idempotencyKey = crypto.randomUUID()));
  }

  protected fieldError(field: Field): string | null {
    return fieldError(this.form.controls[field], MESSAGES[field]);
  }

  protected submit(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid || this.loading()) {
      return;
    }
    this.loading.set(true);
    this.error.set(null);
    this.orders.checkout(this.form.getRawValue(), this.idempotencyKey).subscribe({
      next: (order) => {
        this.cartService.reset();
        this.router.navigate(['/orders', order.id]);
      },
      error: (e: unknown) => {
        this.loading.set(false);
        this.error.set(messageOf(e));
        const fields = problemOf(e)?.fieldErrors;
        if (fields) {
          this.form.markAllAsTouched();
        }
      },
    });
  }
}
