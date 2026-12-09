import { HttpErrorResponse, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { CartService } from './cart.service';

const cartV = (version: number, quantity = 1) => ({
  items: [{ productId: 1, name: 'Lantern', unitPrice: '19.99', quantity, subtotal: '19.99' }],
  total: '19.99',
  currency: 'USD',
  version,
});

describe('CartService', () => {
  let service: CartService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(CartService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('setQuantity_whenCartLoaded_thenSendsCurrentVersionAsIfMatchAndStoresNewState', () => {
    service.load().subscribe();
    http.expectOne('/api/v1/cart').flush(cartV(3));

    service.setQuantity(1, 2).subscribe();
    const req = http.expectOne('/api/v1/cart/items/1');
    expect(req.request.method).toBe('PUT');
    expect(req.request.headers.get('If-Match')).toBe('"3"');
    expect(req.request.body).toEqual({ quantity: 2 });
    req.flush(cartV(4, 2));

    expect(service.cart().version).toBe(4);
    expect(service.count()).toBe(2);
  });

  it('setQuantity_whenVersionIsStale_thenReloadsTheCartAndStillReportsTheError', () => {
    let failure: unknown = null;
    service.setQuantity(1, 2).subscribe({ error: (e) => (failure = e) });
    http
      .expectOne('/api/v1/cart/items/1')
      .flush({ status: 412, errorCode: 'CART_VERSION_MISMATCH' }, { status: 412, statusText: 'Precondition Failed' });

    http.expectOne('/api/v1/cart').flush(cartV(5));

    expect(failure).toBeInstanceOf(HttpErrorResponse);
    expect(service.cart().version).toBe(5);
  });

  it('remove_whenOtherError_thenDoesNotReload', () => {
    let failure: unknown = null;
    service.remove(1).subscribe({ error: (e) => (failure = e) });
    http
      .expectOne('/api/v1/cart/items/1')
      .flush({ status: 404, errorCode: 'CART_ITEM_NOT_FOUND' }, { status: 404, statusText: 'Not Found' });

    expect(failure).toBeInstanceOf(HttpErrorResponse);
  });

  it('reset_whenCalled_thenCartIsEmptyAtVersionZero', () => {
    service.load().subscribe();
    http.expectOne('/api/v1/cart').flush(cartV(3));

    service.reset();

    expect(service.cart().version).toBe(0);
    expect(service.count()).toBe(0);
  });
});
