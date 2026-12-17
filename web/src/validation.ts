/** Form fields as typed by the user (strings), before parsing. */
export interface DuckFormValues {
  color: string;
  size: string;
  price: string;
  quantity: string;
}

export type DuckFormErrors = Partial<Record<keyof DuckFormValues, string>>;

const PRICE_PATTERN = /^\d{1,8}(\.\d{1,2})?$/;
const QUANTITY_PATTERN = /^\d{1,7}$/;

/**
 * Mirrors the API's rules so users get instant feedback. The API stays the authority.
 * Adding needs at least 1 unit; editing may set the stock to 0.
 */
export function validateDuckForm(values: DuckFormValues, mode: 'add' | 'edit'): DuckFormErrors {
  const errors: DuckFormErrors = {};
  if (!values.color) errors.color = 'Choose a color';
  if (!values.size) errors.size = 'Choose a size';

  const price = values.price.trim();
  if (!PRICE_PATTERN.test(price) || Number(price) <= 0) {
    errors.price = 'Enter a price above 0 with at most 2 decimals';
  }

  const quantity = values.quantity.trim();
  const minimum = mode === 'add' ? 1 : 0;
  if (!QUANTITY_PATTERN.test(quantity) || Number(quantity) < minimum || Number(quantity) > 1_000_000) {
    errors.quantity = `Enter a whole number from ${minimum} to 1,000,000`;
  }
  return errors;
}
