import { Injectable, signal } from '@angular/core';

/**
 * Indica que la API tarda en responder (el servicio gratuito de Render duerme tras 15 min sin trafico y despertar
 * lleva ~30-60 s). Las pantallas muestran un aviso en vez de parecer colgadas.
 */
@Injectable({ providedIn: 'root' })
export class ApiStatusService {
  static readonly SLOW_AFTER_MS = 4000;

  private pending = 0;
  private timer: ReturnType<typeof setTimeout> | null = null;
  private readonly slowState = signal(false);

  readonly slow = this.slowState.asReadonly();

  start(): void {
    this.pending++;
    if (this.timer === null) {
      this.timer = setTimeout(() => this.slowState.set(true), ApiStatusService.SLOW_AFTER_MS);
    }
  }

  end(): void {
    this.pending = Math.max(0, this.pending - 1);
    if (this.pending === 0) {
      if (this.timer !== null) {
        clearTimeout(this.timer);
        this.timer = null;
      }
      this.slowState.set(false);
    }
  }
}
