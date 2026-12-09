import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { finalize } from 'rxjs';
import { ApiStatusService } from '../services/api-status.service';

/** Cuenta las requests a la API en vuelo para que ApiStatusService detecte cuando el servidor esta despertando. */
export const apiStatusInterceptor: HttpInterceptorFn = (req, next) => {
  if (!req.url.startsWith('/api/')) {
    return next(req);
  }
  const status = inject(ApiStatusService);
  status.start();
  return next(req).pipe(finalize(() => status.end()));
};
