import { Component } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  template: `
    <header class="topbar">
      <div class="brand">Payment Fraud &amp; Dispute Agent <span class="tag">TRAINING DATA ONLY</span></div>
      <nav>
        <a routerLink="/cases" routerLinkActive="active" [routerLinkActiveOptions]="{ exact: true }">Cases</a>
        <a routerLink="/cases/new" routerLinkActive="active">New case</a>
      </nav>
    </header>
    <main class="page"><router-outlet /></main>
    <footer class="footer">Recommendations are advisory. A human reviewer owns the final decision. No financial or customer action is ever executed.</footer>
  `
})
export class App {}
