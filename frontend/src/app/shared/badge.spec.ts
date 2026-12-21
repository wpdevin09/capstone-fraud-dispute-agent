import { TestBed } from '@angular/core/testing';
import { Badge } from './badge';

describe('Badge', () => {
  it.each([
    ['HIGH', 'danger'],
    ['MEDIUM', 'warn'],
    ['LOW', 'ok'],
    ['SOMETHING', 'neutral']
  ])('colours %s as %s', async (label, kind) => {
    const fixture = TestBed.createComponent(Badge);
    fixture.componentRef.setInput('label', label);
    await fixture.whenStable();
    expect(fixture.componentInstance.kind()).toBe(kind);
    expect((fixture.nativeElement as HTMLElement).querySelector('span')?.classList.contains(kind)).toBe(true);
  });
});
