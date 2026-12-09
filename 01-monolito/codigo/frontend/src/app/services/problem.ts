import { HttpErrorResponse } from '@angular/common/http';
import { Problem } from '../models/problem.model';

/** Extrae el Problem Details de un error HTTP; si no es de la API (red caida, proxy) devuelve null. */
export function problemOf(error: unknown): Problem | null {
  if (!(error instanceof HttpErrorResponse)) {
    return null;
  }
  const body = error.error as Partial<Problem> | null;
  if (body && typeof body === 'object' && typeof body.status === 'number') {
    return body as Problem;
  }
  return null;
}

/** Texto para el usuario segun el codigo estable; el detalle del servidor solo cuando es seguro mostrarlo. */
export function messageOf(error: unknown): string {
  const problem = problemOf(error);
  switch (problem?.errorCode) {
    case 'CART_VERSION_MISMATCH':
    case 'CART_CONCURRENT_MODIFICATION':
      return 'Tu carrito cambió en otra pestaña o dispositivo. Lo actualizamos: revisá e intentá de nuevo.';
    case 'EMPTY_CART':
      return 'Tu carrito está vacío.';
    case 'IDEMPOTENCY_KEY_REUSED':
      return 'Cambiaste los datos de un pedido ya enviado. Volvé a empezar el checkout.';
    case 'IDEMPOTENCY_KEY_CONFLICT':
      return 'Tu pedido se está procesando. Esperá un momento.';
    case 'PRODUCT_NOT_FOUND':
      return 'Ese producto ya no está disponible.';
    case 'VALIDATION_ERROR':
      return 'Revisá los datos ingresados.';
    default:
      break;
  }
  if (error instanceof HttpErrorResponse && (error.status === 0 || error.status >= 502)) {
    return 'No pudimos comunicarnos con el servidor. Intentá de nuevo en unos segundos.';
  }
  return 'Ocurrió un error inesperado. Intentá de nuevo.';
}
