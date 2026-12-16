import {ChangeDetectionStrategy, Component, Input, input} from '@angular/core';

@Component({
  selector: 'beadle-help-hint',
  standalone: true,
  template: `
    <span class="hint" tabindex="0" [attr.data-tip]="text">?</span>
  `,
  styles: [`
    :host {
      margin-left: .35em;
    }
    .hint {
      position: relative;
      display: inline-flex;
      align-items: center;
      justify-content: center;
      width: 18px;
      height: 18px;
      border-radius: 50%;
      background: #888;
      color: #fff;
      font-size: 12px;
      font-weight: bold;
      cursor: help;
    }
    .hint::after {
      content: attr(data-tip);
      position: absolute;
      bottom: 130%;
      left: 50%;
      transform: translateX(-50%);
      background: #222;
      color: #fff;
      padding: 6px 10px;
      border-radius: 4px;
      font-size: 12px;
      font-weight: normal;
      white-space: normal;
      width: max-content;
      max-width: 320px;
      text-align: left;
      opacity: 0;
      pointer-events: none;
      transition: opacity .15s;
      z-index: 10;
    }
    .hint:hover::after,
    .hint:focus::after { opacity: 1; }
  `]
})
export class HelpHintComponent {
  @Input() text = '';
}
