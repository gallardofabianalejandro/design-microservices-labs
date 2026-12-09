import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { CartService } from '../../services/cart.service';
import { OrderService } from '../../services/order.service';
import { Checkout } from './checkout';

const address = { firstName: 'Ana', lastName: 'Perez', emailAddress: 'ana@example.com', addressLine: 'Calle 1' };
const cartWithItem = {
  items: [{ productId: 1, name: 'Lantern', unitPrice: '19.99', quantity: 1, subtotal: '19.99' }],
  total: '19.99',
  currency: 'USD',
  version: 1,
};

describe('Checkout', () => {
  const checkout = vi.fn();
  const reset = vi.fn();

  function setup() {
    checkout.mockReset();
    reset.mockReset();
    TestBed.configureTestingModule({
      imports: [Checkout],
      providers: [
        provideRouter([]),
        { provide: OrderService, useValue: { checkout } },
        { provide: CartService, useValue: { cart: signal(cartWithItem), reset } },
      ],
    });
    vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    const fixture = TestBed.createComponent(Checkout);
    fixture.detectChanges();
    return fixture;
  }

  it('submit_whenFormInvalid_thenDoesNotCallTheApi', () => {
    const fixture = setup();

    fixture.componentInstance['submit']();

    expect(checkout).not.toHaveBeenCalled();
  });

  it('submit_whenRetriedWithSameData_thenReusesTheIdempotencyKey', () => {
    const fixture = setup();
    checkout.mockReturnValue(throwError(() => new Error('red caida')));
    fixture.componentInstance['form'].setValue(address);

    fixture.componentInstance['submit']();
    fixture.componentInstance['submit']();

    const [, firstKey] = checkout.mock.calls[0];
    const [, secondKey] = checkout.mock.calls[1];
    expect(firstKey).toBe(secondKey);
  });

  it('submit_whenDataChanges_thenUsesANewIdempotencyKey', () => {
    const fixture = setup();
    checkout.mockReturnValue(throwError(() => new Error('red caida')));
    fixture.componentInstance['form'].setValue(address);
    fixture.componentInstance['submit']();

    fixture.componentInstance['form'].patchValue({ addressLine: 'Calle 2' });
    fixture.componentInstance['submit']();

    expect(checkout.mock.calls[0][1]).not.toBe(checkout.mock.calls[1][1]);
  });

  it('submit_whenOrderCreated_thenResetsCartAndShowsTheOrder', () => {
    const fixture = setup();
    checkout.mockReturnValue(of({ id: 'abc' }));
    fixture.componentInstance['form'].setValue(address);

    fixture.componentInstance['submit']();

    expect(reset).toHaveBeenCalled();
    expect(TestBed.inject(Router).navigate).toHaveBeenCalledWith(['/orders', 'abc']);
  });
});
