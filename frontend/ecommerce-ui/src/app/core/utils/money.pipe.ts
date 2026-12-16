import { Pipe, PipeTransform } from '@angular/core';
import { formatMoneyCents } from './format';

@Pipe({
  name: 'money',
  standalone: true,
})
export class MoneyPipe implements PipeTransform {
  transform(cents: number | null | undefined, currency = 'BDT'): string {
    return formatMoneyCents(cents, currency);
  }
}
