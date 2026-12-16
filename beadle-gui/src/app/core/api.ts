import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import {
  BusinessService,
  BusinessServiceRequest,
  LookupItem,
  Product,
  ProductRequest,
  SignedInUser,
} from './models';

@Injectable({ providedIn: 'root' })
export class BusinessServicesApi {
  private readonly http = inject(HttpClient);

  list(): Observable<BusinessService[]> {
    return this.http.get<BusinessService[]>('/api/business-services');
  }

  create(name: string): Observable<BusinessService> {
    return this.http.post<BusinessService>('/api/business-services', { name });
  }

  rename(id: number, request: BusinessServiceRequest): Observable<BusinessService> {
    return this.http.put<BusinessService>(`/api/business-services/${id}`, request);
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`/api/business-services/${id}`);
  }
}

@Injectable({ providedIn: 'root' })
export class ProductsApi {
  private readonly http = inject(HttpClient);

  list(search = ''): Observable<Product[]> {
    const text = search.trim();
    return this.http.get<Product[]>('/api/products', { params: text ? { search: text } : {} });
  }

  get(id: number): Observable<Product> {
    return this.http.get<Product>(`/api/products/${id}`);
  }

  create(request: ProductRequest): Observable<Product> {
    return this.http.post<Product>('/api/products', request);
  }

  update(id: number, request: ProductRequest): Observable<Product> {
    return this.http.put<Product>(`/api/products/${id}`, request);
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`/api/products/${id}`);
  }
}

@Injectable({ providedIn: 'root' })
export class LookupsApi {
  private readonly http = inject(HttpClient);

  find(kind: string, query: string): Observable<LookupItem[]> {
    const text = query.trim();
    return this.http.get<LookupItem[]>(`/api/lookups/${kind}`, {
      params: text ? { q: text } : {},
    });
  }
}

@Injectable({ providedIn: 'root' })
export class UserApi {
  private readonly http = inject(HttpClient);

  me(): Observable<SignedInUser> {
    return this.http.get<SignedInUser>('/api/me');
  }
}
