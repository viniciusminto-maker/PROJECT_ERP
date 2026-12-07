/* Texts of an employment (vínculo), shared by the employment choice sheet and the current employment card. */
import type { Employment } from '../types/face.ts';

const CNPJ_DIGITS = 14;

const digitsOf = (cnpj?: string | null): string => String(cnpj ?? '').replace(/\D/g, '');

/** the CNPJ has all its 14 digits */
export const isFullCnpj = (cnpj?: string | null): boolean => digitsOf(cnpj).length === CNPJ_DIGITS;

/** "00.000.000/0000-00"; an incomplete CNPJ shows only its digits */
export const formatCnpj = (cnpj?: string | null): string => {
  const digits = digitsOf(cnpj);
  return digits.length === CNPJ_DIGITS
    ? digits.replace(/^(\d{2})(\d{3})(\d{3})(\d{4})(\d{2})$/, '$1.$2.$3/$4-$5')
    : digits;
};

/** company of the employment ("Empresa" when the server sent none) */
export const employmentTitle = (employment: Employment): string =>
  employment.company ? String(employment.company) : 'Empresa';

/** "Cargo · Folha 123" (payroll, else badge, else pk) */
export const employmentSubtitle = (employment: Employment): string =>
  `${employment.role ? employment.role + ' · ' : ''}Folha ${employment.payroll || employment.badge || employment.pk}`;

/** employment label (vincLabel of 2.x): "Vínculo 2 · Empresa" */
export const employmentLabel = (employment: Employment): string =>
  (employment.number ? 'Vínculo ' + employment.number + ' · ' : '') + employmentTitle(employment);
