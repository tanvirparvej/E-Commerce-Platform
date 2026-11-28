import { HttpInterceptorFn } from '@angular/common/http';
import { generateUuid } from '../utils/format';

export const correlationInterceptor: HttpInterceptorFn = (req, next) => {
  if (!req.url.startsWith('/api')) {
    return next(req);
  }

  const correlationId = req.headers.get('X-Correlation-ID') || generateUuid();
  const cloned = req.clone({
    setHeaders: {
      'X-Correlation-ID': correlationId,
    },
  });

  return next(cloned);
};
