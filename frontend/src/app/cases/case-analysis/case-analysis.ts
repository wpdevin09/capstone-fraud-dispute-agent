import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ApiService } from '../../core/api.service';
import { ApiError, CaseView, MODES, ProcessorMode } from '../../core/models';
import { Badge } from '../../shared/badge';

interface ChatLine { role: 'user' | 'bot'; text: string }

@Component({
  selector: 'app-case-analysis',
  imports: [FormsModule, RouterLink, DatePipe, DecimalPipe, Badge],
  template: `
    @if (error()) { <div class="banner error">{{ error()!.message }} @for (d of error()!.details; track d) { <div>{{ d }}</div> }</div> }
    @if (view(); as c) {
      <div class="row spread">
        <h1>{{ c.caseId }} <app-badge [label]="c.state" /></h1>
        <div class="row">
          <a routerLink="/cases"><button class="secondary">All cases</button></a>
          @if (c.recommendation) { <a [routerLink]="['/cases', c.caseId, 'review']"><button>Go to review</button></a> }
        </div>
      </div>

      <div class="card">
        <div class="row spread">
          <h2>Run analysis</h2>
          <div class="row">
            <select [ngModel]="mode()" (ngModelChange)="mode.set($event)" style="width:auto">
              @for (m of modes; track m.value) { <option [value]="m.value">{{ m.label }}</option> }
            </select>
            <button (click)="analyze()" [disabled]="busy() || c.state === 'RESOLVED' || c.state === 'CLOSED'">
              {{ busy() ? 'Analysing...' : c.recommendation ? 'Re-run analysis' : 'Analyze' }}</button>
          </div>
        </div>
        <div class="small muted">LLM modes call tools and policy retrieval through the model. Rules mode calls the same tools deterministically and needs no model.</div>
        @if (c.state === 'INCOMPLETE') { <div class="banner warn" style="margin-top:8px">Required evidence was unavailable. Manual review or an evidence request is needed.</div> }
        @if (c.state === 'ERROR') { <div class="banner error" style="margin-top:8px">Processing failed. You can retry.</div> }
      </div>

      <div class="grid2">
        <div class="card">
          <h2>Case</h2>
          <div class="small muted">Channel {{ c.channel }} | customer <span class="mono">{{ c.customerRef }}</span> | account {{ c.accountAgeBand }} | reported {{ c.reportedAt | date: 'medium' }}</div>
          <p><em>"{{ c.statement }}"</em></p>
          <div class="small">Claim: {{ c.claim.claimedIssue }} | recognises merchant: {{ c.claim.recognisesMerchant }} | has card: {{ c.claim.cardPossession }}</div>
          <table style="margin-top:8px"><thead><tr><th>Txn</th><th>Amount</th><th>Merchant</th><th>Channel</th><th>Status</th></tr></thead><tbody>
            @for (t of c.transactions; track t.transactionId) {
              <tr><td class="mono">{{ t.transactionId }}</td><td>{{ t.amount | number: '1.2-2' }} {{ t.currency }}</td><td class="mono">{{ t.merchant }}</td><td>{{ t.channel }}</td><td>{{ t.status }}</td></tr>
            }</tbody></table>
        </div>

        <div class="card">
          <h2>Investigation plan</h2>
          @if (c.recommendation) {
            <ol class="plain">@for (s of c.recommendation.plan; track s) { <li>{{ s }}</li> }</ol>
          } @else { <span class="muted">Run an analysis to see the plan.</span> }
        </div>
      </div>

      @if (c.recommendation; as r) {
        <div class="card">
          <div class="row spread">
            <h2>Recommendation (advisory)</h2>
            <div class="row"><app-badge label="HUMAN REVIEW REQUIRED" value="MEDIUM" /><span class="small muted">mode {{ r.mode }} @if (r.modelName) { | model {{ r.modelName }} | prompt {{ r.promptVersion }} }</span></div>
          </div>
          @if (r.fallback) { <div class="banner warn">The automated analysis could not produce a validated result, so a safe manual-review recommendation was saved.</div> }
          <div class="grid3">
            <div><label>Classification</label><strong>{{ r.recommendation.classification }}</strong></div>
            <div><label>Recommended route</label><app-badge [label]="r.recommendation.recommendedRoute" /></div>
            <div><label>Risk</label><app-badge [label]="r.recommendation.riskLevel" /> <span class="small muted">confidence {{ r.recommendation.confidence | number: '1.2-2' }}</span></div>
          </div>
          <h3>Rationale</h3><div>{{ r.recommendation.rationale }}</div>
          <div class="grid2">
            <div><h3>Evidence summary</h3><ul class="plain">@for (e of r.recommendation.evidenceSummary; track e) { <li>{{ e }}</li> } @empty { <li class="muted">none</li> }</ul></div>
            <div><h3>Missing information</h3><ul class="plain">@for (m of r.recommendation.missingInformation; track m) { <li>{{ m }}</li> } @empty { <li class="muted">none</li> }</ul></div>
          </div>
          @if (c.contradictions.length) { <h3>Contradictions</h3><ul class="plain">@for (m of c.contradictions; track m) { <li>{{ m }}</li> }</ul> }
          @if (r.recommendation.rulesFired.length) { <h3>Rules fired</h3><div class="mono">{{ r.recommendation.rulesFired.join(', ') }}</div> }
          @if (r.sla?.queue) { <h3>SLA</h3><div>{{ r.sla?.queue }} - target {{ r.sla?.targetAt | date: 'medium' }}</div> }
          <h3>Policy citations</h3>
          <ul class="plain">@for (p of r.recommendation.policyCitations; track p.chunkId) { <li><span class="mono">{{ p.chunkId }}</span> - {{ p.source }} section {{ p.section }}</li> }
            @empty { <li class="muted">No policy citation (policy evidence not found or not required for this outcome).</li> }</ul>
        </div>

        <div class="card">
          <h2>Retrieved policy chunks</h2>
          <table><thead><tr><th>Chunk</th><th>Source</th><th>Section</th><th>Score</th><th>Cited</th><th>Excerpt</th></tr></thead><tbody>
            @for (k of r.retrievedChunks; track k.chunkId) {
              <tr><td class="mono">{{ k.chunkId }}</td><td>{{ k.source }}</td><td>{{ k.section }}</td><td>{{ k.score | number: '1.3-3' }}</td><td>{{ k.cited ? 'yes' : 'no' }}</td><td class="small">{{ k.excerpt }}</td></tr>
            } @empty { <tr><td colspan="6" class="muted">No chunk met the similarity threshold. The system does not invent a procedure.</td></tr> }
          </tbody></table>
        </div>

        <div class="grid2">
          <div class="card">
            <h2>Tool trace</h2>
            <table><thead><tr><th>Tool</th><th>Status</th><th>ms</th><th>Result</th></tr></thead><tbody>
              @for (t of c.toolTraces; track t.traceId) {
                <tr><td>{{ t.toolName }}<div class="mono muted">{{ t.traceId }}</div></td><td><app-badge [label]="t.status" /></td><td>{{ t.durationMs }}</td><td class="small">{{ t.resultSummary }}</td></tr>
              }</tbody></table>
          </div>
          <div class="card">
            <h2>Evidence</h2>
            <table><thead><tr><th>Severity</th><th>Type</th><th>Observation</th><th>Source</th></tr></thead><tbody>
              @for (e of c.evidence; track $index) {
                <tr><td><app-badge [label]="e.severity" /></td><td>{{ e.type }}</td><td>{{ e.value }}</td><td class="small">{{ e.source }}</td></tr>
              }</tbody></table>
          </div>
        </div>
      }

      <div class="card">
        <h2>Follow-up questions (case-scoped memory)</h2>
        <div class="small muted">Memory is keyed by {{ c.caseId }} only and is never shared with other cases. Rules mode has no conversational model.</div>
        <div class="chat">
          @for (m of chat(); track $index) { <div class="msg" [class.user]="m.role === 'user'" [class.bot]="m.role === 'bot'"><span>{{ m.text }}</span></div> }
          @if (!chat().length) { <span class="muted small">No messages yet.</span> }
        </div>
        <div class="row">
          <input [ngModel]="question()" (ngModelChange)="question.set($event)" (keyup.enter)="ask()" placeholder="Which signals made this high risk?" style="flex:1" />
          <button (click)="ask()" [disabled]="asking() || !question().trim()">{{ asking() ? '...' : 'Ask' }}</button>
        </div>
      </div>
    } @else if (!error()) { <div class="muted">Loading...</div> }
  `
})
export class CaseAnalysis {
  readonly id = input.required<string>();
  private readonly api = inject(ApiService);
  readonly modes = MODES;
  readonly view = signal<CaseView | null>(null);
  readonly error = signal<ApiError | null>(null);
  readonly busy = signal(false);
  readonly mode = signal<ProcessorMode>('rules');
  readonly chat = signal<ChatLine[]>([]);
  readonly question = signal('');
  readonly asking = signal(false);

  constructor() {
    queueMicrotask(() => this.load());
  }

  private load() {
    this.api.getCase(this.id()).subscribe({ next: v => this.view.set(v), error: e => this.error.set(e) });
  }

  analyze() {
    this.busy.set(true);
    this.error.set(null);
    this.api.analyze(this.id(), this.mode(), !!this.view()?.recommendation).subscribe({
      next: v => { this.view.set(v); this.busy.set(false); },
      error: e => { this.error.set(e); this.busy.set(false); this.load(); }
    });
  }

  ask() {
    const text = this.question().trim();
    if (!text) return;
    this.chat.update(c => [...c, { role: 'user', text }]);
    this.question.set('');
    this.asking.set(true);
    this.error.set(null);
    this.api.chat(this.id(), text, this.mode()).subscribe({
      next: a => { this.chat.update(c => [...c, { role: 'bot', text: a.answer }]); this.asking.set(false); },
      error: e => { this.error.set(e); this.asking.set(false); }
    });
  }
}
