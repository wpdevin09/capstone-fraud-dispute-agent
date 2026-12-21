import { Component, computed, input } from '@angular/core';

@Component({
  selector: 'app-badge',
  template: `<span class="badge" [class]="'badge ' + kind()">{{ label() }}</span>`
})
export class Badge {
  readonly label = input.required<string>();
  readonly value = input<string>();
  readonly kind = computed(() => {
    const v = (this.value() ?? this.label()).toUpperCase();
    if (['HIGH', 'ERROR', 'FRAUD_INVESTIGATION'].includes(v)) return 'danger';
    if (['MEDIUM', 'INCOMPLETE', 'MANUAL_REVIEW', 'ENRICHING', 'UNDER_REVIEW'].includes(v)) return 'warn';
    if (['LOW', 'RESOLVED', 'READY_FOR_REVIEW', 'OK'].includes(v)) return 'ok';
    return 'neutral';
  });
}
