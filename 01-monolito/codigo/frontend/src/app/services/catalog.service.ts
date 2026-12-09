import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ProductPage } from '../models/shop.model';

@Injectable({ providedIn: 'root' })
export class CatalogService {
  private readonly http = inject(HttpClient);

  list(page = 0, size = 12): Observable<ProductPage> {
    const params = new HttpParams().set('page', page).set('size', size);
    return this.http.get<ProductPage>('/api/v1/products', { params });
  }
}
