import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ApiService } from '../../core/api.service';
import { ApiError, CaseSummary } from '../../core/models';
import { Badge } from '../../shared/badge';

@Component({
  selector: 'app-case-list',
  imports: [RouterLink, DatePipe, Badge],
  template: `
    <div class="row spread"><h1>Dispute cases</h1><a routerLink="/cases/new"><button>New case</button></a></div>
    @if (error()) { <div class="banner error">{{ error()!.message }}</div> }
    <div class="card">
      <table>
        <thead><tr><th>Case</th><th>State</th><th>Customer ref</th><th>Claimed issue</th><th>Classification</th><th>Route</th><th>Created</th></tr></thead>
        <tbody>
          @for (c of cases(); track c.caseId) {
            <tr>
              <td><a [routerLink]="['/cases', c.caseId]">{{ c.caseId }}</a></td>
              <td><app-badge [label]="c.state" /></td>
              <td class="mono">{{ c.customerRef }}</td>
              <td>{{ c.claimedIssue }}</td>
              <td>{{ c.classification ?? '-' }}</td>
              <td>@if (c.route) { <app-badge [label]="c.route" /> } @else { - }</td>
              <td>{{ c.createdAt | date: 'short' }}</td>
            </tr>
          } @empty {
            <tr><td colspan="7" class="muted">No cases yet. Create one to start.</td></tr>
          }
        </tbody>
      </table>
    </div>
  `
})
export class CaseList {
  private readonly api = inject(ApiService);
  readonly cases = signal<CaseSummary[]>([]);
  readonly error = signal<ApiError | null>(null);

  constructor() {
    this.api.listCases().subscribe({ next: c => this.cases.set(c), error: e => this.error.set(e) });
  }
}
