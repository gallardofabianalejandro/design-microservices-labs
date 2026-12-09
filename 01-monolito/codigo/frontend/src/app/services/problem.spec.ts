import { HttpErrorResponse } from '@angular/common/http';
import { messageOf, problemOf } from './problem';

const failure = (status: number, body: unknown) => new HttpErrorResponse({ status, error: body });

describe('problem', () => {
  it('problemOf_whenBodyIsProblemDetails_thenReturnsIt', () => {
    expect(problemOf(failure(412, { status: 412, errorCode: 'CART_VERSION_MISMATCH' }))?.errorCode).toBe(
      'CART_VERSION_MISMATCH',
    );
  });

  it('problemOf_whenNotFromTheApi_thenNull', () => {
    expect(problemOf(failure(502, '<html>bad gateway</html>'))).toBeNull();
    expect(problemOf(new Error('x'))).toBeNull();
  });

  it('messageOf_whenKnownCode_thenSpecificMessage', () => {
    expect(messageOf(failure(422, { status: 422, errorCode: 'EMPTY_CART' }))).toContain('vacío');
    expect(messageOf(failure(412, { status: 412, errorCode: 'CART_VERSION_MISMATCH' }))).toContain('cambió');
  });

  it('messageOf_whenServerUnreachable_thenAsksToRetry', () => {
    expect(messageOf(failure(0, null))).toContain('servidor');
    expect(messageOf(failure(502, '<html></html>'))).toContain('servidor');
  });

  it('messageOf_whenUnknown_thenGenericMessage', () => {
    expect(messageOf(failure(500, { status: 500, errorCode: 'X' }))).toContain('inesperado');
  });
});
