import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, catchError, throwError } from 'rxjs';
import { ApiError, CaseIntake, CaseSummary, CaseView, ChatAnswer, Disposition, ProcessorMode, Route } from './models';

export function toApiError(e: unknown): ApiError {
  if (e instanceof HttpErrorResponse) {
    const b = e.error;
    if (b && typeof b === 'object' && 'code' in b) {
      return { status: e.status, code: b.code, message: b.message, details: b.details ?? [] };
    }
    const unreachable = e.status === 0 || e.status >= 500;
    return { status: e.status, code: 'NETWORK', message: unreachable ? 'Cannot reach the backend. Is it running?' : 'Request failed', details: [] };
  }
  return { status: 0, code: 'UNKNOWN', message: 'Unexpected error', details: [] };
}

@Injectable({ providedIn: 'root' })
export class ApiService {
  private readonly http = inject(HttpClient);

  private wrap<T>(o: Observable<T>): Observable<T> {
    return o.pipe(catchError(e => throwError(() => toApiError(e))));
  }

  listCases() { return this.wrap(this.http.get<CaseSummary[]>('/api/cases')); }
  getCase(id: string) { return this.wrap(this.http.get<CaseView>(`/api/cases/${id}`)); }
  createCase(intake: CaseIntake) { return this.wrap(this.http.post<CaseView>('/api/cases', intake)); }

  analyze(id: string, mode: ProcessorMode, force: boolean) {
    const params = new HttpParams().set('mode', mode).set('force', force);
    return this.wrap(this.http.post<CaseView>(`/api/cases/${id}/analyze`, null, { params }));
  }

  chat(id: string, message: string, mode: ProcessorMode) {
    return this.wrap(this.http.post<ChatAnswer>(`/api/cases/${id}/chat`, { message, mode }));
  }

  startReview(id: string, reviewer: string) { return this.wrap(this.http.post<CaseView>(`/api/cases/${id}/start-review`, { reviewer })); }

  review(id: string, body: { reviewer: string; disposition: Disposition; finalRoute?: Route | null; reason: string }) {
    return this.wrap(this.http.post<CaseView>(`/api/cases/${id}/review`, body));
  }

  reopen(id: string, reviewer: string, reason: string) { return this.wrap(this.http.post<CaseView>(`/api/cases/${id}/reopen`, { reviewer, reason })); }
  close(id: string, reviewer: string, reason: string) { return this.wrap(this.http.post<CaseView>(`/api/cases/${id}/close`, { reviewer, reason })); }
}
