import { HttpErrorResponse, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ApiService, toApiError } from './api.service';

describe('ApiService', () => {
  let api: ApiService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    api = TestBed.inject(ApiService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('sends mode and force as query parameters when analysing', () => {
    api.analyze('CASE-1', 'rules', true).subscribe();
    const req = http.expectOne(r => r.url === '/api/cases/CASE-1/analyze');
    expect(req.request.method).toBe('POST');
    expect(req.request.params.get('mode')).toBe('rules');
    expect(req.request.params.get('force')).toBe('true');
    req.flush({});
  });

  it('maps the stable backend error contract', () => {
    let error: unknown;
    api.getCase('X').subscribe({ error: e => (error = e) });
    http.expectOne('/api/cases/X').flush({ code: 'NOT_FOUND', message: 'Case not found: X', details: [] }, { status: 404, statusText: 'Not Found' });
    expect(error).toEqual({ status: 404, code: 'NOT_FOUND', message: 'Case not found: X', details: [] });
  });

  it('explains an unreachable backend', () => {
    const e = toApiError(new HttpErrorResponse({ status: 0 }));
    expect(e.message).toContain('Cannot reach the backend');
  });

  it('treats a non-contract 5xx (proxy error) as backend unreachable', () => {
    const e = toApiError(new HttpErrorResponse({ status: 504, error: '<html>' }));
    expect(e.message).toContain('Cannot reach the backend');
    expect(toApiError(new HttpErrorResponse({ status: 404, error: '' })).message).toBe('Request failed');
  });

  it('posts review with disposition and reason', () => {
    api.review('CASE-1', { reviewer: 'alice', disposition: 'ACCEPT_RECOMMENDATION', reason: 'ok' }).subscribe();
    const req = http.expectOne('/api/cases/CASE-1/review');
    expect(req.request.body.disposition).toBe('ACCEPT_RECOMMENDATION');
    req.flush({});
  });
});
