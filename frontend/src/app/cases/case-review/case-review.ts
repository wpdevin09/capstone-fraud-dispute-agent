import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ApiService } from '../../core/api.service';
import { ApiError, CaseView, Disposition, ROUTES, Route } from '../../core/models';
import { Badge } from '../../shared/badge';

@Component({
  selector: 'app-case-review',
  imports: [FormsModule, RouterLink, DatePipe, DecimalPipe, Badge],
  template: `
    @if (error()) { <div class="banner error">{{ error()!.message }} @for (d of error()!.details; track d) { <div>{{ d }}</div> }</div> }
    @if (view(); as c) {
      <div class="row spread">
        <h1>Review {{ c.caseId }} <app-badge [label]="c.state" /></h1>
        <a [routerLink]="['/cases', c.caseId]"><button class="secondary">Back to analysis</button></a>
      </div>

      @if (!c.recommendation) { <div class="banner warn">No recommendation yet. Run the analysis first.</div> }
      @if (c.recommendation; as r) {
        <div class="grid2">
          <div class="card">
            <h2>Recommendation (advisory)</h2>
            <div class="row"><app-badge [label]="r.recommendation.recommendedRoute" /><app-badge [label]="r.recommendation.riskLevel" />
              <span>{{ r.recommendation.classification }}</span><span class="muted small">confidence {{ r.recommendation.confidence | number: '1.2-2' }}</span></div>
            <p>{{ r.recommendation.rationale }}</p>
            <h3>Evidence</h3>
            <ul class="plain">@for (e of c.evidence; track $index) { <li><app-badge [label]="e.severity" /> {{ e.value }} <span class="muted small">({{ e.source }})</span></li> }</ul>
            <h3>Policy provenance</h3>
            <ul class="plain">@for (p of r.retrievedChunks; track p.chunkId) { <li><span class="mono">{{ p.chunkId }}</span> {{ p.source }} s{{ p.section }} score {{ p.score | number: '1.3-3' }} @if (p.cited) { <strong>(cited)</strong> }</li>
              } @empty { <li class="muted">No policy evidence was retrieved.</li> }</ul>
            @if (r.recommendation.missingInformation.length) {
              <h3>Missing information</h3><ul class="plain">@for (m of r.recommendation.missingInformation; track m) { <li>{{ m }}</li> }</ul> }
            @if (c.contradictions.length) { <h3>Contradictions</h3><ul class="plain">@for (m of c.contradictions; track m) { <li>{{ m }}</li> }</ul> }
          </div>

          <div class="card">
            <h2>Human disposition</h2>
            @if (c.state === 'READY_FOR_REVIEW') {
              <div class="banner info">Start the review to take ownership of this case.</div>
              <div class="field"><label>Reviewer</label><input [ngModel]="reviewer()" (ngModelChange)="reviewer.set($event)" /></div>
              <button (click)="start()" [disabled]="busy() || !reviewer().trim()">Start review</button>
            } @else if (c.state === 'UNDER_REVIEW') {
              <div class="field"><label>Reviewer</label><input [ngModel]="reviewer()" (ngModelChange)="reviewer.set($event)" /></div>
              <div class="field"><label>Disposition</label>
                <select [ngModel]="disposition()" (ngModelChange)="disposition.set($event)">
                  <option value="ACCEPT_RECOMMENDATION">Accept recommended route ({{ r.recommendation.recommendedRoute }})</option>
                  <option value="CHANGE_ROUTE">Modify route</option>
                  <option value="REQUEST_MORE_INFO">Request more information</option>
                  <option value="REJECT_RECOMMENDATION">Reject recommendation</option></select></div>
              @if (disposition() === 'CHANGE_ROUTE') {
                <div class="field"><label>Final route</label>
                  <select [ngModel]="finalRoute()" (ngModelChange)="finalRoute.set($event)">@for (x of routes; track x) { <option [value]="x">{{ x }}</option> }</select></div> }
              <div class="field"><label>Reason / reviewer notes (required)</label><textarea [ngModel]="reason()" (ngModelChange)="reason.set($event)"></textarea></div>
              <button (click)="submit()" [disabled]="busy() || !canSubmit()">Record disposition</button>
            } @else if (c.state === 'RESOLVED') {
              <div class="banner info">Resolved. The original recommendation is kept unchanged.</div>
              <div class="field"><label>Reviewer</label><input [ngModel]="reviewer()" (ngModelChange)="reviewer.set($event)" /></div>
              <div class="field"><label>Reopen reason (audited)</label><input [ngModel]="reopenReason()" (ngModelChange)="reopenReason.set($event)" /></div>
              <button class="secondary" (click)="reopen()" [disabled]="busy() || !reopenReason().trim() || !reviewer().trim()">Reopen case</button>
            } @else { <div class="muted">State {{ c.state }}: no review action available.</div> }

            <h3>Blocked actions</h3>
            <div class="row">
              <button disabled title="Not available: this system never blocks cards">Block card</button>
              <button disabled title="Not available: this system never issues refunds">Issue refund</button>
              <button disabled title="Not available: this system never contacts customers">Contact customer</button>
            </div>
            <div class="small muted">Financial and customer-impacting actions are disabled by design. Reviewers carry them out in their own approved systems.</div>

            @if (c.reviews.length) {
              <h3>Recorded dispositions</h3>
              @for (v of c.reviews; track v.reviewId) {
                <div class="small"><strong>{{ v.disposition }}</strong> by {{ v.reviewer }} {{ v.reviewedAt | date: 'short' }}@if (v.finalRoute) { , final route {{ v.finalRoute }} }<br />{{ v.reason }}</div> }
            }
          </div>
        </div>
      }

      <div class="card">
        <h2>Audit trail (append-only)</h2>
        <div class="timeline">
          @for (a of c.audit; track a.eventId) {
            <div class="ev"><strong>{{ a.eventType }}</strong> <span class="muted small">{{ a.actorType }} | {{ a.timestamp | date: 'mediumTime' }} | {{ a.eventId }}</span>
              @if (a.detail) { <div class="small">{{ a.detail }}</div> }</div>
          }
        </div>
      </div>
    } @else if (!error()) { <div class="muted">Loading...</div> }
  `
})
export class CaseReview {
  readonly id = input.required<string>();
  private readonly api = inject(ApiService);
  readonly routes = ROUTES;
  readonly view = signal<CaseView | null>(null);
  readonly error = signal<ApiError | null>(null);
  readonly busy = signal(false);
  readonly reviewer = signal('');
  readonly disposition = signal<Disposition>('ACCEPT_RECOMMENDATION');
  readonly finalRoute = signal<Route>('MANUAL_REVIEW');
  readonly reason = signal('');
  readonly reopenReason = signal('');
  readonly canSubmit = computed(() => !!this.reviewer().trim() && !!this.reason().trim());

  constructor() {
    queueMicrotask(() => this.api.getCase(this.id()).subscribe({ next: v => this.view.set(v), error: e => this.error.set(e) }));
  }

  private run(call: ReturnType<ApiService['getCase']>, after?: () => void) {
    this.busy.set(true);
    this.error.set(null);
    call.subscribe({
      next: v => { this.view.set(v); this.busy.set(false); after?.(); },
      error: e => { this.error.set(e); this.busy.set(false); }
    });
  }

  start() { this.run(this.api.startReview(this.id(), this.reviewer().trim())); }

  submit() {
    this.run(this.api.review(this.id(), {
      reviewer: this.reviewer().trim(),
      disposition: this.disposition(),
      finalRoute: this.disposition() === 'CHANGE_ROUTE' ? this.finalRoute() : null,
      reason: this.reason().trim()
    }), () => this.reason.set(''));
  }

  reopen() { this.run(this.api.reopen(this.id(), this.reviewer().trim(), this.reopenReason().trim()), () => this.reopenReason.set('')); }
}
